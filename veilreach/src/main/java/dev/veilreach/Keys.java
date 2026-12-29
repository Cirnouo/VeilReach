package dev.veilreach;

import com.mojang.blaze3d.platform.InputConstants;
import fi.dy.masa.malilib.config.options.ConfigBooleanHotkeyed;
import fi.dy.masa.malilib.config.options.ConfigHotkey;
import fi.dy.masa.malilib.event.InitializationHandler;
import fi.dy.masa.malilib.event.InputEventHandler;
import fi.dy.masa.malilib.hotkeys.*;
import fi.dy.masa.malilib.registry.Registry;
import fi.dy.masa.malilib.util.data.ModInfo;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** A single dispatcher owns both hotkeys. Vanilla mirrors single keys for conflict detection. */
public final class Keys implements ClientModInitializer, IKeybindProvider {
    static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("veilreach","keys"));
    static final Mirror TOGGLE = new Mirror("toggle", InputConstants.KEY_Z);
    static final Mirror SETTINGS = new Mirror("settings", InputConstants.UNKNOWN.getValue());
    static boolean registered;
    static ConfigBooleanHotkeyed toggle;
    static ConfigHotkey open;

    @Override public void onInitializeClient() {
        InitializationHandler.getInstance().registerInitializationHandler(this::register);
    }
    private void register() {
        toggle = new ConfigBooleanHotkeyed("veilreach.enabled",true,"Z");
        open = new ConfigHotkey("veilreach.configure","");
        TOGGLE.bind(toggle.getKeybind());
        SETTINGS.bind(open.getKeybind());
        toggle.getKeybind().setCallback((action,key) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gui.screen() != null) return false;
            VeilReach.toggle(mc);
            toggle.setBooleanValue(VeilReach.settings().enabled());
            return true;
        });
        open.getKeybind().setCallback((action,key) -> {
            Minecraft mc=Minecraft.getInstance();
            if (mc.gui.screen()!=null) return false;
            mc.gui.setScreen(new SettingsScreen(null));
            return true;
        });
        registered = true;
        InputEventHandler.getKeybindManager().registerKeybindProvider(this);
        refresh(VeilReach.settings().values());
        Registry.CONFIG_SCREEN.registerConfigScreenFactory(
            new ModInfo("veilreach","VeilReach",()->new SettingsScreen(null)));
    }
    static void refresh(Preferences p) {
        toggle.setBooleanValue(p.enabled);
        TOGGLE.read(p);
        SETTINGS.read(p);
        KeyMapping.resetMapping();
        InputEventHandler.getKeybindManager().updateUsedKeys();
    }
    @Override public void addKeysToMap(IKeybindManager manager) {
        manager.addKeybindToMap(toggle.getKeybind());
        manager.addKeybindToMap(open.getKeybind());
    }
    @Override public void addHotkeys(IKeybindManager manager) {
        manager.addHotkeysForCategory("VeilReach","key.category.veilreach.keys",List.of(toggle,open));
    }

    static final class Mirror extends KeyMapping {
        final String id;
        private IKeybind actual;
        Mirror(String id,int code) {
            super("key.veilreach."+id,code,CATEGORY);
            this.id=id;
        }
        void bind(IKeybind key) {
            actual=key;
            setActual(InputConstants.getKey(saveString()));
        }
        void read(Preferences p) {
            if (p.hotkeys.has(id)) actual.setValueFromJsonElement(p.hotkeys.get(id));
            var list=actual.getKeys();
            InputConstants.Key value=InputConstants.UNKNOWN;
            if (list.size()==1) {
                int k=list.getFirst();
                if (k>0) value=InputConstants.Type.KEYBOARD.getOrCreate(k);
                else if (k<0 && k>=-100) value=InputConstants.Type.MOUSE.getOrCreate(k+100);
            }
            super.setKey(value);
        }
        private void setActual(InputConstants.Key key) {
            actual.clearKeys();
            if (!key.equals(InputConstants.UNKNOWN))
                actual.addKey(key.getValue() - (key.getType()==InputConstants.Type.MOUSE ? 100 : 0));
        }
        @Override public void setKey(InputConstants.Key key) {
            super.setKey(key);
            if (!registered) return;
            setActual(key);
            var p=VeilReach.settings().edit();
            p.hotkeys.add(id,actual.getAsJsonElement());
            VeilReach.save(new Settings(p));
            InputEventHandler.getKeybindManager().updateUsedKeys();
        }
        private boolean chord() {return actual != null && actual.getKeys().size()>1;}
        @Override public boolean isDefault() {return !chord() && super.isDefault();}
        @Override public Component getTranslatedKeyMessage() {
            if (!chord()) return super.getTranslatedKeyMessage();
            // Vanilla's narrow binding buttons otherwise scroll the trigger key out of view.
            String display=actual.getKeysDisplayString()
                .replace("LEFT_CONTROL","LCtrl").replace("RIGHT_CONTROL","RCtrl")
                .replace("LEFT_SHIFT","LShift").replace("RIGHT_SHIFT","RShift")
                .replace("LEFT_ALT","LAlt").replace("RIGHT_ALT","RAlt")
                .replace("LEFT_SUPER","LWin").replace("RIGHT_SUPER","RWin")
                .replace(" + ","+");
            return Component.literal(display);
        }
    }
}
