package dev.veilreach;

import fi.dy.masa.malilib.event.InputEventHandler;
import fi.dy.masa.malilib.hotkeys.KeybindMulti;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import com.mojang.blaze3d.platform.InputConstants;

public final class KeyTests {
    private static void event(int key, int action) {
        var e=new KeyEvent(key,0,0);
        KeybindMulti.onKeyInputPre(e,action);
        ((InputEventHandler)InputEventHandler.getKeybindManager()).onKeyInput(e,action,Minecraft.getInstance());
    }
    private static void require(boolean ok,String message) {
        if (!ok) throw new AssertionError("keys: "+message);
    }
    public static void onlyUse() {
        require(VeilReach.readyButtons()==Cue.USE,"spear leaves only block use ready");
    }
    public static void tap() {
        boolean before=VeilReach.settings().enabled();
        event(29,1); event(29,2); event(29,0);
        require(VeilReach.settings().enabled()!=before,"Z must change the value once");
    }
    public static void entry(Minecraft mc) {
        Keys.SETTINGS.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_F8));
        event(InputConstants.KEY_F8,1);event(InputConstants.KEY_F8,0);
        require(mc.gui.screen() instanceof SettingsScreen,"independent settings hotkey");
        mc.gui.setScreen(null);
        Keys.SETTINGS.setKey(InputConstants.UNKNOWN);
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu")) {
            try {
                var method=Class.forName("com.terraformersmc.modmenu.ModMenu").getMethod(
                    "getConfigScreen",String.class,net.minecraft.client.gui.screens.Screen.class);
                require(method.invoke(null,"veilreach",null) instanceof SettingsScreen,"Mod Menu entry");
                System.out.println("MOD MENU PASS");
            } catch (ReflectiveOperationException ex) {throw new AssertionError(ex);}
        }
        System.out.println("SETTINGS KEY PASS");
    }
    public static void restart(Minecraft mc) {
        require(!VeilReach.settings().enabled() && Keys.TOGGLE.getTranslatedKeyMessage().getString().contains("Z")
            && Keys.toggle.getKeybind().getKeys().size()==2,"disabled and Ctrl+Z survived restart");
        require(VeilReach.settings().values().blocks.contains("minecraft:stone"),"allowlist survived restart");
        var screen=new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(mc.gui.screen(),mc.options);
        mc.gui.setScreen(screen);
    }
    public static void checkScreen(Minecraft mc) {
        // Controlling swaps the vanilla screen. Inspect the actual initialized screen.
        var screen=mc.gui.screen();
        System.out.println("Active controls "+screen.getClass().getName());
        String chord=Keys.TOGGLE.getTranslatedKeyMessage().getString();
        require(mc.font.width(chord)<=68,"short visible Ctrl+Z label");
        for (var child:screen.children()) {
            if (!(child instanceof net.minecraft.client.gui.components.AbstractSelectionList<?> list)) continue;
            System.out.println("Checking "+list.getClass().getName()+" rows "+list.children().size());
            for(int index=0;index<list.children().size();index++) {
                Object entry=list.children().get(index);
                if (!(entry instanceof net.minecraft.client.gui.components.events.ContainerEventHandler container)) continue;
                for (var button:container.children()) {
                    if (button instanceof net.minecraft.client.gui.components.AbstractButton trace
                        && trace.getMessage().getString().contains("Z")) System.out.println("Control: "+trace.getMessage().getString());
                    if (button instanceof net.minecraft.client.gui.components.AbstractButton b
                        && b.getMessage().getString().contains(chord)) {
                        list.setScrollAmount(list.getRowTop(index)-screen.height/2);
                        System.out.println("VISIBLE CHORD "+chord);
                        System.out.println("RESTART PASS");
                        return;
                    }
                }
            }
        }
        throw new AssertionError("No control for "+chord);
    }
    public static void run() {
        require(Keys.registered && java.util.Arrays.asList(Minecraft.getInstance().options.keyMappings)
            .containsAll(java.util.List.of(Keys.TOGGLE,Keys.SETTINGS)),"both vanilla rows");
        var p=VeilReach.settings().edit();
        boolean before=p.enabled;
        var chord=new com.google.gson.JsonObject();
        chord.addProperty("keys","LEFT_CONTROL,Z");
        p.hotkeys.add("toggle",chord);
        Keys.refresh(p);
        require(Keys.TOGGLE.isUnbound() && Keys.TOGGLE.getTranslatedKeyMessage().getString().contains("Z"),"chord mirror");
        event(29,1); event(29,0);
        require(VeilReach.settings().enabled()==before,"no bare Z");
        event(224,1); event(29,1); event(29,2); event(29,0); event(224,0);
        require(VeilReach.settings().enabled()!=before,"Ctrl+Z");
        Keys.TOGGLE.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_G));
        event(InputConstants.KEY_G,1);event(InputConstants.KEY_G,0);
        require(VeilReach.settings().enabled()==before,"G rebind");
        Keys.TOGGLE.setKey(InputConstants.UNKNOWN);
        require(Keys.toggle.getKeybind().getKeys().isEmpty(),"unbind");
        Keys.TOGGLE.setKey(Keys.TOGGLE.getDefaultKey());
        net.minecraft.client.KeyMapping.resetMapping();
        require(Keys.TOGGLE.isDefault(),"reset");
        System.out.println("KEY EVENTS PASS");
    }
}
