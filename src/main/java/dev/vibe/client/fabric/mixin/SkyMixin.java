package dev.vibe.client.fabric.mixin;

import dev.vibe.client.fabric.Sky;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
public class SkyMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void vibeclient$sky(Vec3d pos, float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        int c = Sky.current();
        if (c >= 0) cir.setReturnValue(new Vec3d((c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0));
    }
}
