package dev.veilreach;

import fi.dy.masa.malilib.gui.GuiDialogBase;
import fi.dy.masa.malilib.gui.GuiTextFieldGeneric;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.render.GuiContext;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.data.AtlasIds;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.painting.PaintingVariants;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import static dev.veilreach.SettingsScreen.label;

final class AllowlistDialog extends GuiDialogBase {
    record Row(String id,String text,Object entry,boolean initial) {}
    static final int ROW=26;
    final SettingsScreen owner;
    final boolean entities;
    final List<Row> all=new ArrayList<>();
    List<Row> rows;
    final Set<String> selected=new LinkedHashSet<>();
    GuiTextFieldGeneric search;
    private final Map<Object,net.minecraft.world.item.ItemStack> icons=new IdentityHashMap<>();
    private Object iconModels;
    private final Samples samples=new Samples();
    private net.minecraft.locale.Language language;
    String query="";
    int offset, top, count;
    private double grip=-1;
    private int trackX() { return dialogLeft+dialogWidth-12; }
    private int trackHeight() { return count*ROW; }
    private int maxOffset() { return Math.max(0,rows.size()-count); }
    private int thumbHeight() { return Math.max(14,trackHeight()*count/Math.max(count,rows.size())); }
    private int thumbY() {
        return top+(int)Math.round((double)offset*(trackHeight()-thumbHeight())/Math.max(1,maxOffset()));
    }
    private void dragTo(double mouseY) {
        double fraction=(mouseY-top-grip)/Math.max(1,trackHeight()-thumbHeight());
        offset=(int)Math.round(Math.clamp(fraction,0,1)*maxOffset());
    }

    AllowlistDialog(SettingsScreen owner, boolean entities) {
        this.owner=owner;
        setParent(owner);
        this.entities=entities;
        loadRows();
        var original=entities ? owner.draft.entities : owner.draft.blocks;
        if (original==null) defaults(); else selected.addAll(original);
        rows=all;
    }
    private void loadRows() {
        language=net.minecraft.locale.Language.getInstance();
        all.clear();
        if (entities) BuiltInRegistries.ENTITY_TYPE.forEach(type -> {
            var id=BuiltInRegistries.ENTITY_TYPE.getKey(type);
            all.add(new Row(id.toString(),RegistryNames.label(id,type.getDescriptionId(),type.getDescription().getString()),
                type,Allowlist.defaultEntity(type)));
        });
        else BuiltInRegistries.BLOCK.forEach(block -> {
            var id=BuiltInRegistries.BLOCK.getKey(block);
            all.add(new Row(id.toString(),RegistryNames.label(id,block.getDescriptionId(),block.getName().getString()),
                block,Allowlist.defaultBlock(block)));
        });
        all.sort(Comparator.comparing(Row::text,String.CASE_INSENSITIVE_ORDER).thenComparing(Row::id));
    }
    private void defaults() {
        selected.clear();
        for (Row row:all) if (row.initial) selected.add(row.id);
    }
    private void button(String key,int x,int w,Runnable action) {
        addButton(new ButtonGeneric(x,dialogTop+dialogHeight-25,w,19,label(key)),(b,k)->action.run());
    }
    @Override public void initGui() {
        grip=-1;
        super.initGui();
        setWidthAndHeight(Math.min(410,width-12),Math.min(400,height-10));
        centerOnScreen();
        top=dialogTop+47;
        count=Math.max(1,(dialogHeight-76)/ROW);
        offset=Math.clamp(offset,0,Math.max(0,rows.size()-count));
        search=new GuiTextFieldGeneric(dialogLeft+9,dialogTop+24,dialogWidth-18,17,font);
        search.setHint(net.minecraft.network.chat.Component.literal(label("search")));
        // A color field can lower MaLiLib's shared STRING limit to 12. A query accepts
        // any text that fits this widget, including incomplete IDs, with no validation hint.
        addTextField(search,field->{field.clearHoverTooltip();return true;});
        search.setMaxLength(256);
        search.setValueWrapper(query);
        search.setFocusedWrapper(true);
        minecraft.textInputManager().startTextInput(this);
        int w=(dialogWidth-24)/5;
        button("all",dialogLeft+6,w,()->rows.forEach(r->selected.add(r.id)));
        button("none",dialogLeft+9+w,w,()->rows.forEach(r->selected.remove(r.id)));
        button("defaults",dialogLeft+12+2*w,w,this::defaults);
        button("cancel",dialogLeft+15+3*w,w,()->closeGui(true));
        button("done",dialogLeft+18+4*w,w,this::accept);
    }
    void accept() {
        Set<String> value=new LinkedHashSet<>(selected);
        if (entities) owner.draft.entities=value;
        else owner.draft.blocks=value;
        closeGui(true);
    }
    void filter() {
        String input=search.getTextWrapper();
        boolean changed=language!=net.minecraft.locale.Language.getInstance();
        if (changed) loadRows();
        if (!changed && input.equals(query)) return;
        grip=-1;
        query=input;
        String lower=input.strip().toLowerCase(Locale.ROOT);
        rows=lower.isEmpty()?all:all.stream().filter(row->row.text.toLowerCase(Locale.ROOT).contains(lower)
            || row.id.contains(lower)).toList();
        offset=0;
    }
    @Override public boolean onKeyTyped(KeyEvent input) {
        if (input.key()==41) {closeGui(true);return true;}
        return super.onKeyTyped(input);
    }
    @Override public boolean onMouseScrolled(double x,double y,double horizontal,double amount) {
        if (grip>=0) return true;
        offset=Math.clamp(offset-(int)Math.signum(amount)*Math.min(3,count),0,Math.max(0,rows.size()-count));
        return true;
    }
    @Override public boolean onMouseClicked(MouseButtonEvent event,boolean twice) {
        filter();
        if (event.input()==1 && maxOffset()>0 && event.x()>=trackX() && event.x()<dialogLeft+dialogWidth
                && event.y()>=top && event.y()<top+trackHeight()) {
            double local=event.y()-thumbY();
            if (local>=0 && local<thumbHeight()) {
                // Retain the fractional position so grabbing a rounded thumb never skips rows.
                double exactTop=top+(double)offset*(trackHeight()-thumbHeight())/maxOffset();
                grip=Math.max(0,event.y()-exactTop);
            } else {
                grip=thumbHeight()/2.0;
                dragTo(event.y());
            }
            return true;
        }
        if (super.onMouseClicked(event,twice)) return true;
        if (event.input()==1 && event.x()>=dialogLeft+5 && event.x()<trackX()-1
                && event.y()>=top && event.y()<top+count*ROW) {
            int row=offset+((int)event.y()-top)/ROW;
            if (row<rows.size()) {
                String id=rows.get(row).id;
                if (!selected.remove(id)) selected.add(id);
            }
            return true;
        }
        return false;
    }
    @Override public boolean onMouseDragged(MouseButtonEvent event,double dx,double dy) {
        if (grip<0 || event.input()!=1) return super.onMouseDragged(event,dx,dy);
        dragTo(event.y());
        return true;
    }
    @Override public boolean onMouseReleased(MouseButtonEvent event) {
        if (event.input()==1 && grip>=0) {
            grip=-1;
            return true;
        }
        return super.onMouseReleased(event);
    }
    @Override protected void drawScreenBackground(GuiContext ctx,int mx,int my) {
        var g=ctx.getGuiGraphics();
        owner.extractRenderState(g,-100,-100,0);
        g.fill(0,0,width,height,0xbb000000);
        int x=dialogLeft,y=dialogTop;
        g.fill(x,y,x+dialogWidth,y+dialogHeight,0xff17191d);
        g.outline(x,y,dialogWidth,dialogHeight,0xff999999);
    }
    @Override protected void drawTitle(GuiContext ctx,int mx,int my,float tick) {
        var g=ctx.getGuiGraphics();
        g.text(font,label(entities?"entities":"blocks"),dialogLeft+8,dialogTop+8,-1);
        String total=label("selected",selected.size());
        g.text(font,total,dialogLeft+dialogWidth-font.width(total)-9,dialogTop+8,0xff98e0ff);
    }
    // A GUI painting has no supporting blocks. World renderers may defer reading those
    // positions until after submission, even on the title screen where no level exists.
    private boolean drawPainting(GuiGraphicsExtractor g,int x,int y) {
        var atlas=minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.PAINTINGS);
        var sprite=atlas.getSprite(PaintingVariants.KEBAB.identifier());
        if (sprite==atlas.missingSprite()) return false;
        g.blitSprite(RenderPipelines.GUI_TEXTURED,sprite,x,y,20,20);
        return true;
    }
    @Override public void drawContents(GuiContext ctx,int mx,int my,float tick) {
        filter();
        var g=ctx.getGuiGraphics();
        int x=dialogLeft+6, right=trackX()-1;
        if (rows.isEmpty()) g.centeredText(font,label("empty"),width/2,top+12,0xffcccccc);
        var current=minecraft.getModelManager().getBlockModelSet();
        if (current!=iconModels) {icons.clear();iconModels=current;}
        List<Miniatures.Cell> cells=new ArrayList<>();
        for (int i=0;i<count && i+offset<rows.size();i++) {
            Row row=rows.get(offset+i);
            int y=top+i*ROW;
            boolean hover=mx>=x && mx<right && my>=y && my<y+ROW;
            g.fill(x,y,right,y+ROW-1,hover?0xff465260:(i%2==0?0xff26292e:0xff212328));
            boolean on=selected.contains(row.id);
            g.outline(x+4,y+7,12,12,on?0xff9be4ff:0xff999999);
            if (on) g.fill(x+7,y+10,x+13,y+16,0xff63cfff);
            boolean missing=false;
            if (row.entry instanceof net.minecraft.world.level.block.Block b) {
                var stack=net.minecraft.world.item.ItemStack.EMPTY;
                if (minecraft.level!=null) {
                    try { stack=icons.computeIfAbsent(b,key->b.asItem().getDefaultInstance()); }
                    catch (RuntimeException problem) { Miniatures.warn(b,problem); }
                }
                if (!stack.isEmpty()) g.item(stack,x+23,y+5);
                else {
                    try {
                        var model=Miniatures.block(b);
                        if (model!=null) cells.add(new Miniatures.Cell(12,i*ROW+13,20,model,255));
                        else missing=true;
                    } catch (RuntimeException problem) {
                        Miniatures.warn(b,problem);
                        missing=true;
                    }
                }
            } else if (row.entry==EntityTypes.PAINTING) {
                missing=!drawPainting(g,x+21,y+3);
            } else {
                Object model=switch (row.id) {
                    case "minecraft:falling_block" -> Miniatures.block(net.minecraft.world.level.block.Blocks.SAND);
                    case "minecraft:tnt" -> Miniatures.block(net.minecraft.world.level.block.Blocks.TNT);
                    default -> samples.state((net.minecraft.world.entity.EntityType<?>)row.entry);
                };
                if (model==null) missing=true;
                else cells.add(new Miniatures.Cell(12,i*ROW+13,22,model,255));
            }
            if (missing) g.centeredText(font,"–",x+31,y+9,0xff999999);
            int left=x+46;
            g.text(font,font.plainSubstrByWidth(row.text,right-left-5),left,y+3,on?-1:0xffcccccc);
            g.text(font,font.plainSubstrByWidth((missing ? label("unavailable")+" · " : "")+row.id,right-left-5),left,y+14,0xff9ca7b4);
        }
        Miniatures.show(x+19,top,24,count*ROW,cells);
        if (rows.size()>count) {
            int bar=trackX(), y=thumbY();
            boolean over=mx>=bar && mx<dialogLeft+dialogWidth && my>=y && my<y+thumbHeight();
            g.fill(bar+1,top,bar+9,top+trackHeight(),0xff0c0e11);
            g.fill(bar+2,y,bar+8,y+thumbHeight(),grip>=0?0xff63cfff:over?0xffe7f4ff:0xffbfc3ca);
        }
    }
}
