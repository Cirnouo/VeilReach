package dev.veilreach.mixin;

import dev.veilreach.VeilReach;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Shadow private int rightClickDelay;
    @Unique private boolean veilreach$fresh;

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void veilreach$keys(CallbackInfo ci) {
        veilreach$fresh = false;
        VeilReach.input((Minecraft)(Object)this);
    }

    // Ordinal 0 is the click queue. Ordinal 1 is vanilla's held-button repeat.
    @Inject(method = "handleKeybinds", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;startUseItem()V", ordinal = 0))
    private void veilreach$press(CallbackInfo ci) { veilreach$fresh = true; }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void veilreach$use(CallbackInfo ci) {
        boolean fresh = veilreach$fresh;
        veilreach$fresh = false;
        if (VeilReach.use((Minecraft)(Object)this, fresh)) {
            rightClickDelay = 4;
            ci.cancel();
        }
    }
}
