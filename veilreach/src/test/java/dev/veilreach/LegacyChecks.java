package dev.veilreach;

import java.nio.file.*;
import java.util.*;
import static dev.veilreach.Checks.check;

final class LegacyChecks {
    static void run() throws Exception {
        String oldJar=System.getenv("VR_LEGACY");
        if (oldJar==null || oldJar.isBlank()) return;
        Path legacy=Path.of("legacy-check","veilreach.properties");
        var p=new Preferences();
        p.dwellMs=0;
        p.nearModelTransparency=35;
        p.independentLocks=true;
        p.blocks=Set.of("minecraft:stone");
        p.entities=Set.of("minecraft:cow");
        var key=new com.google.gson.JsonObject();
        key.addProperty("keys","LEFT_CONTROL,Z");
        p.hotkeys.add("toggle",key);
        check(new Settings(p).save(legacy),"export for 1.1.0");
        byte[] bytes;
        try(var jar=new java.util.jar.JarFile(oldJar)){
            try(var stream=jar.getInputStream(jar.getJarEntry("dev/veilreach/Settings.class"))) {
                bytes=stream.readAllBytes();
            }
        }
        Class<?> cls=new ClassLoader(LegacyChecks.class.getClassLoader()) {
            Class<?> loadLegacy() { return defineClass("dev.veilreach.Settings",bytes,0,bytes.length); }
        }.loadLegacy();
        var load=cls.getDeclaredMethod("load",Path.class);
        var toggle=cls.getDeclaredMethod("toggle");
        var save=cls.getDeclaredMethod("save",Path.class);
        for(var m:List.of(load,toggle,save)) m.setAccessible(true);
        var old=load.invoke(null,legacy);
        check((boolean)save.invoke(toggle.invoke(old),legacy),"1.1.0 toggle");
        var restored=Settings.load(legacy).values();
        check(!restored.enabled && restored.dwellMs==0 && restored.nearModelTransparency==35
            && restored.independentLocks && restored.blocks.equals(p.blocks) && restored.entities.equals(p.entities)
            && restored.hotkeys.equals(p.hotkeys),"actual downgrade/re-upgrade");
        System.out.println("LEGACY JAR PASS");
    }
}
