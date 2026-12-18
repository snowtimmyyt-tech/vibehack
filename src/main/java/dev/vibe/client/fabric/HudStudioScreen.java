package dev.vibe.client.fabric;

import dev.vibe.client.core.ConfigManager;
import dev.vibe.client.core.FeatureConfig;
import dev.vibe.client.core.FeatureRegistry;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/** Drag HUD elements around. Click one to select it, then use the buttons to resize. */
final class HudStudioScreen extends Screen {
    private final FeatureRegistry<Module> modules;
    private final ConfigManager config;
    Module selected;
    private boolean dragging;
    private double grabX, grabY;

    HudStudioScreen(FeatureRegistry<Module> modules, ConfigManager config) {
        super(Text.literal("HUD Studio"));
        this.modules = modules;
        this.config = config;
    }

    private int[] box(Module m) {
        FeatureConfig c = config.get(m);
        String s = m.text().apply(client);
        int w = Math.max(40, textRenderer.getWidth(s.isEmpty() ? m.name() : s));
        return new int[]{(int) (c.x * width), (int) (c.y * height), (int) (w * c.scale), (int) (9 * c.scale)};
    }

    void moveTo(Module m, double px, double py) {
        FeatureConfig c = config.get(m);
        c.x = Math.round(Math.max(0, Math.min(width - 10, px)) / 2) * 2.0 / width;
        c.y = Math.round(Math.max(0, Math.min(height - 9, py)) / 2) * 2.0 / height;
        c.validate();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0x90030008);
        for (int gx = 0; gx < width; gx += 20) ctx.fill(gx, 0, gx + 1, height, 0x14B026FF);
        for (int gy = 0; gy < height; gy += 20) ctx.fill(0, gy, width, gy + 1, 0x14B026FF);
        ctx.fill(width / 2, 0, width / 2 + 1, height, 0x28B026FF);
        ctx.fill(0, height / 2, width, height / 2 + 1, 0x28B026FF);
        if (dragging && GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS) dragging = false;
        if (dragging && selected != null) moveTo(selected, mx - grabX, my - grabY);
        for (Module m : modules.all()) {
            if (m.text() == null || !config.get(m).enabled) continue;
            int[] b = box(m);
            boolean on = m == selected;
            ctx.fill(b[0] - 3, b[1] - 3, b[0] + b[2] + 3, b[1] + b[3] + 2, on ? 0x50B026FF : 0x305B1A8C);
            if (on) ctx.drawBorder(b[0] - 3, b[1] - 3, b[2] + 6, b[3] + 5, 0xFFE0AAFF);
            if (m.text().apply(client).isEmpty()) ctx.drawTextWithShadow(textRenderer, m.name(), b[0], b[1], 0xFF9A8FB0);
        }
        int cx = width / 2, by = height - 26;
        ctx.fill(cx - 130, by - 16, cx + 130, by + 22, 0xF0000000);
        ctx.drawBorder(cx - 130, by - 16, 260, 38, 0xFFB026FF);
        String title = "Drag anything. Arrow keys nudge (Shift = 10px). Esc closes.";
        if (selected != null) {
            FeatureConfig sc = config.get(selected);
            title = selected.name() + "  x " + (int) (sc.x * width) + "  y " + (int) (sc.y * height) + "  size " + String.format(java.util.Locale.ROOT, "%.2f", sc.scale);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(title, 252), cx, by - 11, 0xFFE0AAFF);
        String[] labels = {"Smaller", "Bigger", "Reset", "Done"};
        for (int i = 0; i < 4; i++) {
            int x = cx - 124 + i * 63;
            ctx.fill(x, by + 1, x + 59, by + 17, 0xFF000000);
            ctx.drawBorder(x, by + 1, 59, 16, 0xFFB026FF);
            ctx.drawCenteredTextWithShadow(textRenderer, labels[i], x + 29, by + 5, 0xFFB026FF);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        int cx = width / 2, by = height - 26;
        if (my >= by - 16) {
            int i = (int) Math.floor((mx - (cx - 124)) / 63);
            if (i == 3) { close(); return true; }
            if (selected != null && i >= 0 && i < 3) {
                FeatureConfig c = config.get(selected);
                if (i == 0) c.scale -= 0.25;
                if (i == 1) c.scale += 0.25;
                if (i == 2) { FeatureConfig d = selected.defaults(); c.x = d.x; c.y = d.y; c.scale = d.scale; }
                c.validate();
                return true;
            }
        }
        for (Module m : modules.all()) {
            if (m.text() == null || !config.get(m).enabled) continue;
            int[] b = box(m);
            if (mx >= b[0] - 3 && mx < b[0] + b[2] + 3 && my >= b[1] - 3 && my < b[1] + b[3] + 2) {
                selected = m; dragging = true; grabX = mx - b[0]; grabY = my - b[1];
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (selected != null && key >= GLFW.GLFW_KEY_RIGHT && key <= GLFW.GLFW_KEY_UP) {
            int step = (mods & GLFW.GLFW_MOD_SHIFT) != 0 ? 10 : 2;
            int dx = key == GLFW.GLFW_KEY_RIGHT ? step : key == GLFW.GLFW_KEY_LEFT ? -step : 0;
            int dy = key == GLFW.GLFW_KEY_DOWN ? step : key == GLFW.GLFW_KEY_UP ? -step : 0;
            int[] b = box(selected);
            moveTo(selected, b[0] + dx, b[1] + dy);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void removed() {
        try { config.save(); } catch (IOException e) {
            LoggerFactory.getLogger("VIBEHACK").error("Could not save HUD layout", e);
        }
    }

    @Override
    public boolean shouldPause() { return false; }
}
