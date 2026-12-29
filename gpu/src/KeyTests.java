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
    public static void tap() {
        boolean before=VeilReach.settings().enabled();
        event(29,1); event(29,2); event(29,0);
        require(VeilReach.settings().enabled()!=before,"Z must change the value once");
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
