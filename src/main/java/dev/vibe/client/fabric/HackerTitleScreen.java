package dev.vibe.client.fabric;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** VIBEHACK's title screen: black, purple, falling code, glitching wordmark, black buttons with purple text. */
final class HackerTitleScreen extends Screen {
    private static final String[] TAGLINES = {
            "establishing uplink to minecraft...", "bypassing the launcher...", "hooking render pipeline...",
            "loading 171 Meteor modules...", "attaching Baritone...", "ready. choose a target."};
    private final long born = Util.getMeasuringTimeMs();

    HackerTitleScreen() { super(Text.literal("VIBEHACK")); }

    @Override
    protected void init() {
        int bx = width / 2 - 100, by = height / 2 - 6;
        addDrawableChild(new HackButton(bx, by, 200, 20, "> SINGLEPLAYER", b -> client.setScreen(new SelectWorldScreen(this))));
        addDrawableChild(new HackButton(bx, by + 26, 200, 20, "> MULTIPLAYER", b -> client.setScreen(new MultiplayerScreen(this))));
        addDrawableChild(new HackButton(bx, by + 52, 200, 20, "> OPTIONS", b -> client.setScreen(new OptionsScreen(this, client.options))));
        addDrawableChild(new HackButton(bx, by + 78, 200, 20, "> QUIT", b -> client.scheduleStop()));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long t = Util.getMeasuringTimeMs() - born;
        ctx.fill(0, 0, width, height, HackerFx.BG);
        HackerFx.rain(ctx, width, height, t, 110);
        ctx.fillGradient(0, 0, width, height, 0x00000000, 0xA0000000);

        // wordmark, with a short glitch every couple of seconds
        String word = "VIBEHACK";
        float scale = Math.min(6f, (width - 40) / (float) (textRenderer.getWidth(word)));
        int ww = (int) (textRenderer.getWidth(word) * scale), wx = (width - ww) / 2, wy = Math.max(10, height / 2 - 6 - (int) (8 * scale) - 26);
        boolean glitch = t % 2600 < 160;
        if (glitch) {
            int jx = (int) ((t / 40 % 5) - 2) * 3;
            drawWord(ctx, word, wx + jx, wy, scale, 0x88FF00FF);
            drawWord(ctx, word, wx - jx, wy + 1, scale, 0x886A00FF);
        }
        drawWord(ctx, word, wx, wy, scale, HackerFx.PURPLE);

        // typed tagline
        int line = (int) ((t / 3000) % TAGLINES.length);
        String full = "> " + TAGLINES[line];
        int chars = (int) Math.min(full.length(), (t % 3000) / 45);
        String typed = full.substring(0, chars) + ((t / 300) % 2 == 0 ? "_" : " ");
        ctx.drawCenteredTextWithShadow(textRenderer, typed, width / 2, wy + (int) (8 * scale) + 10, HackerFx.BRIGHT);

        // status strip
        String version = FabricLoader.getInstance().getModContainer("vibehack").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
        String status = "VIBEHACK v" + version + "  |  Meteor: " + (MeteorBridge.installed() ? MeteorBridge.count() + " modules" : "starting")
                + "  |  Baritone: " + (FabricLoader.getInstance().isModLoaded("baritone") ? "ready" : "not installed");
        ctx.fill(0, height - 16, width, height, 0xE0000000);
        ctx.fill(0, height - 16, width, height - 15, HackerFx.PURPLE);
        ctx.drawText(textRenderer, status, 6, height - 11, HackerFx.PURPLE, false);
    }

    private void drawWord(DrawContext ctx, String s, int x, int y, float scale, int color) {
        var m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.scale(scale, scale, 1f);
        ctx.drawText(textRenderer, s, 0, 0, color, false);
        m.pop();
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    private static final class HackButton extends ButtonWidget {
        HackButton(int x, int y, int w, int h, String label, PressAction action) {
            super(x, y, w, h, Text.literal(label), action, DEFAULT_NARRATION_SUPPLIER);
        }

        @Override
        public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
            boolean hot = isHovered();
            ctx.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), hot ? 0xFF14002A : 0xFF000000);
            ctx.drawBorder(getX(), getY(), getWidth(), getHeight(), hot ? HackerFx.BRIGHT : HackerFx.PURPLE);
            ctx.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, getMessage(), getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, hot ? HackerFx.BRIGHT : HackerFx.PURPLE);
        }
    }
}
