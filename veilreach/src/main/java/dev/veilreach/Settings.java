package dev.veilreach;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.Properties;
import org.slf4j.LoggerFactory;

record Settings(boolean enabled, int dwellMs, int far, int near, int ready, boolean showTextures) {
    static final Settings DEFAULT = new Settings(true, 350, 0xA4E8FF, 0x079DFF, 0xFFBC18, true);

    Settings toggle() { return new Settings(!enabled, dwellMs, far, near, ready, showTextures); }

    static Settings load(Path path) {
        if (Files.notExists(path)) {
            DEFAULT.save(path);
            return DEFAULT;
        }
        Properties p = new Properties();
        try (var in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            p.load(in);
        } catch (IOException | IllegalArgumentException ex) {
            LoggerFactory.getLogger("VeilReach").warn("Cannot read {}", path, ex);
            return DEFAULT;
        }
        int delay = DEFAULT.dwellMs;
        try { delay = Math.clamp(Integer.parseInt(p.getProperty("dwellMs","").trim()), 50, 5000); }
        catch (NumberFormatException ignored) {}
        return new Settings(Boolean.parseBoolean(p.getProperty("enabled","true").trim()), delay,
            color(p,"farColor",DEFAULT.far), color(p,"nearColor",DEFAULT.near), color(p,"readyColor",DEFAULT.ready),
            Boolean.parseBoolean(p.getProperty("showTextures","true").trim()));
    }

    private static int color(Properties p, String name, int fallback) {
        String s = p.getProperty(name, "").trim();
        return s.matches("#?[0-9a-fA-F]{6}") ? Integer.parseInt(s.replace("#",""), 16) : fallback;
    }

    boolean save(Path path) {
        String data = String.format(Locale.ROOT, """
            # VeilReach | 26.3
            # Change the toggle key under Controls > Key Binds > Miscellaneous.
            # Dwell time in milliseconds (50-5000), colors in #RRGGBB. Edit with the game closed.
            enabled=%s
            dwellMs=%d
            farColor=#%06X
            nearColor=#%06X
            readyColor=#%06X
            # Set to false for outlines only.
            showTextures=%s
            """, enabled, dwellMs, far, near, ready, showTextures);
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(tmp, data, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException ex) {
            LoggerFactory.getLogger("VeilReach").warn("Cannot save {}", path, ex);
            return false;
        }
    }
}
