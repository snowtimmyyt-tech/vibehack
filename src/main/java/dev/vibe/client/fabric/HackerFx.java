package dev.vibe.client.fabric;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The "hacking" look: the title screen is replaced by HackerTitleScreen, and while a world or server is loading a purple terminal
 * is drawn over the normal loading screen. It is cosmetic only and has no progress bar of its own.
 */
public final class HackerFx {
    static final int PURPLE = 0xFFB026FF, DIM = 0xFF5B1A8C, BRIGHT = 0xFFE0AAFF, BG = 0xFF030008;
    private static final Logger LOG = LoggerFactory.getLogger("VIBEHACK");
    private static final String GLYPHS = "01ABCDEF<>/\\#$%&=+*";
    private static final List<Class<?>> LOADING = new ArrayList<>();
    static int overlaysDrawn;
    /** Lets the self-test draw the menu background while it is inside a world. */
    static boolean forceMenuBackground;
    /** How many frames the overlay was drawn over each kind of loading screen (for the self-test). */
    static final java.util.Map<String, Integer> DRAWN = new java.util.TreeMap<>();

    private HackerFx() {}

    static List<Class<?>> loadingScreens() { return LOADING; }

    /** Called after any screen draws its background: menus outside a world get the rising purple code on black. */
    public static void menuBackground(DrawContext ctx, net.minecraft.client.gui.screen.Screen screen) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (screen instanceof HackerTitleScreen || (mc.world != null && !forceMenuBackground)) return;
        ctx.fill(0, 0, screen.width, screen.height, 0xE6030008);
        rain(ctx, screen.width, screen.height, Util.getMeasuringTimeMs(), 90);
    }

    static void install() {
        for (String n : new String[]{
                "net.minecraft.client.gui.screen.LevelLoadingScreen",
                "net.minecraft.client.gui.screen.world.LevelLoadingScreen",
                "net.minecraft.client.gui.screen.ProgressScreen",
                "net.minecraft.client.gui.screen.DownloadingTerrainScreen",
                "net.minecraft.client.gui.screen.multiplayer.ConnectScreen",
                "net.minecraft.client.gui.screen.ConnectScreen"}) {
            try {
                String runtime = FabricLoader.getInstance().getMappingResolver().mapClassName("named", n);
                LOADING.add(Class.forName(runtime));
            } catch (Throwable ignored) {
                // this name does not exist in this Minecraft version
            }
        }
        LOG.info("Hacker loading overlay covers {} screens", LOADING.size());
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen) {
                client.execute(() -> { if (client.currentScreen == screen) client.setScreen(new HackerTitleScreen()); });
            } else if (LOADING.contains(screen.getClass())) {
                long start = Util.getMeasuringTimeMs();
                ScreenEvents.afterRender(screen).register((s, ctx, mx, my, d) -> { loading(ctx, s.width, s.height, Util.getMeasuringTimeMs() - start); overlaysDrawn++; DRAWN.merge(s.getClass().getSimpleName(), 1, Integer::sum); });
            }
        });
    }

    /** Purple glyph columns rising up the screen. */
    static void rain(DrawContext ctx, int w, int h, long t, int alphaMax) {
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int len = 14;
        for (int col = 0; col * 9 < w; col++) {
            int seed = col * 7919 + 13;
            int speed = 40 + (seed & 31);                       // pixels per second
            int span = h + len * 10;
            int head = (int) ((t * speed / 1000 + (seed * 31 & 1023)) % span);
            for (int i = 0; i < len; i++) {
                int y0 = head - i * 10;
                if (y0 < -9 || y0 > h) continue;
                int y = h - 9 - y0; // the code rises: the bright head leads upwards
                int a = alphaMax * (len - i) / len;
                int r = (int) ((t / 120 + col * 31 + y * 7 + i) & 0x7fffffff);
                char c = GLYPHS.charAt(r % GLYPHS.length());
                int color = i == 0 ? (BRIGHT & 0xFFFFFF) | (Math.min(255, a * 2) << 24) : (PURPLE & 0xFFFFFF) | (a << 24);
                ctx.drawText(tr, String.valueOf(c), col * 9, y, color, false);
            }
        }
    }

    private static final String[] STEPS = {
            "resolving target host", "spoofing client handshake", "bypassing chunk firewall", "injecting VIBEHACK payload",
            "decrypting world seed 0x%08X", "escalating privileges", "mounting Meteor modules", "attaching Baritone pathfinder",
            "bypassing anti-cheat", "patching render pipeline", "opening backdoor on port 25565", "syncing entities"};

    /** The terminal drawn over the normal loading screens. */
    static void loading(DrawContext ctx, int w, int h, long ms) {
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        ctx.fill(0, 0, w, h, 0xF2030008);
        rain(ctx, w, h, ms, 70);
        int bw = Math.min(300, w - 20), bh = 130, bx = (w - bw) / 2, by = (h - bh) / 2;
        ctx.fill(bx, by, bx + bw, by + bh, 0xF0000000);
        ctx.drawBorder(bx, by, bw, bh, PURPLE);
        ctx.drawText(tr, "[ VIBEHACK ] BREACH SEQUENCE", bx + 8, by + 7, BRIGHT, false);
        int lines = (int) Math.min(STEPS.length, ms / 330);
        int shown = Math.min(lines, 8), first = lines - shown;
        for (int i = 0; i < shown; i++) {
            int n = first + i;
            String s = STEPS[n].contains("%") ? String.format(Locale.ROOT, STEPS[n], 0x5EED0000 + n * 7919) : STEPS[n];
            String dots = ".".repeat(Math.max(2, 38 - s.length()));
            boolean last = n == lines - 1 && lines < STEPS.length;
            ctx.drawText(tr, "> " + s + " " + dots + (last && (ms / 250) % 2 == 0 ? " _" : " OK"), bx + 8, by + 22 + i * 11, last ? BRIGHT : PURPLE, false);
        }
        // a scanner that sweeps back and forth: loading time is unknown, so no fake percentage
        int sw = bw - 16, pos = (int) (Math.abs(((ms / 8) % (2 * sw)) - sw));
        ctx.fill(bx + 8, by + bh - 14, bx + 8 + sw, by + bh - 10, 0xFF1A0530);
        ctx.fill(bx + 8 + Math.max(0, pos - 18), by + bh - 14, bx + 8 + Math.min(sw, pos + 18), by + bh - 10, PURPLE);
        if (ms > 4200 && (ms / 400) % 2 == 0) ctx.drawCenteredTextWithShadow(tr, "ACCESS GRANTED", w / 2, by + bh + 8, BRIGHT);
    }
}
