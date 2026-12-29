package dev.veilreach;

import java.nio.file.Path;

/** A snapshot shared by rendering and input. Edits use a fresh Preferences copy. */
record Settings(Preferences values) {
    static final Settings DEFAULT = new Settings(new Preferences());
    boolean enabled() { return values.enabled; }
    int dwellMs() { return values.dwellMs; }
    int far() { return Preferences.number(values.farColor); }
    int near() { return Preferences.number(values.nearColor); }
    int ready() { return Preferences.number(values.readyColor); }
    boolean showTextures() { return values.farModelTransparency != 100 || values.nearModelTransparency != 100; }
    Preferences edit() { return Preferences.decode(values.encode()); }
    Settings toggle() {
        var next=edit();
        next.enabled=!next.enabled;
        return new Settings(next);
    }
    static Settings load(Path path) { return new Settings(ConfigStore.read(path)); }
    boolean save(Path path) { return ConfigStore.write(path,values); }
}
