package dev.veilreach;

import java.nio.file.*;
import java.util.*;
import com.google.gson.*;
import static dev.veilreach.Checks.check;

final class ConfigChecks {
    static void run() throws Exception {
        Path legacy=Files.createTempDirectory("vr-migration").resolve("veilreach.properties");
        Files.writeString(legacy,"enabled=false\nshowTextures=false\ndwellMs=230\n");
        Preferences p=ConfigStore.read(legacy);
        check(!p.enabled && p.farModelTransparency==100 && p.dwellMs==230,"import");
        check(Files.exists(legacy.resolveSibling("veilreach.properties.bak")),"legacy snapshot");
        p.dwellMs=0;
        p.entities=new TreeSet<>(List.of("mod:custom","minecraft:cow"));
        p.blocks=new TreeSet<>();
        p.hotkeys.addProperty("key","LEFT_CONTROL,Z");
        p.farModelTransparency=69;
        p.nearModelTransparency=9;
        check(ConfigStore.write(legacy,p),"export");
        String mirror=Files.readString(legacy);
        check(mirror.contains("dwellMs=50"),"downgrade minimum");
        check(ConfigStore.read(legacy).dwellMs==0,"re-upgrade minimum");
        Files.writeString(legacy,mirror.replace("dwellMs=50","dwellMs=150"));
        var merged=ConfigStore.read(legacy);
        check(merged.dwellMs==150 && merged.farModelTransparency==69 && merged.nearModelTransparency==9,"merge changed fields only");
        check(merged.entities.equals(p.entities) && merged.blocks.isEmpty() && merged.hotkeys.equals(p.hotkeys),"preserve new fields");
        var saved=ConfigStore.json(legacy);
        for (String mode:List.of("COLOR","ICON","TEXT","PLAIN")) {
            var oldDoc=JsonParser.parseString(Files.readString(saved)).getAsJsonObject();
            oldDoc.addProperty("indicatorMode",mode);
            oldDoc.addProperty("attackColor","#00BBFF");
            oldDoc.addProperty("interactionColor","#CC9900");
            oldDoc.addProperty("customField",17);
            Files.writeString(saved,Preferences.JSON.toJson(oldDoc));
            var loaded=ConfigStore.read(legacy);
            check(loaded.encode().equals(merged.encode()) && ConfigStore.write(legacy,loaded),"ignore old cue "+mode);
            var updated=JsonParser.parseString(Files.readString(saved)).getAsJsonObject();
            check(!updated.has("indicatorMode") && !updated.has("attackColor") && !updated.has("interactionColor")
                && updated.get("customField").getAsInt()==17,"only retired keys removed");
        }
        var steps=List.of(new ConfigStore.Step(j->{j.addProperty("first",true);return j;},j->{j.remove("first");return j;}),
            new ConfigStore.Step(j->{j.addProperty("second",true);return j;},j->{j.remove("second");return j;}));
        JsonObject v0=new JsonObject();v0.addProperty("schemaVersion",0);
        var v2=ConfigStore.convert(v0,2,steps);
        check(v2.has("first") && v2.has("second") && ConfigStore.convert(v2,0,steps).equals(v0),"two way chain");
        try {ConfigStore.convert(v2,0,List.of()); throw new AssertionError("missing step");}
        catch (JsonParseException expected) {}
        var file=ConfigStore.json(legacy);
        check(ConfigStore.write(legacy,merged),"refresh mirror");
        Files.move(file,legacy.resolveSibling("simulated-loss.json"));
        check(ConfigStore.read(legacy).entities.equals(p.entities) && Files.exists(file),"restore missing primary JSON");
        String original=Files.readString(file);
        JsonObject pending=JsonParser.parseString(original).getAsJsonObject();
        pending.add("previousLegacyExport",pending.get("lastLegacyExport").deepCopy());
        pending.addProperty("dwellMs",301);
        pending.getAsJsonObject("lastLegacyExport").addProperty("dwellMs",301);
        Files.writeString(file,Preferences.JSON.toJson(pending));
        check(ConfigStore.read(legacy).dwellMs==301 && Files.readString(legacy).contains("dwellMs=301"),"finish interrupted write");
        for (String invalid:List.of("{bad","{\"schemaVersion\":42}")) {
            Files.writeString(file,invalid);
            check(ConfigStore.read(legacy).entities.equals(p.entities),"read trusted backup");
            check(!ConfigStore.write(legacy,p) && Files.readString(file).equals(invalid),"protect unknown or damaged file");
        }
        p.visionDistance=44; p.dwellMs=-1;
        var normalized=Preferences.decode(p.encode());
        check(normalized.visionDistance==16 && normalized.dwellMs==0,"clamp limits");
    }
}
