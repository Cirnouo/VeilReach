package dev.veilreach.mixin;

import dev.veilreach.VeilReach;
import java.util.Arrays;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Options.class, priority = 900)
abstract class OptionsMixin {
    @Shadow @Final @Mutable public KeyMapping[] keyMappings;

    @Inject(method = "load", at = @At("HEAD"))
    private void veilreach$register(CallbackInfo ci) {
        KeyMapping key = VeilReach.TOGGLE;
        for (KeyMapping existing : keyMappings) if (existing == key) return;
        keyMappings = Arrays.copyOf(keyMappings, keyMappings.length + 2);
        keyMappings[keyMappings.length - 2] = key;
        keyMappings[keyMappings.length - 1] = VeilReach.CONFIGURE;
    }
}
