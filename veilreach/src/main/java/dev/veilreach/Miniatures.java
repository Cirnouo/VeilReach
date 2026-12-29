package dev.veilreach;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.Block;

/** One picture per visible group, one model per cell. No per-row render target aliasing. */
public final class Miniatures extends PictureInPictureRenderer<Miniatures.Group> {
    record Cell(float x,float y,float size, Object model,int alpha) {}
    public record Group(int x0,int y0,int x1,int y1,List<Cell> cells) implements PictureInPictureRenderState {
        public float scale() { return 1; }
        public ScreenRectangle scissorArea() { return bounds(); }
        public ScreenRectangle bounds() { return new ScreenRectangle(x0,y0,x1-x0,y1-y0); }
    }
    static void show(int x,int y,int width,int height,List<Cell> cells) {
        if (cells.isEmpty() || width<=0 || height<=0) return;
        Minecraft.getInstance().gameRenderer.gameRenderState().guiRenderState.addPicturesInPictureState(
            new Group(x,y,x+width,y+height,List.copyOf(cells)));
    }
    static BlockModelRenderState block(Block b) {
        var state=b.defaultBlockState();
        var terrain=new BlockModelRenderState();
        Minecraft.getInstance().getModelManager().getBlockModelSet().get(state)
            .update(terrain,state,BlockDisplayContext.create(),42L);
        return terrain.isEmpty()?null:terrain;
    }
    public Class<Group> getRenderStateClass() {return Group.class;}
    protected String getTextureLabel() {return "VeilReach models";}
    protected float getTranslateY(int height,int scale) { return 0; }
    private static final Set<Object> warned=java.util.concurrent.ConcurrentHashMap.newKeySet();
    static void warn(Object id,Throwable problem) {
        if (warned.add(id)) org.slf4j.LoggerFactory.getLogger("VeilReach").warn("Cannot preview {}",id,problem);
    }
    @Override protected void renderToTexture(Group group,PoseStack poses,SubmitNodeCollector out) {
        var camera=new CameraRenderState();
        for (var cell:group.cells) {
            if (cell.alpha==0) continue;
            try {
                var stack=new PoseStack();
                stack.last().set(poses.last());
                stack.translate(cell.x-(group.x1-group.x0)/2f,cell.y,0);
                var isolated=new SubmitNodeStorage();
                if (cell.model instanceof BlockModelRenderState b) {
                    float scale=cell.size*.65f;
                    stack.scale(scale,scale,scale);
                    stack.rotateDegrees(Axis.ZP,180);
                    stack.rotateDegrees(Axis.XP,-28);
                    stack.rotateDegrees(Axis.YP,35);
                    stack.translate(-.5,-.5,-.5);
                    b.submit(stack,isolated,LightCoordsUtil.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);
                } else if (cell.model instanceof EntityRenderState entity) {
                    float h=Math.max(.25f,entity.boundingBoxHeight);
                    float w=Math.max(.35f,entity.boundingBoxWidth);
                    float s=cell.size/Math.max(h*1.17f,w*1.55f);
                    if (!(entity instanceof PaintingRenderState)) stack.translate(0,h*s*.5f,0);
                    stack.scale(s,s,s);
                    stack.rotateDegrees(Axis.ZP,180);
                    stack.rotateDegrees(Axis.YP,20);
                    Minecraft.getInstance().getEntityRenderDispatcher().submit(entity,camera,0,0,0,stack,isolated);
                }
                ModelLayer.route(isolated,(SubmitNodeStorage)out,cell.alpha);
            } catch (RuntimeException problem) { warn(cell.model.getClass(),problem); }
        }
    }
}
