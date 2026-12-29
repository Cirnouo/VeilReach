package check.mix;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MouseHandler.class)
abstract class Mouse {
    // The hidden test window never captures the desktop pointer.
    @Inject(method="isMouseGrabbed",at=@At("HEAD"),cancellable=true)
    private void heldInWorld(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> result){
        if(check.Scene.testingMining) result.setReturnValue(true);
    }
    @Inject(method="grabMouse",at=@At("HEAD"),cancellable=true)
    private void keepMouseFree(CallbackInfo ci){ci.cancel();}
}
