package check.mix;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MouseHandler.class)
abstract class Mouse {
    @Inject(method="grabMouse",at=@At("HEAD"),cancellable=true)
    private void keepMouseFree(CallbackInfo ci){ci.cancel();}
}
