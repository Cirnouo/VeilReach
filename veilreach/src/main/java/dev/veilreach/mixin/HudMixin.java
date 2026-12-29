package dev.veilreach.mixin;

import dev.veilreach.VeilReach;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HudMixin {
    @Inject(method="extractCrosshair", at=@At("TAIL"))
    private void veilreach$cue(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        VeilReach.drawCue(g);
    }
}
