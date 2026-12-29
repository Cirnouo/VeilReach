package dev.veilreach;

import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.veilreach.mixin.*;
import net.minecraft.client.renderer.feature.*;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/** Convert copies of submissions from the isolated overlay. Never modify world materials. */
final class Fade {
    private Fade() {}
    static int color(int argb, int alpha) {
        return (argb & 0x00ffffff) | ((((argb >>> 24) * alpha + 127) / 255) << 24);
    }

    static RenderType translucent(RenderType original) {
        var setup = ((RenderTypeAccessor)original).veilreach$state();
        Object binding = ((RenderSetupAccessor)(Object)setup).veilreach$textures().get("Sampler0");
        if (!(binding instanceof TextureBindingAccessor b)) return original;
        Identifier texture = b.veilreach$location();
        if (texture == null) return original;
        return RenderTypes.entityTranslucentCull(texture);
    }

    private static <S> SubmitNode model(ModelFeatureRenderer.Submit<S> s, int a) {
        return new ModelFeatureRenderer.Submit<>(translucent(s.renderType()), s.pose(), s.model(),
            s.state(), s.lightCoords(), s.overlayCoords(), color(s.tintedColor(), a), s.uvMapping(), s.sheetedDecalPose());
    }

    static void submit(SimpleFeatureRenderPhase layer, SubmitNode node, int a) {
        if (a == 255) { layer.submit(node); return; }
        if (node instanceof BlockModelFeatureRenderer.Submit b) {
            layer.submit(new BlockModelFeatureRenderer.Submit(b.pose(), translucent(b.renderType()), b.modelParts(),
                b.tintLayers(), b.lightCoords(), b.overlayCoords(), color(b.tintColor(), a), b.sheetedDecalPose()));
        } else if (node instanceof ModelFeatureRenderer.Submit<?> m) {
            layer.submit(model(m, a));
        } else if (node instanceof TextFeatureRenderer.Submit t && t.content() instanceof TextFeatureRenderer.Content.Text c) {
            layer.submit(new TextFeatureRenderer.Submit(t.pose(), t.displayMode(), t.lightCoords(),
                new TextFeatureRenderer.Content.Text(c.x(), c.y(), c.string(), c.dropShadow(),
                    color(c.color(),a), color(c.backgroundColor(),a), color(c.outlineColor(),a))));
        } else if (node instanceof ItemFeatureRenderer.Submit i) {
            // Items may draw from multiple atlases. Keep the tint per quad and skip the second foil pass.
            for (var q : i.quads()) {
                var mat = q.materialInfo();
                int index = mat.tintIndex();
                int tint = index >= 0 && index < i.tintLayers().length ? i.tintLayers()[index] : -1;
                layer.submit(new CustomFeatureRenderer.Submit(i.pose(), translucent(mat.itemRenderType()), (pose, out) -> {
                    QuadInstance quad = new QuadInstance();
                    quad.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
                    quad.setOverlayCoords(i.overlayCoords());
                    quad.setColor(color(tint, a));
                    out.putBakedQuad(pose, q, quad);
                }));
            }
        } else if (node instanceof CustomFeatureRenderer.Submit s) {
            RenderType type = translucent(s.renderType());
            if (!type.format().equals(s.renderType().format()) || type.primitiveTopology() != s.renderType().primitiveTopology())
                type = s.renderType();
            layer.submit(new CustomFeatureRenderer.Submit(s.pose(), type,
                (pose,out) -> s.customGeometryRenderer().render(pose, new FadedVertices(out, a))));
        } else if (!(node instanceof ShadowFeatureRenderer.Submit || node instanceof LeashFeatureRenderer.Submit
                  || node instanceof FlameFeatureRenderer.Submit)) {
            layer.submit(node);
        }
    }

    private record FadedVertices(VertexConsumer out, int alpha) implements VertexConsumer {
        public VertexConsumer addVertex(float x,float y,float z) { out.addVertex(x,y,z); return this; }
        public VertexConsumer setColor(int r,int g,int b,int a) { out.setColor(r,g,b,(a*alpha+127)/255); return this; }
        public VertexConsumer setColor(int c) { out.setColor(color(c, alpha)); return this; }
        public VertexConsumer setUv(float u,float v) { out.setUv(u,v); return this; }
        public VertexConsumer setUv1(int u,int v) { out.setUv1(u,v); return this; }
        public VertexConsumer setUv2(int u,int v) { out.setUv2(u,v); return this; }
        public VertexConsumer setUv3(float u,float v) { out.setUv3(u,v); return this; }
        public VertexConsumer setNormal(float x,float y,float z) { out.setNormal(x,y,z); return this; }
        public VertexConsumer setLineWidth(float width) { out.setLineWidth(width); return this; }
    }
}
