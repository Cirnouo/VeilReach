package dev.veilreach;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;

public final class GuiTests {
    static SettingsScreen settings;
    static AllowlistDialog dialog;
    private static void check(boolean ok,String name) {if (!ok) throw new AssertionError("GUI "+name);}
    static AbstractButton find(GuiEventListener node) {
        if (node instanceof AbstractButton b && b.getMessage().getString().contains("VeilReach")) return b;
        if (node instanceof ContainerEventHandler panel) for (var child:panel.children()) {
            var found=find(child);
            if (found!=null) return found;
        }
        return null;
    }
    public static void open(Minecraft mc) {
        mc.player.closeContainer();
        var controls=new ControlsScreen(null,mc.options);
        mc.gui.setScreen(controls);
        var button=find(controls);
        check(button!=null,"missing control");
        button.onPress(null);
        settings=(SettingsScreen)mc.gui.screen();
        check(settings.getConfigs().size()==15,"config count");
        settings.distance.setIntegerValue(20);
        check(settings.readDraft().visionDistance==16,"limit");
        settings.distance.setIntegerValue(5);
    }
    public static void blocks(Minecraft mc) {
        settings.dialog(false);
        dialog=(AllowlistDialog)mc.gui.screen();
        int total=dialog.selected.size();
        dialog.search.setValueWrapper("xyz_no_match_123");
        dialog.filter();
        check(dialog.rows.isEmpty(),"empty result");
        dialog.search.setValueWrapper("箱");
        dialog.filter();
        check(dialog.rows.size()>0 && dialog.selected.size()==total,"search");
    }
    public static void entities(Minecraft mc) {
        dialog.selected.clear();
        dialog.accept();
        check(settings.draft.blocks.isEmpty() && VeilReach.settings().values().blocks==null,"draft only");
        settings.dialog(true);
        dialog=(AllowlistDialog)mc.gui.screen();
        dialog.search.setValueWrapper("");
        dialog.filter();
        check(dialog.rows.size()>100 && !dialog.selected.contains("minecraft:item"),"all types");
    }
    public static void finish(Minecraft mc) {
        dialog.onKeyTyped(new net.minecraft.client.input.KeyEvent(41,0,0));
        check(mc.gui.screen()==settings && settings.draft.entities==null,"cancel entity edits");
        settings.onKeyTyped(new net.minecraft.client.input.KeyEvent(41,0,0));
        check(VeilReach.settings().values().blocks==null,"cancel page");
        mc.gui.setScreen(null);
        System.out.println("GUI PASS");
    }
}
