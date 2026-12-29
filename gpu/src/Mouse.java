package check.mix;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MouseHandler.class)
abstract class Mouse {
    @Inject(method="getScaledXPos(Lcom/mojang/blaze3d/platform/Window;)D",at=@At("HEAD"),cancellable=true)
    private void previewX(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Double> result){
        if (check.Scene.cursorX>=0) result.setReturnValue((double)check.Scene.cursorX);
    }
    @Inject(method="getScaledYPos(Lcom/mojang/blaze3d/platform/Window;)D",at=@At("HEAD"),cancellable=true)
    private void previewY(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Double> result){
        if (check.Scene.cursorX>=0) result.setReturnValue((double)check.Scene.cursorY);
    }
    // The hidden test window never captures the desktop pointer.
    @Inject(method="isMouseGrabbed",at=@At("HEAD"),cancellable=true)
    private void heldInWorld(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> result){
        if(check.Scene.testingMining) result.setReturnValue(true);
    }
    @Inject(method="grabMouse",at=@At("HEAD"),cancellable=true)
    private void keepMouseFree(CallbackInfo ci){ci.cancel();}
}
