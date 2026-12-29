package dev.veilreach.mixin;

import dev.veilreach.SettingsScreen;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ControlsScreen.class)
abstract class ControlsMixin extends OptionsSubScreen {
    private ControlsMixin(Screen parent, Options options, Component title) { super(parent,options,title); }
    @Inject(method="addOptions",at=@At("TAIL"))
    private void veilreach$settings(CallbackInfo ci) {
        list.addBig(Button.builder(Component.translatable("veilreach.name.title"),
            b -> minecraft.gui.setScreen(new SettingsScreen(this))).width(310).build());
    }
}
