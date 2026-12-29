package dev.veilreach;

import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.gui.interfaces.ISliderCallback;
import fi.dy.masa.malilib.gui.widgets.WidgetSlider;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import static dev.veilreach.SettingsScreen.label;

/** Local illustration only. Does not alter either focus timer or the world. */
final class Preview implements ISliderCallback {
    private static final String[] MODES={"normal","attackOnly","useOnly","both"};
    private final SettingsScreen page;
    private final Samples samples=new Samples();
    private int x,y,w,h;
    private boolean compact;
    private double fraction=.4;
    int mask;
    WidgetSlider slider;
    ButtonGeneric state;

    Preview(SettingsScreen page) { this.page=page; }
    public int getMaxSteps() {return 100;}
    public double getValueRelative() {return fraction;}
    public void setValueRelative(double t) {fraction=Math.clamp(t,0,1);}
    double distance() {return fraction*page.distance.getIntegerValue();}
    public String getFormattedDisplayValue() {
        return label("simulate",String.format(Locale.ROOT,"%.1f",distance()));
    }
    void init(int x,int y,int w,int h,boolean compact) {
        this.x=x;this.y=y;this.w=w;this.h=h;this.compact=compact;
        int width=compact?w/2-12:w-12;
        int left=x+w-width-6, top=compact?y+(h-42)/2:y+h-47;
        slider=new WidgetSlider(left,top,width,20,this);
        page.addWidget(slider);
        state=page.addButton(new ButtonGeneric(left,top+22,width,19,label(MODES[mask])),(b,key)->{
            mask=Math.floorMod(mask+(key==3?-1:1),MODES.length);
            b.setDisplayString(label(MODES[mask]));
        });
    }
    // A projected cube fills its cell vertically. The player fills about 86% of it.
    record Scale(int block,int player) {}
    static Scale scale(int width,int height) {
        int player=Math.min(Math.round(width*.69f),height-6);
        return new Scale(Math.min(Math.round(width*.34f),player/2),player);
    }
    void paint(GuiGraphicsExtractor g) {
        var mc=Minecraft.getInstance();
        var p=page.readDraft();
        var settings=new Settings(p);
        int top=y+(compact?1:21),bottom=y+h-(compact?1:53);
        int available=bottom-top;
        int mid=top+available/2;
        var size=scale(compact?w/2:w,available);
        // Make room only on the entity side, and only if the hint would clip.
        int hintSpace=Math.clamp(30-(available-size.player()),0,14);
        int entityY=mid-hintSpace/2;
        int playerSize=Math.min(size.player(),available-hintSpace-6);
        g.fill(x,y,x+w,y+h,0xc412151b);
        g.outline(x,y,w,h,0xff565d69);
        if (!compact) g.centeredText(mc.font,label("preview"),x+w/2,y+8,0xffd9e9ff);
        int view=compact?w/2:w;
        int a=view*26/100,b=view*73/100;
        if (p.visionDistance==0 || size.block()<10) {
            g.centeredText(mc.font,label("zero"),x+view/2,mid-4,0xffffca62);
            return;
        }
        wall(g,x+1,x+view-1,top,bottom);
        double distance=distance();
        int alpha=Outline.textureAlpha(settings,distance,p.visionDistance);
        if (mc.gui.screen()==page && alpha!=0) {
            var cells=new ArrayList<Miniatures.Cell>(2);
            var table=Miniatures.block(Blocks.CRAFTING_TABLE);
            var player=samples.state(EntityTypes.PLAYER);
            if (table!=null) cells.add(new Miniatures.Cell(a,mid-top,size.block(),table,alpha));
            if (player!=null) cells.add(new Miniatures.Cell(b,entityY-top,playerSize,player,alpha));
            Miniatures.show(x,top,view,bottom-top,cells);
        }
        // A block accepts use only. An entity can be ready for either button.
        var box=Outline.style(settings,distance,p.visionDistance,(mask&Cue.USE)!=0?1:0);
        var mob=Outline.style(settings,distance,p.visionDistance,mask!=0?1:0);
        cage(g,x+a,mid,size.block(),box,false);
        cage(g,x+b,entityY,playerSize,mob,true);
        Cue.draw(g,settings,mask,x+b,Math.min(bottom-13,entityY+playerSize/2+3));
    }

    private static void wall(GuiGraphicsExtractor g,int left,int right,int top,int bottom) {
        for (int yy=top;yy<bottom;yy+=12) {
            int end=Math.min(bottom,yy+11);
            for (int xx=left-((yy-top)%24==0?0:11);xx<right;xx+=24)
                g.fill(Math.max(left,xx),yy,Math.min(right,xx+23),end,0xff2a303a);
        }
    }
    private static void cage(GuiGraphicsExtractor g,int x,int y,int size,Outline line,boolean avatar) {
        if ((line.color()>>>24)==0) return;
        if (avatar) {
            int halfWidth=Math.round(size*.24f);
            int halfHeight=Math.round(size*.44f);
            int thickness=Math.max(1,Math.round(line.width()*.5f));
            for (int n=0;n<thickness;n++)
                g.outline(x-halfWidth-n,y-halfHeight-n,2*(halfWidth+n),2*(halfHeight+n),line.color());
            return;
        }
        double pitch=Math.toRadians(-28), yaw=Math.toRadians(35);
        float radius=size*.325f, halfHeight=radius;
        float[] px=new float[8],py=new float[8];
        for(int i=0;i<8;i++) {
            float dx=(i&1)==0?-radius:radius, dy=(i&2)==0?-halfHeight:halfHeight, dz=(i&4)==0?-radius:radius;
            px[i]=(float)(x-dx*Math.cos(yaw)-dz*Math.sin(yaw));
            py[i]=(float)(y-dy*Math.cos(pitch)+(dz*Math.cos(yaw)-dx*Math.sin(yaw))*Math.sin(pitch));
        }
        float thickness=Math.max(.65f,line.width()*.52f);
        for (int i=0;i<8;i++) for (int bit=1;bit<=4;bit*=2) {
            if ((i&bit)!=0) continue;
            float dx=px[i+bit]-px[i],dy=py[i+bit]-py[i];
            var pose=g.pose();
            pose.pushMatrix();
            pose.translate(px[i],py[i]).rotate((float)Math.atan2(dy,dx)).scale((float)Math.hypot(dx,dy),thickness);
            g.fill(0,-1,1,0,line.color());
            pose.popMatrix();
        }
    }
}
