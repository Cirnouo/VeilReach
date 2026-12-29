package dev.veilreach.testhook;

import dev.veilreach.Checks;
import net.minecraft.client.main.Main;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Test JAR only. Stop before starting a window or making a network connection.
@Mixin(Main.class)
abstract class Headless {
    @Inject(method = "main", at = @At("HEAD"), cancellable = true)
    private static void checks$main(String[] args, CallbackInfo ci) throws Exception {
        ci.cancel();
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        Checks.run();
    }
}

