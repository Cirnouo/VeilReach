package dev.veilreach;

import com.google.gson.*;
import java.util.*;

/** Mutable only while editing. A null set means use the current registry defaults. */
final class Preferences {
    static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    int schemaVersion = 1;
    boolean enabled = true, independentLocks;
    int dwellMs = 350, visionDistance = 5;
    String farColor = "#A4E8FF", nearColor = "#079DFF", readyColor = "#FFBC18";
    String attackColor = "#FF5555", interactionColor = "#55FF55";
    int farModelTransparency = 84, nearModelTransparency = 4;
    int farOutlineTransparency = 79, nearOutlineTransparency = 11;
    String indicatorMode = "COLOR";
    JsonObject hotkeys = new JsonObject();
    Set<String> blocks, entities;

    static String rgb(String s, String fallback) {
        return s != null && s.matches("#?[0-9a-fA-F]{6}") ?
            "#" + s.replace("#","").toUpperCase(Locale.ROOT) : fallback;
    }
    static int number(String s) { return Integer.parseInt(s.substring(1),16); }
    static Preferences decode(JsonObject object) {
        Preferences p = JSON.fromJson(object, Preferences.class);
        if (p == null || p.schemaVersion != 1) throw new JsonParseException("Unknown settings format");
        p.visionDistance = Math.clamp(p.visionDistance,0,16);
        p.dwellMs = Math.clamp(p.dwellMs,0,5000);
        p.farModelTransparency = Math.clamp(p.farModelTransparency,0,100);
        p.nearModelTransparency = Math.clamp(p.nearModelTransparency,0,100);
        p.farOutlineTransparency = Math.clamp(p.farOutlineTransparency,0,100);
        p.nearOutlineTransparency = Math.clamp(p.nearOutlineTransparency,0,100);
        p.farColor = rgb(p.farColor,"#A4E8FF");
        p.nearColor = rgb(p.nearColor,"#079DFF");
        p.readyColor = rgb(p.readyColor,"#FFBC18");
        p.attackColor = rgb(p.attackColor,"#FF5555");
        p.interactionColor = rgb(p.interactionColor,"#55FF55");
        if (p.indicatorMode == null || !Set.of("COLOR","ICON","TEXT","PLAIN").contains(p.indicatorMode))
            p.indicatorMode = "COLOR";
        if (p.hotkeys == null) p.hotkeys = new JsonObject();
        return p;
    }
    JsonObject encode() { return JSON.toJsonTree(this).getAsJsonObject(); }
}
