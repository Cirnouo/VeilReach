package dev.veilreach;

import com.terraformersmc.modmenu.api.*;

public final class MenuEntry implements ModMenuApi {
    @Override public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return SettingsScreen::new;
    }
}
