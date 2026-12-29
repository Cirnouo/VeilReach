package check.mix;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(Minecraft.class)
abstract class Game {
    @Inject(method="isWindowActive",at=@At("HEAD"),cancellable=true)
    private void testActive(CallbackInfoReturnable<Boolean> c){c.setReturnValue(true);}
    @Inject(method="runTick",at=@At("RETURN"))
    private void tickCheck(boolean advance,CallbackInfo ci){check.Scene.step((Minecraft)(Object)this);}
}
