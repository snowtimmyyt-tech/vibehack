package dev.vibe.client.fabric;

import dev.vibe.client.core.FeatureConfig;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Client-side cosmetics for entities you hit: blood on damage, a particle burst on a kill. */
final class Effects {
    private static final long TRACK_MS = 10_000;
    private final VibeClient vc;
    private final Map<LivingEntity, Target> targets = new HashMap<>();
    private final Random random = new Random();
    int bloodBursts, killBursts;

    private static final class Target {
        long at;
        int hurtTime;
    }

    Effects(VibeClient vc) {
        this.vc = vc;
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && entity instanceof LivingEntity living && living.isAlive())
                targets.computeIfAbsent(living, e -> new Target()).at = System.currentTimeMillis();
            return ActionResult.PASS;
        });
    }

    void tick(MinecraftClient mc) {
        if (mc.world == null) { targets.clear(); return; }
        Module blood = vc.find("visual.blood"), kill = vc.find("visual.killfx");
        FeatureConfig b = vc.config.get(blood), k = vc.config.get(kill);
        long now = System.currentTimeMillis();
        var it = targets.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            LivingEntity e = entry.getKey();
            Target t = entry.getValue();
            if (e.getWorld() != mc.world || now - t.at > TRACK_MS) { it.remove(); continue; }
            boolean dead = e.getHealth() <= 0;
            if (b.enabled && (e.hurtTime > t.hurtTime || dead)) {
                burst(mc, e, new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState()),
                        (int) blood.option(b, "amount") * (dead ? 3 : 1), 0.15);
                bloodBursts++;
            }
            t.hurtTime = e.hurtTime;
            if (dead) {
                if (k.enabled) {
                    Fx.kill(mc, e, (int) kill.option(k, "style"));
                    mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.4f));
                    killBursts++;
                }
                it.remove();
            } else if (e.isRemoved()) it.remove();
        }
    }

    private void burst(MinecraftClient mc, LivingEntity e, ParticleEffect p, int count, double speed) {
        for (int i = 0; i < count; i++)
            mc.particleManager.addParticle(p,
                    e.getX() + (random.nextDouble() - 0.5) * e.getWidth(),
                    e.getY() + random.nextDouble() * e.getHeight(),
                    e.getZ() + (random.nextDouble() - 0.5) * e.getWidth(),
                    random.nextGaussian() * speed, random.nextDouble() * speed, random.nextGaussian() * speed);
    }
}
