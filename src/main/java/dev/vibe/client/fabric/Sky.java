package dev.vibe.client.fabric;

import net.minecraft.client.MinecraftClient;

import java.util.List;
import java.util.Random;

/** 20 animated skies: a color animation plus drifting ambient particles. */
public final class Sky {
    static final List<String> NAMES = List.of("Aurora", "Synthwave", "Galaxy", "Blood Moon", "Toxic",
            "Cotton Candy", "Deep Ocean", "Golden Hour", "Frozen", "Inferno",
            "Vaporwave", "Emerald Dream", "Void", "Sakura", "Thunder",
            "Lava Lamp", "Matrix", "Sunrise", "Amethyst", "Rainbow");
    private static final int[][] COLORS = {
            {0x0B3D2E, 0x34D399}, {0x2E1065, 0xF472B6}, {0x020617, 0x6366F1}, {0x1C0303, 0xDC2626}, {0x1A2E05, 0xA3E635},
            {0xF9A8D4, 0x93C5FD}, {0x031B34, 0x0EA5E9}, {0xF59E0B, 0xFB7185}, {0xBAE6FD, 0xE0F2FE}, {0x450A0A, 0xF97316},
            {0x22D3EE, 0xE879F9}, {0x022C22, 0x10B981}, {0x000000, 0x3B0764}, {0xFBCFE8, 0xF472B6}, {0x1E293B, 0x94A3B8},
            {0x7C2D12, 0xC026D3}, {0x001A00, 0x16A34A}, {0xFDBA74, 0x7DD3FC}, {0x3B0764, 0xC084FC}, {0, 0}};
    private static final int[] PARTICLES = {7, 4, 2, 0, 7, 5, 1, 2, 8, 0, 6, 7, 9, 5, 3, 0, 7, 2, 4, 6};

    static int active = -1;
    static double speed = 1;
    public static int hookCalls = 0;
    private static final Random R = new Random();

    static int color(int id, long millis) {
        if (id == 19) return java.awt.Color.HSBtoRGB((float) ((millis * speed % 12000) / 12000.0), 0.65f, 0.95f) & 0xFFFFFF;
        double t = 0.5 + 0.5 * Math.sin(millis * speed / (1800.0 + id * 90));
        int out = 0;
        for (int s = 0; s < 24; s += 8) {
            int a = COLORS[id][0] >> s & 0xFF, b = COLORS[id][1] >> s & 0xFF;
            out |= (int) (a + (b - a) * t) << s;
        }
        return out;
    }

    /** RGB to use for the sky right now, or -1 to leave vanilla alone. Called from the mixin. */
    public static int current() {
        hookCalls++;
        return active < 0 ? -1 : color(active, System.currentTimeMillis());
    }

    static int particles(MinecraftClient mc, int id) {
        for (int i = 0; i < 3; i++)
            mc.particleManager.addParticle(Fx.material(PARTICLES[id]),
                    mc.player.getX() + R.nextGaussian() * 12, mc.player.getY() + 5 + R.nextDouble() * 10, mc.player.getZ() + R.nextGaussian() * 12,
                    0, -0.02, 0);
        return 3;
    }
}
