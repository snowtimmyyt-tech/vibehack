package dev.vibe.client.fabric.mixin;

import dev.vibe.client.fabric.HackerFx;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws VIBEHACK's rising purple code behind every menu screen that is shown outside a world. */
@Mixin(Screen.class)
public class ScreenBackgroundMixin {
    @Inject(method = "renderBackground", at = @At("TAIL"))
    private void vibehack$menuBackground(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        HackerFx.menuBackground(context, (Screen) (Object) this);
    }
}
