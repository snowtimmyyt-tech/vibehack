package dev.vibe.client.fabric;

import dev.vibe.client.core.FeatureConfig;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** FPS graph, armor preview, crosshair studio, block history, dynamic render distance, auto tool. */
final class Extras {
    static final List<String> CROSSHAIRS = List.of("Cross", "T", "X", "Brackets", "Box");
    private static final int[] fps = new int[60];
    private static int head = 0, ticks = 0, originalDistance = -1;
    static final Deque<String> blocks = new ArrayDeque<>();

    static void remember(String name) {
        blocks.remove(name);
        blocks.addFirst(name);
        while (blocks.size() > 4) blocks.removeLast();
    }

    static void tick(VibeClient vc, MinecraftClient mc) {
        Module dyn = vc.find("perf.distance");
        FeatureConfig d = vc.config.get(dyn);
        if (!d.enabled && originalDistance > 0) {
            mc.options.getViewDistance().setValue(originalDistance);
            originalDistance = -1;
        }
        if (mc.player == null || mc.world == null) return;
        ticks++;
        if (ticks % 5 == 0) { fps[head] = mc.getCurrentFps(); head = (head + 1) % fps.length; }
        if (d.enabled && ticks % 100 == 0) {
            int now = mc.options.getViewDistance().getValue();
            if (originalDistance < 0) originalDistance = now;
            int next = nextDistance(mc.getCurrentFps(), (int) dyn.option(d, "target"), now, (int) dyn.option(d, "min"), originalDistance);
            if (next != now) mc.options.getViewDistance().setValue(next);
        }
        BlockHitResult hit = mc.crosshairTarget instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK ? b : null;
        if (hit == null) return;
        BlockState state = mc.world.getBlockState(hit.getBlockPos());
        if (vc.config.get(vc.find("hud.blocks")).enabled) remember(state.getBlock().getName().getString());
        if (vc.config.get(vc.find("qol.autotool")).enabled && autoToolAllowed(mc.isInSingleplayer())
                && mc.currentScreen == null && mc.options.attackKey.isPressed()) {
            int slot = bestSlot(mc, state);
            if (slot >= 0) select(mc, slot);
        }
    }

    static int nextDistance(int current, int target, int distance, int min, int max) {
        if (current < target * 0.85) return Math.max(Math.min(min, max), distance - 1);
        if (current > target * 1.15) return Math.min(max, distance + 1);
        return distance;
    }

    /** Never runs on servers: automated tool switching is bannable on many of them. */
    static boolean autoToolAllowed(boolean singleplayer) { return singleplayer; }

    static int bestSlot(MinecraftClient mc, BlockState state) {
        int best = -1;
        float speed = 1f;
        for (int i = 0; i < 9; i++) {
            float s = mc.player.getInventory().getStack(i).getMiningSpeedMultiplier(state);
            if (s > speed) { speed = s; best = i; }
        }
        return best;
    }

    static void select(MinecraftClient mc, int slot) {
        mc.player.getInventory().selectedSlot = slot;
    }

    /** Names shown by the Active modules HUD, longest first. Updated every tick by VibeClient. */
    static java.util.List<String> active = java.util.List.of();

    static void draw(String id, DrawContext ctx, MinecraftClient mc, int color) {
        if (id.equals("hud.fpsgraph")) {
            int max = 30;
            for (int v : fps) max = Math.max(max, v);
            ctx.fill(0, 10, 122, 44, 0x80000000);
            for (int i = 0; i < fps.length; i++) {
                int h = fps[(head + i) % fps.length] * 32 / max;
                ctx.fill(1 + i * 2, 43 - h, 3 + i * 2, 43, color);
            }
        } else if (id.equals("hud.arraylist")) {
            int y = 11;
            for (String s : active) { ctx.drawTextWithShadow(mc.textRenderer, s, 0, y, color); y += 10; }
        } else if (id.equals("pvp.preview") && mc.player != null) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            ctx.fill(0, 10, 78, 30, 0x80000000);
            for (int i = 0; i < 4; i++) ctx.drawItem(mc.player.getEquippedStack(slots[i]), 2 + i * 19, 12);
        }
    }

    static int crosshair(DrawContext ctx, int shape, int size, int gap, int color) {
        int cx = ctx.getScaledWindowWidth() / 2, cy = ctx.getScaledWindowHeight() / 2, a = gap, b = gap + size;
        int[][] r = switch (shape) {
            case 0 -> new int[][]{{-b, 0, -a, 1}, {a + 1, 0, b + 1, 1}, {0, -b, 1, -a}, {0, a + 1, 1, b + 1}};
            case 1 -> new int[][]{{-b, 0, -a, 1}, {a + 1, 0, b + 1, 1}, {0, a + 1, 1, b + 1}};
            case 2 -> diagonal(a, b);
            case 3 -> new int[][]{{-b, -b, -b + 1, b}, {b, -b, b + 1, b}, {-b, -b, -b + 3, -b + 1}, {-b, b - 1, -b + 3, b}, {b - 2, -b, b + 1, -b + 1}, {b - 2, b - 1, b + 1, b}};
            default -> new int[][]{{-b, -b, b + 1, -b + 1}, {-b, b, b + 1, b + 1}, {-b, -b, -b + 1, b}, {b, -b, b + 1, b}};
        };
        for (int[] q : r) ctx.fill(cx + q[0], cy + q[1], cx + q[2], cy + q[3], color);
        return r.length;
    }

    private static int[][] diagonal(int a, int b) {
        int[][] out = new int[(b - a) * 4][];
        int n = 0;
        for (int i = a + 1; i <= b; i++) {
            out[n++] = new int[]{i, i, i + 1, i + 1};
            out[n++] = new int[]{-i, i, -i + 1, i + 1};
            out[n++] = new int[]{i, -i, i + 1, -i + 1};
            out[n++] = new int[]{-i, -i, -i + 1, -i + 1};
        }
        return out;
    }
}
