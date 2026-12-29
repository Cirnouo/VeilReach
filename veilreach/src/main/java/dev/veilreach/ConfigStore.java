package dev.veilreach;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.UnaryOperator;
import org.slf4j.LoggerFactory;

/** Never rewrite an unsupported settings file. The legacy mirror is also our merge base. */
final class ConfigStore {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("VeilReach");
    private static final String MIRROR = "lastLegacyExport";
    private static final String PREVIOUS = "previousLegacyExport";

    record Step(UnaryOperator<JsonObject> up, UnaryOperator<JsonObject> down) {}
    private static final List<Step> STEPS = List.of(new Step(ConfigStore::upgrade, ConfigStore::downgrade));

    static JsonObject convert(JsonObject source, int to, List<Step> chain) {
        JsonObject out = source.deepCopy();
        int v = version(out);
        if (v < 0 || v > chain.size() || to < 0 || to > chain.size())
            throw new JsonParseException("No migration from "+v+" to "+to);
        while (v != to) {
            boolean up = v < to;
            Step step = chain.get(up ? v : v-1);
            out = (up ? step.up() : step.down()).apply(out);
            v += up ? 1 : -1;
            out.addProperty("schemaVersion",v);
        }
        return out;
    }

    private static int version(JsonObject o) {
        if (!o.has("schemaVersion") || !o.get("schemaVersion").isJsonPrimitive()
                || !o.getAsJsonPrimitive("schemaVersion").isNumber()) throw new JsonParseException("Missing schemaVersion");
        return o.get("schemaVersion").getAsBigDecimal().intValueExact();
    }

    private static JsonObject upgrade(JsonObject p) {
        Preferences v = new Preferences();
        if (p.has("enabled")) v.enabled = p.get("enabled").getAsBoolean();
        if (p.has("dwellMs")) v.dwellMs = Math.clamp(Integer.parseInt(p.get("dwellMs").getAsString().trim()),50,5000);
        if (p.has("farColor")) v.farColor = Preferences.rgb(p.get("farColor").getAsString(),v.farColor);
        if (p.has("nearColor")) v.nearColor = Preferences.rgb(p.get("nearColor").getAsString(),v.nearColor);
        if (p.has("readyColor")) v.readyColor = Preferences.rgb(p.get("readyColor").getAsString(),v.readyColor);
        if (p.has("showTextures") && !p.get("showTextures").getAsBoolean())
            v.farModelTransparency = v.nearModelTransparency = 100;
        return v.encode();
    }

    private static JsonObject downgrade(JsonObject source) {
        Preferences p = Preferences.decode(source);
        JsonObject j = new JsonObject();
        j.addProperty("enabled",p.enabled);
        j.addProperty("dwellMs",Math.max(50,p.dwellMs));
        j.addProperty("farColor",p.farColor);
        j.addProperty("nearColor",p.nearColor);
        j.addProperty("readyColor",p.readyColor);
        j.addProperty("showTextures",p.farModelTransparency != 100 || p.nearModelTransparency != 100);
        return j;
    }

    static Path json(Path legacy) {
        return legacy.resolveSibling(legacy.getFileName().toString().replaceFirst("[.]properties$", ".json"));
    }
    private static JsonObject current(Path file) throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        if (version(root) != 1) throw new JsonParseException("Unsupported format "+version(root));
        Preferences.decode(root);
        return root;
    }
    private static JsonObject properties(Path file) throws IOException {
        Properties data = new Properties();
        try (Reader in = Files.newBufferedReader(file)) { data.load(in); }
        JsonObject j = new JsonObject();
        for (String k : data.stringPropertyNames()) j.addProperty(k,data.getProperty(k).trim());
        if (Collections.disjoint(j.keySet(),Set.of("enabled","showTextures","dwellMs","farColor","nearColor","readyColor")))
            throw new IOException("Unrecognized legacy settings");
        for (String k : List.of("enabled","showTextures"))
            if (j.has(k) && !j.get(k).getAsString().matches("(?i)true|false")) throw new IOException("Bad "+k);
        j.addProperty("schemaVersion",0);
        return j;
    }

    static Preferences read(Path legacy) {
        Path file = json(legacy);
        try {
            if (Files.notExists(file) && Files.isRegularFile(backup(file))) {
                JsonObject restored = current(backup(file));
                atomic(file,Preferences.JSON.toJson(restored));
            }
            if (!Files.exists(file)) {
                var p = Files.exists(legacy) ? Preferences.decode(convert(properties(legacy),1,STEPS)) : new Preferences();
                write(legacy,p);
                return p;
            }
            JsonObject root = current(file);
            Preferences p = Preferences.decode(root);
            if (Files.exists(legacy) && root.has(MIRROR)) {
                JsonObject raw = properties(legacy);
                JsonObject imported = convert(raw,1,STEPS);
                JsonObject normalized = convert(imported,0,STEPS);
                JsonObject old = root.getAsJsonObject(MIRROR);
                if (root.has(PREVIOUS) && normalized.equals(root.get(PREVIOUS))) {
                    write(legacy,p);
                    return p;
                }
                boolean changed=false;
                for (String k : List.of("enabled","dwellMs","farColor","nearColor","readyColor","showTextures")) {
                    if (!raw.has(k) || Objects.equals(normalized.get(k),old.get(k))) continue;
                    if (k.equals("showTextures")) {
                        p.farModelTransparency=imported.get("farModelTransparency").getAsInt();
                        p.nearModelTransparency=imported.get("nearModelTransparency").getAsInt();
                    } else {
                        root.add(k,imported.get(k));
                    }
                    changed=true;
                }
                if (changed) {
                    root.addProperty("farModelTransparency",p.farModelTransparency);
                    root.addProperty("nearModelTransparency",p.nearModelTransparency);
                    p=Preferences.decode(root);
                    write(legacy,p);
                }
            }
            return p;
        } catch (IOException | RuntimeException bad) {
            LOG.warn("Settings preserved after read error: {}",file,bad);
            for (Path fallback : List.of(file,backup(file),legacy,backup(legacy))) {
                if (!Files.isRegularFile(fallback)) continue;
                try {
                    return Preferences.decode(fallback.toString().endsWith(".json") || fallback.equals(backup(file))
                        ? current(fallback) : convert(properties(fallback),1,STEPS));
                } catch (IOException | RuntimeException ignored) {}
            }
            Preferences safe = new Preferences();
            safe.enabled=false;
            return safe;
        }
    }

    private static Path backup(Path path) { return path.resolveSibling(path.getFileName()+".bak"); }

    private static void atomic(Path path,String content) throws IOException {
        Files.createDirectories(path.toAbsolutePath().getParent());
        Path temp = Files.createTempFile(path.toAbsolutePath().getParent(),"veilreach-",".tmp");
        try {
            Files.writeString(temp,content);
            Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    static boolean write(Path legacy,Preferences value) {
        Path file = json(legacy);
        try {
            if (Files.notExists(file) && Files.isRegularFile(backup(file))) current(backup(file));
            JsonObject doc=Files.exists(file) ? current(file) : new JsonObject();
            doc.remove(PREVIOUS);
            doc.remove("entities");
            doc.remove("blocks");
            // 2.1.0 and earlier could select the cue and separate action colors.
            doc.remove("indicatorMode");
            doc.remove("attackColor");
            doc.remove("interactionColor");
            JsonObject old=Files.exists(legacy) ? convert(convert(properties(legacy),1,STEPS),0,STEPS) : null;
            Preferences normalized=Preferences.decode(value.encode());
            normalized.encode().entrySet().forEach(e->doc.add(e.getKey(),e.getValue()));
            JsonObject mirror=convert(doc,0,STEPS);
            doc.add(MIRROR,mirror);
            if (old != null && !old.equals(mirror)) doc.add(PREVIOUS,old);
            StringBuilder data=new StringBuilder("# VeilReach 1.1.0 compatibility\n");
            mirror.entrySet().forEach(e->{if (!e.getKey().equals("schemaVersion"))
                data.append(e.getKey()).append('=').append(e.getValue().getAsString()).append('\n');});
            if (Files.exists(file)) atomic(backup(file),Files.readString(file));
            if (old != null) atomic(backup(legacy),Files.readString(legacy));
            atomic(file,Preferences.JSON.toJson(doc));
            atomic(legacy,data.toString());
            if (doc.remove(PREVIOUS)!=null) atomic(file,Preferences.JSON.toJson(doc));
            return true;
        } catch (IOException | RuntimeException bad) {
            LOG.warn("Cannot safely save {}",file,bad);
            return false;
        }
    }
}
