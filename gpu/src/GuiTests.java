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
    static net.minecraft.client.gui.screens.Screen menu;
    private static void click(Minecraft mc,int x,int y) {
        var screen=mc.gui.screen();
        screen.mouseClicked(mouse(x,y),false);
        screen.mouseReleased(mouse(x,y));
    }
    private static void selectMod(Minecraft mc,String id) {
        var entries=fi.dy.masa.malilib.registry.Registry.CONFIG_SCREEN.getAllModsWithConfigScreens();
        var entry=entries.stream().filter(m->m.modId().equals(id)).findFirst().orElseThrow();
        int row=entries.indexOf(entry);
        check(row<10,"entry outside visible test dropdown");
        click(mc,mc.gui.screen().width-90,33+row*18);
    }
    public static void switcher(Minecraft mc) {
        menu=mc.gui.screen();
        fi.dy.masa.malilib.MaLiLibConfigs.Generic.ENABLE_CONFIG_SWITCHER.setBooleanValue(true);
        mc.gui.setScreen(new fi.dy.masa.malilib.MaLiLibConfigGui());
        click(mc,mc.gui.screen().width-90,14);
    }
    public static void enterMod(Minecraft mc) {
        selectMod(mc,"veilreach");
        check(mc.gui.screen() instanceof SettingsScreen,"open VeilReach from MaLiLib");
    }
    public static void compactSwitcher(Minecraft mc) {
        mc.options.guiScale().set(3);
        mc.resizeGui();
        click(mc,mc.gui.screen().width-90,14);
    }
    public static void leaveMod(Minecraft mc) {
        var page=(SettingsScreen)mc.gui.screen();
        check(page.onMouseScrolled(page.width-90,49,0,-1),"menu consumes scroll over preview");
        selectMod(mc,"malilib");
        check(mc.gui.screen() instanceof fi.dy.masa.malilib.MaLiLibConfigGui,"open MaLiLib from compact VeilReach");
        mc.options.guiScale().set(2);
        mc.resizeGui();
        mc.gui.setScreen(menu);
        System.out.println("SWITCHER PASS");
    }
    public static void open(Minecraft mc) {

        var controls=new ControlsScreen(null,mc.options);
        mc.gui.setScreen(controls);
        var button=find(controls);
        check(button!=null,"missing control");
        button.onPress(null);
        settings=(SettingsScreen)mc.gui.screen();
        var wide=Preview.scale(228,300);
        check(wide.block()<85 && wide.player()>140,"smaller table and taller avatar");
        var compact=Preview.scale(150,60);
        check(compact.player()<=60 && compact.player()>=compact.block()*2,"compact preview fits");
        check(settings.getConfigs().size()==15,"config count");
        settings.distance.setIntegerValue(20);
        check(settings.readDraft().visionDistance==16,"limit");
        settings.distance.setIntegerValue(5);
        exercisePreview(mc);
    }
    private static void stateClick(Minecraft mc,Preview.Controls c) {
        click(mc,c.state.getX()+c.state.getWidth()/2,c.state.getY()+8);
    }
    private static void slide(Minecraft mc,Preview.Controls c,double fraction) {
        var slider=c.slider;
        click(mc,slider.getX()+4+(int)Math.round(fraction*(slider.getWidth()-12)),slider.getY()+9);
        check(Math.abs(c.getValueRelative()-fraction)<.015,"preview slider tracks click");
    }
    private static void exercisePreview(Minecraft mc) {
        var p=settings.preview;
        double a=p.block.getValueRelative(), b=p.entity.getValueRelative();
        int block=p.block.mode, entity=p.entity.mode;
        for (int i=0;i<2;i++) {
            for (int j=0;j<4;j++) {
                stateClick(mc,p.entity);
                check(p.entity.mode==(entity+j+1)%4 && p.block.mode==(block+i)%2,"entity button isolated");
                check(mc.font.width(SettingsScreen.label(List.of("normal","attackOnly","useOnly","both").get(p.entity.mode)))<p.entity.state.getWidth()-4,"entity label fits");
            }
            stateClick(mc,p.block);
            check(p.entity.mode==entity && p.block.mode==(block+i+1)%2,"block button isolated");
        }
        slide(mc,p.block,0);
        check(p.entity.getValueRelative()==b,"block slider isolated");
        slide(mc,p.entity,1);
        check(p.block.distance()==0 && p.entity.distance()==5,"entity slider isolated");
        settings.distance.setIntegerValue(0);
        check(p.entity.distance()==0 && p.block.distance()==0,"disabled preview");
        settings.distance.setIntegerValue(16);
        check(p.entity.distance()==16 && p.block.distance()==0,"upper bound follows draft");
        check(mc.font.width(p.entity.getFormattedDisplayValue())<p.entity.slider.getWidth()-4,"slider label fits");
        settings.distance.setIntegerValue(5);
        p.block.setValueRelative(a);
        p.entity.setValueRelative(b);
        check(VeilReach.settings().values().visionDistance==5,"simulation must not change gameplay");
        System.out.println("INDEPENDENT PREVIEW PASS "+(settings.width<492?"compact":"wide"));
    }
    public static void preview(Minecraft mc,int mode) {
        var p=settings.preview;
        switch (mode) {
            case 1 -> {stateClick(mc,p.block);slide(mc,p.block,.2);slide(mc,p.entity,.8);}
            case 2 -> {stateClick(mc,p.entity);slide(mc,p.entity,.4);}
            case 3 -> {stateClick(mc,p.block);stateClick(mc,p.entity);slide(mc,p.block,.8);slide(mc,p.entity,.2);}
            case 4 -> {stateClick(mc,p.block);stateClick(mc,p.entity);slide(mc,p.block,.5);}
            default -> throw new AssertionError("preview step");
        }
        check(p.entity.mode==mode-1 && p.block.mode==(mode==3?0:1),"simultaneous readiness");
        check(VeilReach.settings().enabled(),"live preview must not change play");
    }
    public static void indicator(int index) {
        var p=settings.preview;
        // Click MaLiLib's actual option row so its label and the draft update together.
        if (settings.mode.getOptionListValue()!=SettingsScreen.Indicator.values()[index])
            click(Minecraft.getInstance(),190,169);
        check(settings.readDraft().indicatorMode.equals(SettingsScreen.Indicator.values()[index].name()),"indicator draft");
        check(p.entity.mode==1 && p.block.mode==1,"indicator change preserves readiness");
    }
    public static void narrow(Minecraft mc,boolean narrow) {
        var p=settings.preview;
        var a=p.block.getValueRelative();
        var b=p.entity.getValueRelative();
        mc.options.guiScale().set(narrow?3:2);
        mc.resizeGui();
        check((settings.width<492)==narrow,"window layout at scale "+mc.options.guiScale().get());
        check(p.block.mode==1 && p.entity.mode==3 && p.block.getValueRelative()==a && p.entity.getValueRelative()==b,
            "resize preserves both previews");
        exercisePreview(mc);
    }
    private static net.minecraft.client.input.MouseButtonEvent mouse(double x,double y) {
        return new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(1,0));
    }
    private static void dragList() {
        int x=dialog.width/2+Math.min(410,dialog.width-12)/2-6;
        int y=dialog.top, bottom=y+dialog.count*AllowlistDialog.ROW;
        int max=dialog.rows.size()-dialog.count;
        var selection=Set.copyOf(dialog.selected);
        check(max>0 && dialog.offset==0,"long list initially at top");
        if (!dialog.entities) {
            dialog.offset=1;
            dialog.mouseClicked(mouse(x,y+4),false);
            dialog.mouseReleased(mouse(x,y+4));
            check(dialog.offset==1,"grabbing the thumb does not jump");
            dialog.offset=0;
        }
        dialog.mouseClicked(mouse(x,y+5),false);
        dialog.mouseDragged(mouse(x-20,y+50),-20,45);
        check(dialog.offset>0 && dialog.offset<max,"drag tracks pointer beyond the thumb");
        dialog.mouseDragged(mouse(x-20,bottom+12),0,bottom-y-38);
        check(dialog.offset==max,"drag reaches last row");
        dialog.mouseReleased(mouse(x-20,bottom+12));
        dialog.mouseDragged(mouse(x,y),20,y-bottom-12);
        check(dialog.offset==max,"release ends drag");
        dialog.mouseClicked(mouse(x,bottom-4),false);
        dialog.mouseDragged(mouse(x,y-15),0,y-bottom-11);
        dialog.mouseReleased(mouse(x,y-15));
        check(dialog.offset==0 && selection.equals(dialog.selected),"drag to top without toggling rows");
        dialog.mouseClicked(mouse(x,(y+bottom)/2),false);
        dialog.mouseReleased(mouse(x,(y+bottom)/2));
        check(Math.abs(dialog.offset-max/2)<=1,"jump using scrollbar track");
        dialog.mouseClicked(mouse(x,y+1),false);
        dialog.mouseReleased(mouse(x,y+1));
        check(dialog.offset==0 && selection.equals(dialog.selected),"click track to top");
        System.out.println("DRAG PASS "+(dialog.entities?"entities":"blocks"));
    }
    private static void typeQuery(String id) {
        dialog.search.setValueWrapper("");
        dialog.search.setFocusedWrapper(true);
        id.codePoints().forEach(c->dialog.onCharTyped(new net.minecraft.client.input.CharacterEvent(c)));
        dialog.filter();
        check(dialog.query.equals(id) && !dialog.search.hasTooltip(),"full search without spurious length warning "+id);
        check(dialog.offset==0 && dialog.rows.stream().anyMatch(r->r.id().equals(id)),"search result "+id);
    }
    public static void blocks(Minecraft mc) {
        if (mc.gui.screen()==dialog) dialog.onKeyTyped(new net.minecraft.client.input.KeyEvent(41,0,0));
        check(mc.gui.screen()==settings,"return to settings before opening blocks");
        click(mc,30,settings.height-17);
        dialog=(AllowlistDialog)mc.gui.screen();
        check(!dialog.entities,"block picker button");
        dragList();
        int total=dialog.selected.size();
        typeQuery("minecraft:crafting_table");
        dialog.search.setValueWrapper("xyz_no_match_123");
        dialog.filter();
        check(dialog.rows.isEmpty(),"empty result");
        dialog.search.setValueWrapper("箱");
        dialog.filter();
        check(dialog.rows.size()>0 && dialog.selected.size()==total,"search");
    }
    public static void entities(Minecraft mc) {
        int total=dialog.selected.size();
        dialog.onMouseClicked(new net.minecraft.client.input.MouseButtonEvent(mc.getWindow().getGuiScaledWidth()/2,
            dialog.top+10,new net.minecraft.client.input.MouseButtonInfo(1,0)),false);
        check(Math.abs(total-dialog.selected.size())==1,"real row click");
        dialog.selected.clear();
        dialog.accept();
        check(settings.draft.blocks.isEmpty() && VeilReach.settings().values().blocks==null,"draft only");
        click(mc,130,settings.height-17);
        dialog=(AllowlistDialog)mc.gui.screen();
        dialog.search.setValueWrapper("");
        dialog.filter();
        check(dialog.rows.size()>100 && !dialog.selected.contains("minecraft:item"),"all types");
    }
    public static void samples(Minecraft mc) {
        if (mc.level==null) {
            settings=new SettingsScreen(mc.gui.screen());
            mc.gui.setScreen(settings);
            settings.dialog(true);
            dialog=(AllowlistDialog)mc.gui.screen();
        }
        check(dialog.all.stream().noneMatch(r->r.text().isBlank()),"blank entity name");
        var cart=dialog.all.stream().filter(r->r.id().equals("minecraft:chest_minecart")).findFirst().orElseThrow();
        check(cart.text().contains("矿车"),"localized cart name: "+cart.text());
        dialog.search.setValueWrapper("马");
        dialog.filter();
        check(dialog.rows.stream().anyMatch(r->r.id().equals("minecraft:horse")),"localized horse search");
        dialog.search.setValueWrapper("");
        dialog.filter();
        long masked=dialog.all.stream().filter(r->((net.minecraft.world.entity.EntityType<?>)r.entry()).getDescription().getString().isBlank()).count();
        System.out.println("NAME CHECK PASS masked="+masked+" restored="+cart.text());
        dragList();
        var samples=new Samples();
        for (var type:List.of(net.minecraft.world.entity.EntityTypes.CREEPER, net.minecraft.world.entity.EntityTypes.ZOMBIE,
            net.minecraft.world.entity.EntityTypes.COW, net.minecraft.world.entity.EntityTypes.SHEEP,
            net.minecraft.world.entity.EntityTypes.VILLAGER,net.minecraft.world.entity.EntityTypes.CHEST_MINECART))
            check(samples.state(type)!=null,"native model "+type);
        var entries=List.of("player","cow","sheep","villager","chest_minecart","creeper","ender_dragon","marker","zombie");
        dialog.rows=entries.stream().map(s->dialog.all.stream().filter(r->r.id().equals("minecraft:"+s)).findFirst().orElseThrow()).toList();
        dialog.offset=0;
    }
    public static void maskedNames() {
        var ids=List.of("chest_minecart","dark_oak_chest_boat","donkey","hopper_minecart","horse",
            "jungle_chest_boat","llama","mangrove_chest_boat","mule","nautilus","oak_chest_boat","pale_oak_chest_boat");
        dialog.rows=ids.stream().map(id->dialog.all.stream().filter(r->r.id().equals("minecraft:"+id)).findFirst().orElseThrow()).toList();
        dialog.offset=0;
    }
    private static Set<String> beforeDrag;
    private static double lastY;
    private static int thumbX;
    // Exercise actual dragging across successive rendered frames, then park on the painting.
    public static boolean scroll(int index) {
        if (index==0) {
            dialog.rows=dialog.all;
            dialog.offset=0;
            beforeDrag=Set.copyOf(dialog.selected);
            thumbX=dialog.width/2+Math.min(410,dialog.width-12)/2-6;
            lastY=dialog.top+4;
            dialog.mouseClicked(mouse(thumbX,lastY),false);
            return false;
        }
        int count=dialog.count, span=count*AllowlistDialog.ROW, max=dialog.rows.size()-count;
        int thumb=Math.max(14,span*count/dialog.rows.size());
        var painting=dialog.rows.stream().filter(r->r.id().equals("minecraft:painting")).findFirst().orElseThrow();
        int center=Math.clamp(dialog.rows.indexOf(painting)-count/2,0,max);
        int pages=Math.ceilDiv(max,count);
        int target=index<=pages?Math.min(max,index*count):Math.max(center,max-(index-pages)*count);
        double y=dialog.top+4+(double)target*(span-thumb)/max;
        dialog.mouseDragged(mouse(thumbX,y),0,y-lastY);
        lastY=y;
        check(dialog.offset==target,"visible page tracks the thumb");
        return index>pages && target==center;
    }
    public static void endScroll(Minecraft mc) {
        check(dialog.rows.subList(dialog.offset,dialog.offset+dialog.count).stream()
            .anyMatch(r->r.id().equals("minecraft:painting")),"painting on screen while held");
        dialog.mouseReleased(mouse(thumbX,lastY));
        check(beforeDrag.equals(dialog.selected),"painting drag leaves selection unchanged");
        typeQuery("minecraft:painting");
        check(dialog.rows.size()==1,"exact painting result");
        click(mc,dialog.width/2,dialog.top+10);
        check(dialog.selected.contains("minecraft:painting")!=beforeDrag.contains("minecraft:painting"),
            "toggle the filtered painting");
        click(mc,dialog.width/2,dialog.top+10);
        check(beforeDrag.equals(dialog.selected),"restore painting selection");
        dialog.search.setValueWrapper("");
        dialog.filter();
        System.out.println("PAINTING SEARCH PASS "+(mc.level==null?"menu":"world"));
        System.out.println("PAINTING DRAG PASS "+(mc.level==null?"menu":"world"));
    }
    public static void closeSamples(Minecraft mc) {
        mc.gui.setScreen(settings.getParent());
    }
    static Set<String> before;
    public static void pack(Minecraft mc) {
        settings=new SettingsScreen(null);
        mc.gui.setScreen(settings);
        settings.dialog(false);
        dialog=(AllowlistDialog)mc.gui.screen();
        dialog.search.setValueWrapper("石头");
        dialog.filter();
        check(!dialog.rows.isEmpty(),"search stone");
        dialog.selected.add("minecraft:stone");
        dialog.search.setValueWrapper("箱子"); dialog.filter();
        before=Set.copyOf(dialog.selected);
        dialog.accept();
        settings.nearModel.setIntegerValue(17);
        settings.preview.block.setValueRelative(.1);
    }
    public static void showPack(Minecraft mc) {
        mc.gui.setScreen(settings);
        settings.dialog(false);
        dialog=(AllowlistDialog)mc.gui.screen();
        check(before.equals(dialog.selected),"pack reload changed selection");
        check(settings.preview.block.getValueRelative()==.1 && settings.preview.entity.getValueRelative()==.4,"preview preserved on reload");
        dialog.accept();
    }
    public static void checkPack(Minecraft mc) {
        check(settings.readDraft().nearModelTransparency==17 && settings.draft.blocks.equals(before),
            "pack reload lost preferences");
    }
    public static void finish(Minecraft mc) {
        dialog.onKeyTyped(new net.minecraft.client.input.KeyEvent(41,0,0));
        check(mc.gui.screen()==settings && settings.draft.entities==null,"cancel entity edits");
        settings.onKeyTyped(new net.minecraft.client.input.KeyEvent(41,0,0));
        check(VeilReach.settings().values().blocks==null,"cancel page");
        mc.gui.setScreen(null);
        settings=new SettingsScreen(null);
        mc.gui.setScreen(settings);
        settings.delay.setIntegerValue(475);
        settings.near.setValueFromString("#1122FF");
        settings.near.setValueFromString("invalid");
        settings.accept();
        var stored=Settings.load(mc.gameDirectory.toPath().resolve("config/veilreach.properties")).values();
        check(stored.dwellMs==475 && stored.nearColor.equals("#1122FF"),"saved settings");
        var reopened=new SettingsScreen(null);
        check(reopened.preview.block.mode==0 && reopened.preview.entity.mode==0 &&
            reopened.preview.block.getValueRelative()==.4 && reopened.preview.entity.getValueRelative()==.4,"preview is temporary");
        check(reopened.delay.getIntegerValue()==475 && reopened.near.getStringValue().equals("#1122FF"),"reopen");
        mc.gui.setScreen(reopened);
        reopened.enabled.setBooleanValue(false);
        reopened.enabled.getKeybind().setValueFromString("LEFT_CONTROL,Z");
        reopened.draft.blocks=Set.of("minecraft:stone","minecraft:chest");
        reopened.accept();
        System.out.println("GUI PASS");
    }
}
