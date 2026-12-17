package dev.vibe.client.fabric;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Particle tables and shapes shared by kill effects, cosmetics and auras. All client-side. */
final class Fx {
    static final List<String> KILLS = List.of("Inferno", "Love", "Totem", "Soul Fire", "Starfall",
            "Ember Ring", "Heartbreak", "Ascension", "Blue Halo", "Crystal Ring",
            "Fire Fountain", "Melody", "Victory", "Spirit Rise", "Spark Fountain",
            "Fire Helix", "Arcane Helix", "Lucky Helix", "Void Helix", "Lightning");
    static final String[] SHAPES = {"Halo", "Wings", "Crown", "Orbit", "Trail", "Helix", "Ground Ring", "Antennae"};
    static final String[] MATERIALS = {"Flame", "Soul", "Star", "Spark", "Magic"};
    static final List<String> AURAS = List.of("Flame", "Soul", "Star", "Spark", "Magic", "Hearts", "Notes", "Luck", "Snow", "Portal");

    static List<String> cosmetics() {
        List<String> out = new ArrayList<>();
        for (String s : SHAPES) for (String m : MATERIALS) out.add(m + " " + s);
        return out;
    }

    static ParticleEffect material(int i) {
        return switch (i) {
            case 0 -> ParticleTypes.FLAME;
            case 1 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 2 -> ParticleTypes.END_ROD;
            case 3 -> ParticleTypes.ELECTRIC_SPARK;
            case 4 -> ParticleTypes.WITCH;
            case 5 -> ParticleTypes.HEART;
            case 6 -> ParticleTypes.NOTE;
            case 7 -> ParticleTypes.HAPPY_VILLAGER;
            case 8 -> ParticleTypes.SNOWFLAKE;
            default -> ParticleTypes.PORTAL;
        };
    }

    private static final Random R = new Random();

    private static void p(MinecraftClient mc, ParticleEffect t, double x, double y, double z, double vx, double vy, double vz) {
        mc.particleManager.addParticle(t, x, y, z, vx, vy, vz);
    }

    /** Spawns kill effect number style at the entity and returns how many particles it asked for. */
    static int kill(MinecraftClient mc, Entity e, int style) {
        int[][] mats = {{0,5,7,1,2}, {0,5,2,1,3}, {0,6,7,1,3}, {0,4,7,9,3}};
        int pattern = style / 5, m = mats[pattern][style % 5];
        ParticleEffect t = style == 2 ? ParticleTypes.TOTEM_OF_UNDYING : material(m);
        int n = 72;
        for (int i = 0; i < n; i++) {
            double f = i / (double) n, a = f * Math.PI * 2, x = e.getX(), y = e.getY(), z = e.getZ();
            switch (pattern) {
                case 0 -> p(mc, t, x, y + 0.6, z, R.nextGaussian() * 0.25, R.nextDouble() * 0.3, R.nextGaussian() * 0.25);
                case 1 -> p(mc, t, x + Math.cos(a) * 0.5, y + 0.3 + (i % 3) * 0.35, z + Math.sin(a) * 0.5, Math.cos(a) * 0.18, 0.02, Math.sin(a) * 0.18);
                case 2 -> p(mc, t, x + R.nextGaussian() * 0.15, y + f * 2.5, z + R.nextGaussian() * 0.15, Math.cos(a) * 0.06, 0.25, Math.sin(a) * 0.06);
                default -> p(mc, t, x + Math.cos(a * 3) * 0.9, y + f * 3, z + Math.sin(a * 3) * 0.9, 0, 0.04, 0);
            }
        }
        return n;
    }

    /** Draws one frame of cosmetic number id (shape * 5 + material) around the entity. */
    static int cosmetic(MinecraftClient mc, Entity e, int id, long tick) {
        ParticleEffect t = material(id % 5);
        double x = e.getX(), y = e.getY(), z = e.getZ(), h = e.getHeight(), spin = tick * 0.15;
        double yaw = Math.toRadians(e.getYaw()), bx = Math.sin(yaw), bz = -Math.cos(yaw), rx = -bz, rz = bx;
        int n = 0;
        switch (id / 5) {
            case 0 -> { for (int i = 0; i < 6; i++, n++) { double a = spin + i * Math.PI / 3; p(mc, t, x + Math.cos(a) * 0.38, y + h + 0.35, z + Math.sin(a) * 0.38, 0, 0, 0); } }
            case 1 -> { for (int i = 1; i <= 5; i++) for (int s = -1; s <= 1; s += 2, n++) { double d = i * 0.22, up = 1.2 + Math.sin(i * 0.7) * 0.45 + Math.sin(spin) * 0.08 * i; p(mc, t, x + bx * 0.35 + rx * d * s, y + up, z + bz * 0.35 + rz * d * s, 0, 0, 0); } }
            case 2 -> { for (int i = 0; i < 5; i++, n++) { double a = i * Math.PI * 0.4; p(mc, t, x + Math.cos(a) * 0.3, y + h + 0.15 + (i % 2) * 0.15, z + Math.sin(a) * 0.3, 0, 0, 0); } }
            case 3 -> { for (int i = 0; i < 3; i++, n++) { double a = spin + i * Math.PI * 2 / 3; p(mc, t, x + Math.cos(a) * 0.9, y + 1 + Math.sin(a * 2) * 0.35, z + Math.sin(a) * 0.9, 0, 0, 0); } }
            case 4 -> { for (int i = 0; i < 4; i++, n++) p(mc, t, x + bx * 0.3 + R.nextGaussian() * 0.12, y + 0.15 + R.nextDouble() * 0.6, z + bz * 0.3 + R.nextGaussian() * 0.12, 0, 0.01, 0); }
            case 5 -> { for (int i = 0; i < 2; i++, n++) { double a = spin + i * Math.PI, u = (tick % 40) / 40.0; p(mc, t, x + Math.cos(a) * 0.65, y + u * h, z + Math.sin(a) * 0.65, 0, 0, 0); } }
            case 6 -> { for (int i = 0; i < 8; i++, n++) { double a = -spin + i * Math.PI / 4; p(mc, t, x + Math.cos(a) * 1.1, y + 0.08, z + Math.sin(a) * 1.1, 0, 0, 0); } }
            default -> { for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++, n++) p(mc, t, x + rx * 0.2 * s * (1 + i * 0.3), y + h + 0.1 + i * 0.18, z + rz * 0.2 * s * (1 + i * 0.3), 0, 0, 0); }
        }
        return n;
    }

    static int aura(MinecraftClient mc, Entity e, int material, int density, double radius) {
        for (int i = 0; i < density; i++) {
            double a = R.nextDouble() * Math.PI * 2, r = radius * (0.7 + R.nextDouble() * 0.3);
            p(mc, material(material), e.getX() + Math.cos(a) * r, e.getY() + R.nextDouble() * e.getHeight(), e.getZ() + Math.sin(a) * r, 0, 0.03, 0);
        }
        return density;
    }
}
