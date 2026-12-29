package dev.veilreach.mixin;

import dev.veilreach.VeilReach;
import dev.veilreach.ModelLayer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
    @Shadow @Final private LevelRenderState levelRenderState;

    @Inject(method = "extractGizmos", at = @At("HEAD"))
    private void veilreach$outlines(CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        ModelLayer layer = ModelLayer.of(levelRenderState);
        layer.clear();
        VeilReach.render(client, layer);
    }
}
