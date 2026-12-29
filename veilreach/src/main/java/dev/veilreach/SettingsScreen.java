package dev.veilreach;

import fi.dy.masa.malilib.config.*;
import fi.dy.masa.malilib.config.options.*;
import fi.dy.masa.malilib.gui.GuiConfigsBase;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** All widgets edit a private draft, including the two keybinds. */
public final class SettingsScreen extends GuiConfigsBase {
    static String label(String key, Object... args) {
        return Component.translatable("veilreach.name."+key,args).getString();
    }

    enum Indicator implements IConfigOptionListEntry {
        COLOR, ICON, TEXT, PLAIN;
        public String getStringValue() { return name(); }
        public String getDisplayName() { return label(name()); }
        public Indicator cycle(boolean next) { return values()[(ordinal()+(next?1:3))%4]; }
        public Indicator fromString(String name) {
            try { return valueOf(name); } catch (IllegalArgumentException e) { return COLOR; }
        }
    }

    static final class Hex extends ConfigColor {
        Hex(String id, String value) { super("veilreach.name."+id,"0xFF"+value.substring(1)); }
        @Override public String getStringValue() {
            return String.format(Locale.ROOT,"#%06X",getIntegerValue() & 0xffffff);
        }
        @Override public void setValueFromString(String text) {
            String value=Preferences.rgb(text.trim(),null);
            if (value!=null) setIntegerValue(0xff000000 | Preferences.number(value));
        }
    }

    final Preview preview=new Preview(this);
    final Preferences draft=VeilReach.settings().edit();
    final ConfigBooleanHotkeyed enabled=new ConfigBooleanHotkeyed("veilreach.name.enabled",true,"Z");
    final ConfigHotkey configure=new ConfigHotkey("veilreach.name.configure","");
    final ConfigBoolean separate=new ConfigBoolean("veilreach.name.independent",false);
    final ConfigOptionList mode=new ConfigOptionList("veilreach.name.mode",Indicator.COLOR);
    final ConfigInteger distance=number("distance",5,16);
    final ConfigInteger delay=number("delay",350,5000);
    final ConfigInteger farModel=number("farModel",84,100);
    final ConfigInteger nearModel=number("nearModel",4,100);
    final ConfigInteger farLine=number("farLine",79,100);
    final ConfigInteger nearLine=number("nearLine",11,100);
    final Hex far=new Hex("far","#A4E8FF"), near=new Hex("near","#079DFF");
    final Hex ready=new Hex("ready","#FFBC18"), attack=new Hex("attack","#FF5555"), use=new Hex("use","#55FF55");
    private final List<ConfigOptionWrapper> rows=ConfigOptionWrapper.createFor(List.of(
        enabled,configure,distance,delay,separate,mode,farModel,nearModel,farLine,nearLine,far,near,ready,attack,use));

    static ConfigInteger number(String name,int initial,int max) {
        return new ConfigInteger("veilreach.name."+name,initial,0,max,true);
    }
    public SettingsScreen(Screen parent) {
        super(8,27,"veilreach",parent,"veilreach.name.title");
        setParent(parent);
        enabled.setBooleanValue(draft.enabled);
        enabled.getKeybind().setValueFromJsonElement(Keys.toggle.getKeybind().getAsJsonElement());
        configure.getKeybind().setValueFromJsonElement(Keys.open.getKeybind().getAsJsonElement());
        separate.setBooleanValue(draft.independentLocks);
        mode.setOptionListValue(Indicator.valueOf(draft.indicatorMode));
        distance.setIntegerValue(draft.visionDistance);
        delay.setIntegerValue(draft.dwellMs);
        farModel.setIntegerValue(draft.farModelTransparency);
        nearModel.setIntegerValue(draft.nearModelTransparency);
        farLine.setIntegerValue(draft.farOutlineTransparency);
        nearLine.setIntegerValue(draft.nearOutlineTransparency);
        far.setValueFromString(draft.farColor);
        near.setValueFromString(draft.nearColor);
        ready.setValueFromString(draft.readyColor);
        attack.setValueFromString(draft.attackColor);
        use.setValueFromString(draft.interactionColor);
    }
    @Override public List<ConfigOptionWrapper> getConfigs() { return rows; }
    @Override protected boolean useKeybindSearch() { return false; }
    private int lastWidth,lastHeight;
    private boolean compact() {return width<492 || height<227;}
    private int sidebar() {return Math.clamp(width/3,156,228);}
    private int compactHeight() {return Math.clamp(height/4,62,84);}
    @Override protected int getBrowserWidth() { return compact()?width-16:width-sidebar()-24; }
    @Override protected int getBrowserHeight() { return height-60-(compact()?compactHeight()+3:0); }
    @Override protected int getConfigWidth() {
        int label=0;
        for (var row:rows) label=Math.max(label,Minecraft.getInstance().font.width(row.getConfig().getConfigGuiDisplayName()));
        return Math.max(122,Math.min(260,getBrowserWidth()-label-73));
    }
    void button(String key,int x,int y,int w,Runnable action) {
        addButton(new ButtonGeneric(x,y,w,20,label(key)),(b,mouse)->action.run());
    }
    @Override public void initGui() {
        int y=27+(compact()?compactHeight()+3:0);
        if (y!=getListY() || lastWidth!=width || lastHeight!=height) {
            int offset=lastWidth==0?0:getListWidget().getScrollbar().getValue();
            if (lastWidth!=0) getListWidget().applyPendingModifications();
            setListPosition(8,y);
            reCreateListWidget();
            getListWidget().getScrollbar().setValue(offset);
            lastWidth=width;
            lastHeight=height;
        }
        super.initGui();
        if (compact()) preview.init(8,27,width-16,compactHeight(),true);
        else preview.init(width-sidebar()-8,28,sidebar(),height-62,false);
        int bw=Math.min(92,(width-31)/4), bottom=height-26;
        button("blocks",8,bottom,bw,()->dialog(false));
        button("entities",13+bw,bottom,bw,()->dialog(true));
        button("cancel",width-13-2*bw,bottom,bw,()->closeGui(true));
        button("done",width-8-bw,bottom,bw,this::accept);
    }
    @Override public boolean onMouseClicked(net.minecraft.client.input.MouseButtonEvent click,boolean twice) {
        // MaLiLib dispatches buttons before widgets. The compact preview button sits under the open menu.
        if (modSwitchWidget!=null && modSwitchWidget.isMouseOver((int)click.x(),(int)click.y()))
            return modSwitchWidget.onMouseClicked(click,twice);
        return super.onMouseClicked(click,twice);
    }

    @Override public boolean onMouseScrolled(double x,double y,double horizontal,double vertical) {
        // The native dropdown updates its scroll bar but reports the event as unhandled.
        if (modSwitchWidget!=null && modSwitchWidget.isMouseOver((int)x,(int)y)) {
            modSwitchWidget.onMouseScrolled(x,y,horizontal,vertical);
            return true;
        }
        return super.onMouseScrolled(x,y,horizontal,vertical);
    }
    @Override protected void drawHoveredWidget(fi.dy.masa.malilib.render.GuiContext ctx,int mx,int my) {
        super.drawHoveredWidget(ctx,mx,my);
        // Keep the menu above the slider and list even when the pointer leaves the dropdown.
        if (modSwitchWidget!=null && hoveredWidget!=modSwitchWidget && shouldRenderHoverStuff())
            modSwitchWidget.postRenderHovered(ctx,mx,my,false);
    }
    @Override protected void drawScreenBackground(fi.dy.masa.malilib.render.GuiContext ctx,int mx,int my) {
        super.drawScreenBackground(ctx,mx,my);
        preview.paint(ctx.getGuiGraphics());
    }
    void dialog(boolean entities) {
        getListWidget().applyPendingModifications();
        minecraft.gui.setScreen(new AllowlistDialog(this,entities));
    }
    Preferences readDraft() {
        draft.enabled=enabled.getBooleanValue();
        draft.independentLocks=separate.getBooleanValue();
        draft.indicatorMode=mode.getOptionListValue().getStringValue();
        draft.visionDistance=distance.getIntegerValue();
        draft.dwellMs=delay.getIntegerValue();
        draft.farModelTransparency=farModel.getIntegerValue();
        draft.nearModelTransparency=nearModel.getIntegerValue();
        draft.farOutlineTransparency=farLine.getIntegerValue();
        draft.nearOutlineTransparency=nearLine.getIntegerValue();
        draft.farColor=far.getStringValue();
        draft.nearColor=near.getStringValue();
        draft.readyColor=ready.getStringValue();
        draft.attackColor=attack.getStringValue();
        draft.interactionColor=use.getStringValue();
        return draft;
    }
    void accept() {
        getListWidget().applyPendingModifications();
        readDraft();
        draft.hotkeys.add("toggle",enabled.getKeybind().getAsJsonElement());
        draft.hotkeys.add("settings",configure.getKeybind().getAsJsonElement());
        if (!VeilReach.commitDraft(new Settings(Preferences.decode(draft.encode())))) {
            addMessage(fi.dy.masa.malilib.gui.Message.MessageType.ERROR,"veilreach.draft_failed");
            return;
        }
        Keys.refresh(draft);
        Minecraft.getInstance().options.save();
        closeGui(true);
    }
    @Override protected void onSettingsChanged() { /* Only accept() publishes the draft. */ }
}
