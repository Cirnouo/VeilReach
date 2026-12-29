package dev.veilreach;

import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;

/** Test-only contact sheet. All twelve examples use the shipped model and cue drawing paths. */
public final class IndicatorGallery extends Screen {
    private final Samples samples=new Samples();
    private static final String[] NOTES={"红色攻击，绿色交互","左半亮为攻击，右半亮为交互","单键就绪时显示文字","就绪时统一显示锁定色"};
    public IndicatorGallery() { super(Component.literal("实体就绪提示")); }

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial) {
        g.fill(0,0,width,height,0xff101419);
        int left=154, col=(width-left-10)/3, top=47, row=(height-top-7)/4;
        g.text(font,title,14,10,0xffe4eff9);
        String subtitle="VeilReach   /   默认配色   /   模拟距离 1.0 格";
        g.text(font,subtitle,width-14-font.width(subtitle),10,0xffa3b8c9);
        g.fill(12,26,width-12,27,0xff485668);
        g.text(font,"提示方式",14,33,0xff9fb9cc);
        String[] labels={"仅攻击","仅交互","双键就绪"};
        for (int i=0;i<3;i++) g.centeredText(font,labels[i],left+i*col+col/2,33,0xffdfebf8);
        var cells=new ArrayList<Miniatures.Cell>();
        int size=Math.min(58,row-19);
        int index=0;
        for (var mode:SettingsScreen.Indicator.values()) {
            int y=top+index*row;
            int bg=(index&1)==0?0xff242e39:0xff1e2630;
            g.fill(10,y,width-10,y+row-2,bg);
            g.text(font,mode.getDisplayName(),17,y+row/2-12,0xfff2f6fc);
            g.text(font,NOTES[index],17,y+row/2+4,0xffaec1d2);
            var p=new Preferences();
            p.indicatorMode=mode.name();
            var settings=new Settings(p);
            int alpha=Outline.textureAlpha(settings,1,p.visionDistance);
            for (int mask=1;mask<=3;mask++) {
                int x=left+(mask-1)*col, cx=x+col/2, cy=y+(row-14)/2;
                g.fill(x,y+5,x+1,y+row-7,0xff3d4a58);
                var avatar=samples.state(EntityTypes.PLAYER);
                if (avatar==null) throw new AssertionError("gallery player");
                cells.add(new Miniatures.Cell(cx,cy,size,avatar,alpha));
                Preview.drawEntity(g,settings,1,mask,cx,cy,size,y+row-15);
            }
            index++;
        }
        Miniatures.show(0,0,width,height,cells);
    }
}
