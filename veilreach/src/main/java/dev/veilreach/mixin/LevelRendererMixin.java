package dev.veilreach.mixin;

import dev.veilreach.ModelLayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow @Final private SubmitNodeStorage submitNodeStorage;

    @Shadow @Final private LevelRenderState levelRenderState;

    // Vanilla only schedules the top layer for gizmos. Model-only settings have none.
    @Inject(method = "frameHasAlwaysOnTopGizmos", at = @At("HEAD"), cancellable = true)
    private void veilreach$includeModels(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (ModelLayer.of(levelRenderState).hasModels()) cir.setReturnValue(true);
    }

    @Inject(method = "submitFeatures", at = @At("TAIL"))
    private void veilreach$submitModels(LevelRenderState frame, SubmitNodeCollector collector,
                                       boolean renderOutline, CallbackInfo ci) {
        LevelRenderer renderer = (LevelRenderer)(Object)this;
        ModelLayer.of(frame).submit(submitNodeStorage, frame.cameraRenderState,
                renderer.blockEntityRenderDispatcher(), renderer.entityRenderDispatcher());
    }
}
