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
    private final SettingsScreen page;
    private final Samples samples=new Samples();
    private final String[] modes={"normal","blockReady","attackOnly","useOnly","both"};
    int mode;
    double fraction=.4;
    private int x,y,w,h;
    private boolean compact;
    private ButtonGeneric state;

    Preview(SettingsScreen page) { this.page=page; }
    public int getMaxSteps() {return 100;}
    public double getValueRelative() {return fraction;}
    public void setValueRelative(double t) {fraction=Math.clamp(t,0,1);}
    public String getFormattedDisplayValue() {
        return label("simulate",String.format(Locale.ROOT,"%.1f",fraction*page.distance.getIntegerValue()));
    }
    void init(int x,int y,int w,int h,boolean compact) {
        this.x=x;this.y=y;this.w=w;this.h=h;this.compact=compact;
        int width=compact?Math.min(138,w/2-12):w-12;
        int left=x+w-width-6;
        int top=y+h-47;
        page.addWidget(new WidgetSlider(left,top,width,19,this));
        state=page.addButton(new ButtonGeneric(left,top+22,width,19,label(modes[mode])),(b,key)->cycle());
    }
    void cycle() {
        mode=(mode+1)%modes.length;
        state.setDisplayString(label(modes[mode]));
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
        int view=compact?w/2:w;
        int top=y+(compact?1:21), bottom=y+h-(compact?1:53);
        int mid=(top+bottom)/2;
        var size=scale(view,bottom-top);
        g.fill(x,y,x+w,y+h,0xc412151b);
        g.outline(x,y,w,h,0xff565d69);
        if (!compact) g.centeredText(mc.font,label("preview"),x+w/2,y+8,0xffd9e9ff);
        if (p.visionDistance==0 || size.block()<10) {
            g.centeredText(mc.font,label("zero"),x+view/2,mid-4,0xffffca62);
            return;
        }
        int a=view*26/100, b=view*73/100;
        double distance=fraction*p.visionDistance;
        int alpha=Outline.textureAlpha(settings,distance,p.visionDistance);
        int mask=Math.max(0,mode-1);
        var box=Outline.style(settings,distance,p.visionDistance,mode==1?1:0);
        var mob=Outline.style(settings,distance,p.visionDistance,mask==0?0:1);
        if (mask!=0) mob=new Outline(Cue.color(p,mask),mob.width());
        for (int yy=top;yy<bottom;yy+=12) {
            int end=Math.min(bottom,yy+11);
            for (int xx=x+1-((yy-top)%24==0?0:11);xx<x+view-1;xx+=24)
                g.fill(Math.max(x+1,xx),yy,Math.min(x+view-1,xx+23),end,0xff2a303a);
        }
        if (mc.gui.screen()==page && alpha!=0) {
            var cubes=new ArrayList<Miniatures.Cell>();
            var block=Miniatures.block(Blocks.CRAFTING_TABLE);
            var player=samples.state(EntityTypes.PLAYER);
            if (block!=null) cubes.add(new Miniatures.Cell(a,mid-top,size.block(),block,alpha));
            if (player!=null) cubes.add(new Miniatures.Cell(b,mid-top,size.player(),player,alpha));
            Miniatures.show(x,top,view,bottom-top,cubes);
        }
        cage(g,x+a,mid,size.block(),box,false);
        cage(g,x+b,mid,size.player(),mob,true);
        Cue.draw(g,p,mask,x+b,compact?mid-6:Math.min(bottom-14,mid+size.player()/2+5));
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
