package dev.veilreach.mixin;

import dev.veilreach.ModelLayer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderState.class)
abstract class FrameMixin implements ModelLayer.Carrier {
    @Unique private final ModelLayer veilreach$layer = new ModelLayer();

    @Override public ModelLayer veilreach$models() { return veilreach$layer; }

    @Inject(method = "reset", at = @At("HEAD"))
    private void veilreach$clear(CallbackInfo ci) { veilreach$layer.clear(); }
}
