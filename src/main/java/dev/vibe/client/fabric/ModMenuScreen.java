package dev.vibe.client.fabric;

import dev.vibe.client.core.ConfigManager;
import dev.vibe.client.core.FeatureConfig;
import dev.vibe.client.core.FeatureRegistry;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.*;

/** Module browser: search, categories, favorites, recents and a settings panel per module. */
public final class ModMenuScreen extends Screen {
    private static final String VERSION = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("vibehack")
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("dev");
    private static final int W = 416, H = 228, SIDE = 98;
    private static final int[] THEMES = {0xFF8B5CF6, 0xFFD946EF, 0xFF3B82F6, 0xFF10B981, 0xFFEF4444};
    private static final int[] COLORS = {0xFFD946EF, 0xFF8B5CF6, 0xFFFFFFFF, 0xFF38BDF8, 0xFF34D399, 0xFFFBBF24, 0xFFF87171};

    private final FeatureRegistry<Module> modules;
    private final ConfigManager config;
    private final List<String> tabs = new ArrayList<>(List.of("All", "Favorites", "Recent"));
    private final Map<String, Float> anim = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    String tab = "All", search = "", metCat = "All";
    Module selected;
    private Module bindTarget;
    private boolean swallowChar, profilesPage;
    private String notice = "", input = "", renaming, confirmDelete, view = "";
    private int scroll;
    private long viewAt, closingAt;
    private float tabY = -1;

    private record Hit(String id, int x, int y, int w, int h, Runnable action) {}

    ModMenuScreen(FeatureRegistry<Module> modules, ConfigManager config) {
        super(Text.literal("VIBEHACK"));
        this.modules = modules;
        this.config = config;
        for (Module.Category c : Module.Category.values()) tabs.add(c.label);
        tabs.add("Keybinds");
    }

    private boolean animations() {
        for (Module m : modules.all())
            if (m.id().equals("custom.theme")) return m.option(config.get(m), "anims") == 0;
        return true;
    }

    /** 0..1 eased progress of the current view's entrance, optionally delayed for staggering. */
    private float enter(long now, int delayMs) {
        if (!animations()) return 1;
        float t = Math.max(0f, Math.min(1f, (now - viewAt - delayMs) / 220f));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    int accent() {
        for (Module m : modules.all())
            if (m.id().equals("custom.theme") && config.get(m).enabled) return THEMES[(int) m.option(config.get(m), "theme")];
        return THEMES[0];
    }

    private List<Module> shown() {
        String q = search.toLowerCase(Locale.ROOT);
        List<Module> out = new ArrayList<>();
        for (Module m : modules.all()) {
            FeatureConfig c = config.get(m);
            boolean match = !q.isEmpty()
                    ? (m.name() + " " + m.description()).toLowerCase(Locale.ROOT).contains(q)
                    : switch (tab) {
                        case "All" -> true;
                        case "Favorites" -> c.favorite;
                        case "Recent" -> c.lastUsed > 0;
                        default -> m.category().label.equals(tab)
                                && (!tab.equals("Meteor") || metCat.equals("All") || metCat.equals(MeteorBridge.categoryOf(m.id())));
                    };
            if (match) out.add(m);
        }
        if (q.isEmpty() && tab.equals("Recent"))
            out.sort(Comparator.comparingLong((Module m) -> config.get(m).lastUsed).reversed());
        return out;
    }

    private final long openedAt = System.currentTimeMillis();

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        hits.clear();
        long now = System.currentTimeMillis();
        float open = Math.min(1f, (now - openedAt) / 280f);
        open = 1 - (1 - open) * (1 - open) * (1 - open);
        if (!animations()) open = 1;
        if (closingAt > 0) { float out = Math.min(1f, (now - closingAt) / 160f); open *= 1 - out * out; }
        String key = profilesPage ? "profiles" : selected != null ? selected.id() : search.isEmpty() ? tab : "search";
        if (!key.equals(view)) { view = key; viewAt = now; }
        int x = (width - W) / 2, y = (height - H) / 2 + Math.round((1 - open) * 18), accent = accent();
        int hot = mix(accent, 0xFFC026D3, 0.55f);

        ctx.fillGradient(0, 0, width, height, withAlpha(0xFF020006, (int) (0x70 * open)), withAlpha(mix(accent, 0xFF000000, 0.72f), (int) (0x58 * open)));
        // drifting sparks behind the panel
        for (int i = 0; i < 34; i++) {
            double speed = 0.006 + (i % 5) * 0.003;
            int sx = (int) ((i * 97.3 + Math.sin(now / 1400.0 + i) * 9 + width) % width);
            int sy = (int) (height - ((now * speed + i * 53.7) % height));
            int size = i % 7 == 0 ? 2 : 1;
            int alpha = (int) ((70 + 60 * Math.sin(now / 500.0 + i * 2)) * open);
            ctx.fill(sx, sy, sx + size, sy + size, withAlpha(i % 2 == 0 ? accent : hot, alpha));
        }

        aura(ctx, x, y, now, accent, hot, open);

        // outer glow, then a border whose colors breathe between accent and magenta
        for (int i = 6; i >= 1; i--)
            ring(ctx, x - i - 1, y - i - 1, W + 2 * i + 2, H + 2 * i + 2, 8 + i, withAlpha(accent, 7 + (6 - i) * 7));
        float wave = (float) (0.5 + 0.5 * Math.sin(now / 900.0));
        round(ctx, x, y, W, H, 7, 0xD005020C);
        ctx.fillGradient(x + 7, y + 1, x + W - 7, y + 46, 0x26FFFFFF, 0x00FFFFFF);
        ctx.fill(x + 8, y + 1, x + W - 8, y + 2, 0x55FFFFFF);
        ring(ctx, x - 1, y - 1, W + 2, H + 2, 8, withAlpha(mix(accent, hot, wave), 0xC8));
        round(ctx, x + 4, y + 4, SIDE - 6, H - 8, 5, 0x12FFFFFF);

        ctx.drawItem(new ItemStack(Items.AMETHYST_SHARD), x + 8, y + 8);
        wordmark(ctx, x + 27, y + 9, now, accent, hot);
        ctx.drawText(textRenderer, "v" + VERSION, x + 27, y + 20, 0xFF9A8CB8, false);

        int pitch = Math.min(17, 186 / tabs.size()), th = pitch - 1;
        for (int i = 0; i < tabs.size(); i++) {
            String t = tabs.get(i);
            int ty = y + 33 + i * pitch;
            boolean on = search.isEmpty() && selected == null && !profilesPage && t.equals(tab);
            if (on) {
                float target = i * pitch;
                tabY = tabY < 0 || !animations() ? target : tabY + (target - tabY) * 0.3f;
                int hy = y + 33 + Math.round(tabY);
                round(ctx, x + 7, hy, SIDE - 12, th, 4, withAlpha(accent, 0x55));
                round(ctx, x + 7, hy + 2, 3, th - 4, 1, hot);
            } else if (inside(mx, my, x + 7, ty, SIDE - 12, th)) round(ctx, x + 7, ty, SIDE - 12, th, 4, 0x16FFFFFF);
            ctx.drawTextWithShadow(textRenderer, t, x + 15, ty + (th - 8) / 2 + 1, on ? 0xFFFFFFFF : 0xFFAFA0C4);
            hits.add(new Hit("tab:" + t, x + 7, ty, SIDE - 12, th, () -> {
                tab = t; search = ""; selected = null; scroll = 0; bindTarget = null; notice = "";
                profilesPage = false; renaming = null; confirmDelete = null; input = "";
            }));
        }

        int px = x + SIDE + 6, pw = W - SIDE - 14;
        if (profilesPage) renderProfiles(ctx, px + Math.round((1 - enter(now, 0)) * 14), y, pw, accent);
        else if (selected != null) renderSettings(ctx, px + Math.round((1 - enter(now, 0)) * 14), y, pw, accent, selected);
        else if (tab.equals("Keybinds")) renderKeybinds(ctx, px, y, pw, accent, now);
        else renderList(ctx, mx, my, px, y, pw, accent, hot);
    }

    private static String keyName(int key) {
        return key < 0 ? "Not set" : InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }

    private void searchBox(DrawContext ctx, int px, int y, int sw, int accent, String text, String placeholder) {
        round(ctx, px, y, sw, 19, 6, 0x1CFFFFFF);
        ring(ctx, px, y, sw, 19, 6, text.isEmpty() ? 0x38FFFFFF : withAlpha(accent, 0xC0));
        ctx.drawTextWithShadow(textRenderer, text.isEmpty() ? placeholder : text + "_", px + 9, y + 6,
                text.isEmpty() ? 0xFF6F617F : 0xFFFFFFFF);
    }

    private void renderKeybinds(DrawContext ctx, int px, int y, int pw, int accent, long now) {
        searchBox(ctx, px, y + 7, pw, accent, search, "Search keybinds...");
        String q = search.toLowerCase(Locale.ROOT);
        List<Module> list = new ArrayList<>();
        for (Module m : modules.all())
            if (q.isEmpty() || m.name().toLowerCase(Locale.ROOT).contains(q)) list.add(m);
        int visible = 9;
        scroll = Math.max(0, Math.min(scroll, list.size() - visible));
        for (int i = scroll; i < Math.min(list.size(), scroll + visible); i++) {
            Module m = list.get(i);
            FeatureConfig c = config.get(m);
            int ry = y + 31 + (i - scroll) * 20 + Math.round((1 - enter(now, (i - scroll) * 25)) * 10);
            round(ctx, px, ry, pw, 18, 5, 0x14FFFFFF);
            ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(m.name(), pw - 146), px + 8, ry + 5, c.key < 0 ? 0xFFA294B5 : 0xFFFFFFFF);
            button(ctx, "bind:" + m.id(), bindTarget == m ? "Press a key..." : keyName(c.key), px + pw - 132, ry + 1, 106, () -> {
                bindTarget = m; notice = "Esc cancels, Delete clears";
            });
            if (c.key >= 0)
                button(ctx, "unbind:" + m.id(), "x", px + pw - 22, ry + 1, 20, () -> { c.key = -1; bindTarget = null; notice = ""; });
        }
        if (list.isEmpty()) ctx.drawTextWithShadow(textRenderer, "No modules match", px + 9, y + 43, 0xFF6F617F);
        ctx.drawText(textRenderer, notice, px + 4, y + H - 16, accent, false);
    }

    private void renderProfiles(DrawContext ctx, int px, int y, int pw, int accent) {
        button(ctx, "profiles:back", "< Back", px, y + 8, 50, () -> {
            profilesPage = false; renaming = null; confirmDelete = null; input = ""; notice = ""; scroll = 0;
        });
        ctx.drawTextWithShadow(textRenderer, "Profiles", px + 60, y + 12, 0xFFFFFFFF);
        List<String> all = config.profiles();
        int visible = 7;
        scroll = Math.max(0, Math.min(scroll, all.size() - visible));
        for (int i = scroll; i < Math.min(all.size(), scroll + visible); i++) {
            String name = all.get(i);
            boolean active = name.equals(config.profile()), mine = !ConfigManager.PROFILES.contains(name);
            int ry = y + 31 + (i - scroll) * 20, nw = mine ? pw - 122 : pw;
            round(ctx, px, ry, nw, 17, 5, active ? withAlpha(accent, 0x60) : 0x14FFFFFF);
            if (active) ring(ctx, px, ry, nw, 17, 5, withAlpha(accent, 0xD0));
            ctx.drawTextWithShadow(textRenderer, name + (active ? "  (active)" : ""), px + 8, ry + 5, active ? 0xFFFFFFFF : 0xFFC4B5D9);
            hits.add(new Hit("use:" + name, px, ry, nw, 17, () -> profileAction("Switched to " + name, () -> config.switchTo(name))));
            if (mine) {
                button(ctx, "rename:" + name, "Rename", px + pw - 118, ry, 60, () -> {
                    renaming = name; input = ""; confirmDelete = null; notice = "Type the new name, then press Enter";
                });
                button(ctx, "delete:" + name, name.equals(confirmDelete) ? "Sure?" : "Delete", px + pw - 54, ry, 54, () -> {
                    if (name.equals(confirmDelete)) { confirmDelete = null; renaming = null; profileAction("Deleted " + name, () -> config.delete(name)); }
                    else { confirmDelete = name; notice = "Click again to delete " + name; }
                });
            }
        }
        searchBox(ctx, px, y + 176, pw - 62, accent, input, renaming == null ? "New profile name..." : "New name for " + renaming);
        button(ctx, "profile:submit", renaming == null ? "Create" : "Save", px + pw - 58, y + 178, 58, this::submitProfile);
        ctx.drawText(textRenderer, notice, px + 4, y + H - 20, accent, false);
    }

    private interface ProfileJob { void run() throws IOException; }

    private void profileAction(String done, ProfileJob job) {
        try { job.run(); notice = done; anim.clear(); }
        catch (IllegalArgumentException e) { notice = e.getMessage(); }
        catch (IOException e) {
            LoggerFactory.getLogger("VIBEHACK").error("Profile action failed", e);
            notice = "Couldn't save that. Check the logs.";
        }
    }

    private void submitProfile() {
        String name = input.trim(), from = renaming;
        String problem = config.problem(name, from);
        if (problem != null) { notice = problem; return; }
        input = ""; renaming = null; confirmDelete = null;
        if (from == null) profileAction("Created " + name, () -> config.create(name));
        else profileAction("Renamed to " + name, () -> config.rename(from, name));
    }

    private void aura(DrawContext ctx, int x, int y, long now, int accent, int hot, float open) {
        int strength = 6, speed = 2;
        for (Module m : modules.all())
            if (m.id().equals("custom.theme")) {
                FeatureConfig c = config.get(m);
                strength = c.enabled ? (int) m.option(c, "aura") : 0;
                speed = (int) m.option(c, "speed");
            }
        for (int blob = 0; blob < 6 && strength > 0; blob++) {
            double a = now * speed / 4200.0 + blob * Math.PI / 3;
            int bx = (int) (x + W / 2 + Math.cos(a) * W * 0.55), by = (int) (y + H / 2 + Math.sin(a) * H * 0.62);
            int color = blob % 2 == 0 ? accent : hot;
            for (int r = 74; r > 6; r -= 9)
                round(ctx, bx - r, by - r, r * 2, r * 2, r, withAlpha(color, (int) (strength * 1.25 * open)));
        }
    }

    private void wordmark(DrawContext ctx, int tx, int ty, long now, int accent, int hot) {
        String word = "VIBE";
        for (int i = 0; i < word.length(); i++) {
            String ch = word.substring(i, i + 1);
            float w = (float) (0.5 + 0.5 * Math.sin(now / 450.0 - i * 0.8));
            ctx.drawTextWithShadow(textRenderer, ch, tx, ty, mix(accent, hot, w));
            tx += textRenderer.getWidth(ch);
        }
        ctx.drawTextWithShadow(textRenderer, "HACK", tx, ty, 0xFFFFFFFF);
    }

    private static Item icon(Module m) {
        return switch (m.id()) {
            case "hud.fps" -> Items.REDSTONE;
            case "hud.coords" -> Items.FILLED_MAP;
            case "hud.clock" -> Items.CLOCK;
            case "hud.memory" -> Items.COMPARATOR;
            case "hud.direction" -> Items.COMPASS;
            case "survival.biome" -> Items.OAK_SAPLING;
            case "survival.day" -> Items.SUNFLOWER;
            case "survival.speed" -> Items.FEATHER;
            case "pvp.cps" -> Items.IRON_SWORD;
            case "pvp.keys" -> Items.LEVER;
            case "pvp.armor" -> Items.DIAMOND_CHESTPLATE;
            case "pvp.potions" -> Items.BREWING_STAND;
            case "survival.tool" -> Items.DIAMOND_PICKAXE;
            case "visual.zoom" -> Items.SPYGLASS;
            case "visual.crosshair" -> Items.TARGET;
            case "visual.blood" -> Items.RED_DYE;
            case "visual.killfx" -> Items.FIREWORK_ROCKET;
            case "custom.style" -> Items.PAINTING;
            case "visual.sky" -> Items.ENDER_EYE;
            case "cosmetic.main" -> Items.GOLDEN_HELMET;
            case "cosmetic.second" -> Items.ELYTRA;
            case "cosmetic.aura" -> Items.BLAZE_POWDER;
            case "hud.health" -> Items.GOLDEN_APPLE;
            case "hud.food" -> Items.COOKED_BEEF;
            case "hud.xp" -> Items.EXPERIENCE_BOTTLE;
            case "hud.held" -> Items.STICK;
            case "hud.count" -> Items.CHEST;
            case "hud.slots" -> Items.BARREL;
            case "hud.light" -> Items.TORCH;
            case "hud.target" -> Items.BOW;
            case "hud.death" -> Items.SKELETON_SKULL;
            case "hud.time" -> Items.DAYLIGHT_DETECTOR;
            case "hud.dimension" -> Items.OBSIDIAN;
            case "hud.yaw" -> Items.RECOVERY_COMPASS;
            case "hud.session" -> Items.REPEATER;
            case "hud.date" -> Items.PAPER;
            case "hud.fpsgraph" -> Items.REDSTONE_TORCH;
            case "pvp.preview" -> Items.NETHERITE_HELMET;
            case "hud.blocks" -> Items.BOOKSHELF;
            case "visual.crosshairstudio" -> Items.CROSSBOW;
            case "perf.distance" -> Items.OBSERVER;
            case "qol.autotool" -> Items.GOLDEN_PICKAXE;
            case "hud.server" -> Items.BEACON;
            case "pvp.ping" -> Items.ENDER_PEARL;
            case "multiplayer.players" -> Items.PLAYER_HEAD;
            case "chat.mention" -> Items.BELL;
            case "chat.counter" -> Items.WRITABLE_BOOK;
            case "custom.theme" -> Items.MAGENTA_DYE;
            case "baritone.main" -> Items.LEATHER_BOOTS;
            case "hud.arraylist" -> Items.WRITTEN_BOOK;
            default -> m.id().startsWith("meteor.") ? MeteorBridge.icon(m.id()) : Items.NETHER_STAR;
        };
    }

    private void renderList(DrawContext ctx, int mx, int my, int px, int y, int pw, int accent, int hot) {
        int sw0 = pw - 140, sw = sw0;
        boolean met = tab.equals("Meteor") && search.isEmpty();
        if (met) {
            sw = sw0 - 78;
            List<String> cats = MeteorBridge.categories();
            button(ctx, "metcat", textRenderer.trimToWidth(metCat, 62), px + sw0 - 74, y + 8, 70, () -> {
                metCat = cats.get((Math.max(0, cats.indexOf(metCat)) + 1) % cats.size());
                scroll = 0;
            });
        }
        button(ctx, "profile", textRenderer.trimToWidth(config.profile(), 60), px + sw0 + 4, y + 8, 66, () -> {
            profilesPage = true; notice = ""; input = ""; scroll = 0;
        });
        button(ctx, "studio", "HUD Studio", px + sw0 + 74, y + 8, 66, () -> client.setScreen(new HudStudioScreen(modules, config)));
        round(ctx, px, y + 7, sw, 19, 6, 0x1CFFFFFF);
        ring(ctx, px, y + 7, sw, 19, 6, search.isEmpty() ? 0x38FFFFFF : withAlpha(accent, 0xC0));
        ctx.drawTextWithShadow(textRenderer, search.isEmpty() ? "Search..." : search + "_", px + 9, y + 13,
                search.isEmpty() ? 0xFF6F617F : 0xFFFFFFFF);

        List<Module> list = shown();
        int cols = 3, gap = 5, cw = (pw - gap * (cols - 1)) / cols, ch = 93, top = y + 31;
        int rows = (list.size() + cols - 1) / cols;
        scroll = Math.max(0, Math.min(scroll, rows - 2));
        if (list.isEmpty())
            ctx.drawTextWithShadow(textRenderer, tab.equals("Favorites") && search.isEmpty() ? "Star a module to see it here" : tab.equals("Meteor") && !MeteorBridge.installed() ? "Meteor Client is not installed (or has not started yet)" : "No modules here yet", px + 9, top + 12, 0xFF6F617F);
        for (int i = scroll * cols; i < Math.min(list.size(), (scroll + 2) * cols); i++) {
            Module m = list.get(i);
            FeatureConfig c = config.get(m);
            int j = i - scroll * cols, cx = px + (j % cols) * (cw + gap);
            int cy = top + (j / cols) * (ch + gap) + Math.round((1 - enter(System.currentTimeMillis(), j * 35)) * 12);
            boolean hover = inside(mx, my, cx, cy, cw, ch);
            float t = anim.getOrDefault(m.id(), c.enabled ? 1f : 0f);
            t += ((c.enabled ? 1f : 0f) - t) * 0.25f;
            anim.put(m.id(), t);

            round(ctx, cx, cy, cw, ch, 6, hover ? 0x30FFFFFF : 0x1AFFFFFF);
            ring(ctx, cx, cy, cw, ch, 6, 0x30FFFFFF);
            if (t > 0.05f) ring(ctx, cx - 1, cy - 1, cw + 2, ch + 2, 7, withAlpha(mix(accent, hot, t), (int) (t * 220)));
            round(ctx, cx + 2, cy + 2, cw - 4, 47, 5, withAlpha(accent, (int) (14 + t * 42) + (hover ? 14 : 0)));

            var mat = ctx.getMatrices();
            mat.push();
            float bob = hover ? (float) Math.sin(System.currentTimeMillis() / 260.0) * 1.5f : 0;
            mat.translate(cx + cw / 2f - 14, cy + 11 + bob, 0);
            mat.scale(1.75f, 1.75f, 1);
            ctx.drawItem(new ItemStack(icon(m)), 0, 0);
            mat.pop();

            ctx.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(m.name(), cw - 6), cx + cw / 2, cy + 55, c.enabled ? 0xFFFFFFFF : 0xFFA294B5);

            int fx = cx + cw - 15;
            ctx.drawTextWithShadow(textRenderer, "★", fx + 3, cy + 6, c.favorite ? 0xFFFBBF24 : hover ? 0xFF75667F : 0xFF443750);
            hits.add(new Hit("star:" + m.id(), fx, cy + 3, 14, 14, () -> c.favorite = !c.favorite));

            int gx = cx + 5, gy = cy + 71, sx = cx + cw - 35;
            int ew = sx - gx - 4;
            round(ctx, gx, gy, ew, 16, 5, inside(mx, my, gx, gy, ew, 16) ? 0x38FFFFFF : 0x1CFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, "Edit", gx + ew / 2, gy + 4, 0xFFD6C9E8);
            hits.add(new Hit("edit:" + m.id(), gx, gy, ew, 16, () -> { selected = m; notice = ""; }));

            round(ctx, sx, gy + 1, 30, 14, 7, mix(0xFF332A40, accent, t));
            int knob = sx + 2 + Math.round(t * 16);
            round(ctx, knob, gy + 3, 10, 10, 5, 0xFFFFFFFF);
            hits.add(new Hit("toggle:" + m.id(), sx, gy + 1, 30, 14, () -> {
                c.enabled = !c.enabled;
                c.lastUsed = System.currentTimeMillis();
            }));

            if (hover) {
                String d = m.description();
                int tw = textRenderer.getWidth(d) + 14, ttx = (width - tw) / 2, tty = y + H + 6;
                if (tty + 16 <= height) {
                    round(ctx, ttx, tty, tw, 15, 5, 0xE00B0613);
                    ctx.drawTextWithShadow(textRenderer, d, ttx + 7, tty + 4, 0xFFE9D5FF);
                }
            }
        }
        if (rows > 2) {
            int track = 2 * ch + gap, bar = Math.max(16, track * 2 / rows);
            int by = top + (track - bar) * scroll / (rows - 2);
            round(ctx, px + pw + 2, by, 3, bar, 1, withAlpha(accent, 0xB0));
        }
    }

    private int metPage;

    private void renderSettings(DrawContext ctx, int px, int y, int pw, int accent, Module m) {
        FeatureConfig c = config.get(m);
        round(ctx, px, y + 30, pw, H - 61, 6, 0x0EFFFFFF);
        button(ctx, "back", "< Back", px, y + 8, 50, () -> { selected = null; metPage = 0; bindTarget = null; notice = ""; });
        ctx.drawItem(new ItemStack(icon(m)), px + 57, y + 8);
        ctx.drawTextWithShadow(textRenderer, m.name(), px + 78, y + 12, 0xFFFFFFFF);
        ctx.drawText(textRenderer, textRenderer.trimToWidth(m.description(), pw - 16), px + 8, y + 37, 0xFF9A8FB0, false);
        int ry = y + 54, lx = px + 8;

        ctx.drawTextWithShadow(textRenderer, m.holdKey() ? "Hold key" : "Toggle key", lx, ry + 4, 0xFFC4B5D9);
        button(ctx, "bind", bindTarget == m ? "Press a key..." : keyName(c.key), lx + 92, ry, 110, () -> { bindTarget = m; notice = "Esc cancels, Delete clears"; });
        ry += 23;
        if (m.id().startsWith("meteor.")) {
            ctx.drawTextWithShadow(textRenderer, "Module settings", lx, ry + 4, 0xFFC4B5D9);
            button(ctx, "meteorsettings", "All Meteor settings", lx + 92, ry, 130, () -> MeteorBridge.openSettings(client, m.id()));
            ry += 23;
            var rows = MeteorBridge.rows(m.id());
            int per = Math.max(1, (y + H - 34 - ry) / 20);
            int pages = Math.max(1, (rows.size() + per - 1) / per);
            metPage = Math.max(0, Math.min(metPage, pages - 1));
            for (int i = metPage * per; i < Math.min(rows.size(), (metPage + 1) * per); i++) {
                var r = rows.get(i);
                ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(r.title(), 88), lx, ry + 4, 0xFFC4B5D9);
                button(ctx, "ms" + i + "-", "<", lx + 92, ry, 20, r.down());
                ctx.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(r.value(), 66), lx + 147, ry + 4, 0xFFFFFFFF);
                button(ctx, "ms" + i + "+", ">", lx + 182, ry, 20, r.up());
                ry += 20;
            }
            if (pages > 1) {
                int pg = metPage;
                button(ctx, "mspage-", "<", px + pw - 74, y + H - 24, 20, () -> metPage = Math.max(0, pg - 1));
                ctx.drawCenteredTextWithShadow(textRenderer, (pg + 1) + "/" + pages, px + pw - 37, y + H - 20, 0xFFFFFFFF);
                button(ctx, "mspage+", ">", px + pw - 22, y + H - 24, 20, () -> metPage = Math.min(pages - 1, pg + 1));
            }
        }

        if (m.text() != null || m.id().startsWith("visual.crosshair")) {
            ctx.drawTextWithShadow(textRenderer, "Color", lx, ry + 3, 0xFFC4B5D9);
            for (int i = 0; i < COLORS.length; i++) {
                int color = COLORS[i], sx = lx + 92 + i * 19;
                if (color == c.color) round(ctx, sx - 2, ry - 2, 19, 19, 9, 0xFFFFFFFF);
                round(ctx, sx, ry, 15, 15, 7, color);
                hits.add(new Hit("color:" + i, sx, ry, 15, 15, () -> c.color = color));
            }
            ry += 23;
        }
        if (m.text() != null) {
            ry = stepper(ctx, "scale", "Size", c.scale, 0.5, 4, 0.25, lx, ry, v -> c.scale = v);
            ry = stepper(ctx, "x", "Position X", c.x, 0, 1, 0.05, lx, ry, v -> c.x = v);
            ry = stepper(ctx, "y", "Position Y", c.y, 0, 1, 0.04, lx, ry, v -> c.y = v);
        }
        for (Module.Option o : m.options()) {
            double value = m.option(c, o.key());
            if (o.names().isEmpty()) {
                ry = stepper(ctx, o.key(), o.label(), value, o.min(), o.max(), o.step(), lx, ry, v -> c.options.put(o.key(), v));
            } else {
                int n = o.names().size(), i = (int) value;
                ctx.drawTextWithShadow(textRenderer, o.label() + "  (" + (i + 1) + "/" + n + ")", lx, ry + 4, 0xFFC4B5D9);
                ry += 18;
                button(ctx, o.key() + "-", "<", lx, ry, 20, () -> c.options.put(o.key(), (double) ((i + n - 1) % n)));
                ctx.drawCenteredTextWithShadow(textRenderer, o.names().get(i), lx + 147, ry + 4, 0xFFFFFFFF);
                button(ctx, o.key() + "+", ">", lx + 274, ry, 20, () -> c.options.put(o.key(), (double) ((i + 1) % n)));
                ry += 21;
            }
        }

        button(ctx, "reset", "Reset", px, y + H - 24, 50, () -> {
            FeatureConfig d = m.defaults();
            c.x = d.x; c.y = d.y; c.scale = d.scale; c.color = d.color; c.key = d.key; c.options.clear();
            notice = "Reset to defaults";
        });
        ctx.drawText(textRenderer, notice, px + 58, y + H - 20, accent, false);
    }

    private int stepper(DrawContext ctx, String id, String label, double value, double min, double max, double step,
                        int px, int ry, java.util.function.DoubleConsumer set) {
        ctx.drawTextWithShadow(textRenderer, label, px, ry + 4, 0xFFC4B5D9);
        button(ctx, id + "-", "-", px + 92, ry, 20, () -> set.accept(Math.max(min, value - step)));
        ctx.drawCenteredTextWithShadow(textRenderer, String.format(Locale.ROOT, "%.2f", value), px + 147, ry + 4, 0xFFFFFFFF);
        button(ctx, id + "+", "+", px + 182, ry, 20, () -> set.accept(Math.min(max, value + step)));
        return ry + 20;
    }

    private void button(DrawContext ctx, String id, String label, int bx, int by, int bw, Runnable action) {
        round(ctx, bx, by, bw, 16, 5, withAlpha(accent(), 0x48));
        ctx.drawCenteredTextWithShadow(textRenderer, label, bx + bw / 2, by + 4, 0xFFF5F3FF);
        hits.add(new Hit(id, bx, by, bw, 16, action));
    }

    private static void round(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        ctx.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = (int) Math.round(r - Math.sqrt(r * r - d * d));
            ctx.fill(x + in, y + i, x + w - in, y + i + 1, color);
            ctx.fill(x + in, y + h - i - 1, x + w - in, y + h - i, color);
        }
    }

    /** 1px rounded outline, so translucent panels aren't tinted by a filled border underneath. */
    private static void ring(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        ctx.fill(x, y + r, x + 1, y + h - r, color);
        ctx.fill(x + w - 1, y + r, x + w, y + h - r, color);
        int prev = r;
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = (int) Math.round(r - Math.sqrt(r * r - d * d));
            int end = i == 0 ? w - in : in + Math.max(1, prev - in);
            if (i == 0) {
                ctx.fill(x + in, y, x + w - in, y + 1, color);
                ctx.fill(x + in, y + h - 1, x + w - in, y + h, color);
            } else {
                ctx.fill(x + in, y + i, x + end, y + i + 1, color);
                ctx.fill(x + w - end, y + i, x + w - in, y + i + 1, color);
                ctx.fill(x + in, y + h - i - 1, x + end, y + h - i, color);
                ctx.fill(x + w - end, y + h - i - 1, x + w - in, y + h - i, color);
            }
            prev = in;
        }
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int ca = (a >>> s) & 0xFF, cb = (b >>> s) & 0xFF;
            out |= (Math.round(ca + (cb - ca) * t) & 0xFF) << s;
        }
        return out;
    }

    private static int withAlpha(int color, int alpha) { return (color & 0xFFFFFF) | (alpha << 24); }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Center of a clickable element from the last frame, used by the in-game self-test. */
    int[] centerOf(String id) {
        for (Hit h : hits) if (h.id.equals(id)) return new int[]{h.x + h.w / 2, h.y + h.h / 2};
        return null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || closingAt > 0) return false;
        for (Hit h : List.copyOf(hits)) {
            if (inside(mx, my, h.x, h.y, h.w, h.h)) {
                h.action.run();
                client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (selected == null) scroll -= (int) Math.signum(vertical);
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (swallowChar) { swallowChar = false; return true; }
        if (bindTarget != null || closingAt > 0 || chr < ' ') return false;
        if (profilesPage) {
            if (input.length() < 16) input += chr;
            return true;
        }
        if (selected == null && search.length() < 32) {
            search += chr; scroll = 0; return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        swallowChar = false;
        if (bindTarget != null) {
            swallowChar = true;
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) { bindTarget = null; notice = ""; return true; }
            if (keyCode == GLFW.GLFW_KEY_DELETE) { config.get(bindTarget).key = -1; bindTarget = null; notice = ""; return true; }
            if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) { notice = "Right Shift opens this menu"; return true; }
            for (Module other : modules.all())
                if (other != bindTarget && config.get(other).key == keyCode) { notice = "Already used by " + other.name(); return true; }
            config.get(bindTarget).key = keyCode;
            bindTarget = null; notice = "";
            return true;
        }
        if (profilesPage) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                if (renaming != null) renaming = null; else profilesPage = false;
                input = ""; notice = "";
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { submitProfile(); return true; }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!input.isEmpty()) input = input.substring(0, input.length() - 1);
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) { search = search.substring(0, search.length() - 1); return true; }
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() {
        if (!animations()) { super.close(); return; }
        if (closingAt == 0) closingAt = System.currentTimeMillis();
    }

    @Override
    public void tick() {
        if (closingAt > 0 && System.currentTimeMillis() - closingAt >= 160) super.close();
    }

    @Override
    public void removed() {
        try { config.save(); } catch (IOException e) {
            LoggerFactory.getLogger("VIBEHACK").error("Could not save module settings", e);
        }
    }

    @Override
    public boolean shouldPause() { return false; }
}
