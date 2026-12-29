package dev.veilreach;

import java.io.IOException;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;

/** Some GUI packs blank inventory titles using the same keys as entity names.
 * Keep those overrides elsewhere and only recover a label for the picker. */
final class RegistryNames {
    private static Language current;
    private static final Map<String,Map<String,String>> byNamespace=new HashMap<>();

    static String label(Identifier id,String key,String translated) {
        if (usable(translated,key)) return translated;
        if (current!=Language.getInstance()) {
            current=Language.getInstance();
            byNamespace.clear();
        }
        String restored=byNamespace.computeIfAbsent(id.getNamespace(),RegistryNames::readLayers).get(key);
        return restored!=null ? restored : id.getPath().replace('_',' ').replace('/',' ');
    }

    private static boolean usable(String text,String key) {
        if (text==null || text.isBlank() || text.equals(key)) return false;
        for(int i=0;i<text.length();i++) {
            char ch=text.charAt(i);
            if (ch=='§' && i+1<text.length()) {i++;continue;}
            if (!Character.isWhitespace(ch) && !Character.isSpaceChar(ch) && Character.getType(ch)!=Character.FORMAT)
                return true;
        }
        return false;
    }

    private static Map<String,String> readLayers(String namespace) {
        var mc=Minecraft.getInstance();
        Map<String,String> names=new HashMap<>();
        // Apply low to high priority, then the preferred locale over English.
        for (String locale:new LinkedHashSet<>(List.of(Language.DEFAULT,mc.getLanguageManager().getSelected()))) {
            Identifier file=Identifier.fromNamespaceAndPath(namespace,"lang/"+locale+".json");
            for (var resource:mc.getResourceManager().getResourceStack(file)) {
                try (var stream=resource.open()) {
                    Language.loadFromJson(stream,(key,value)->{
                        if ((key.startsWith("entity.") || key.startsWith("block.")) && usable(value,key))
                            names.put(key,value);
                    });
                } catch (IOException | RuntimeException e) {
                    org.slf4j.LoggerFactory.getLogger("VeilReach").warn("Skipping invalid language layer {} in {}",file,resource.sourcePackId(),e);
                }
            }
        }
        return names;
    }
}
