package dev.veilreach.mixin;

import dev.veilreach.VeilReach;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;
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
    @Inject(method="tick", at=@At("HEAD"))
    private void veilreach$checkMining(CallbackInfo ci) {
        VeilReach.checkMining((Minecraft)(Object)this);
    }

    @Shadow private void continueAttack(boolean down) { throw new AssertionError(); }
    @Shadow private boolean startAttack() { throw new AssertionError(); }

    // Keep the vanilla weapon, cooldown, swing, feature and spectator checks intact.
    @org.spongepowered.asm.mixin.injection.Redirect(method="handleKeybinds", at=@At(value="INVOKE",
        target="Lnet/minecraft/client/Minecraft;startAttack()Z"))
    private boolean veilreach$attack(Minecraft mc) {
        if (VeilReach.holdingAttack()) return !VeilReach.mining(mc);
        var selected = VeilReach.attack(mc);
        if (selected == null) return startAttack();
        var original = mc.hitResult;
        var entity = mc.crosshairPickEntity;
        try {
            mc.hitResult = selected;
            mc.crosshairPickEntity = selected instanceof EntityHitResult hit ? hit.getEntity() : null;
            startAttack();
            // Only a real, ongoing break needs vanilla's held-button path this tick.
            return !VeilReach.mining(mc);
        } finally {
            mc.hitResult = original;
            mc.crosshairPickEntity = entity;
        }
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method="handleKeybinds", at=@At(value="INVOKE",
        target="Lnet/minecraft/client/Minecraft;continueAttack(Z)V"))
    private void veilreach$continue(Minecraft mc, boolean down) {
        if (!VeilReach.holdingAttack()) {
            continueAttack(down);
            return;
        }
        if (!down) {
            VeilReach.stopMining(mc);
            continueAttack(false);
            return;
        }
        var block = VeilReach.continueMining(mc);
        if (block == null) return;
        var original = mc.hitResult;
        var entity = mc.crosshairPickEntity;
        try {
            mc.hitResult = block;
            mc.crosshairPickEntity = null;
            continueAttack(true);
        } finally {
            mc.hitResult = original;
            mc.crosshairPickEntity = entity;
            VeilReach.checkMining(mc);
        }
    }
}
