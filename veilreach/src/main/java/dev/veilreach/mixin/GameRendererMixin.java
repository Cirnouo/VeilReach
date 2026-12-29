package dev.veilreach.mixin;

import dev.veilreach.Miniatures;
import java.util.*;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @ModifyArg(method="<init>", index=2, at=@At(value="INVOKE",target=
        "Lnet/minecraft/client/gui/render/GuiRenderer;<init>(Lnet/minecraft/client/renderer/state/gui/GuiRenderState;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;Ljava/util/List;)V"))
    private List<PictureInPictureRenderer<?>> veilreach$miniatures(List<PictureInPictureRenderer<?>> original) {
        var list=new ArrayList<>(original);
        list.add(new Miniatures());
        return list;
    }
}
