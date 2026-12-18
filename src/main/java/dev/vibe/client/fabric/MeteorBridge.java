package dev.vibe.client.fabric;

import dev.vibe.client.core.FeatureConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Shows every Meteor Client module in the VIBEHACK menu and keeps the two in step.
 * Meteor is reached by reflection, so VIBEHACK still runs (without the Meteor tab content) when Meteor is absent.
 * Switching a card in the VIBEHACK menu switches the real Meteor module; switching it in Meteor (its own keybind)
 * updates the card.
 */
final class MeteorBridge {
    private static final Logger LOG = LoggerFactory.getLogger("VIBEHACK");
    private static final String PKG = "meteordevelopment.meteorclient.";
    private static final List<String> ORDER = List.of("Combat", "Player", "Movement", "Render", "World", "Misc");

    private static final Map<String, Object> METEOR = new LinkedHashMap<>();
    private static final Map<String, Module> MINE = new LinkedHashMap<>();
    private static final Map<String, String> CATEGORY = new HashMap<>();
    private static final Map<String, Item> ICON = new HashMap<>();
    private static final List<String> CATEGORIES = new ArrayList<>(List.of("All"));
    private static final Map<String, Boolean> SEEN = new HashMap<>();
    private static Method isActive, toggle;
    private static boolean registered, absent, logged;

    private MeteorBridge() {}

    static void install(VibeClient vc) {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> tick(vc, mc));
    }

    static List<String> categories() { return CATEGORIES; }
    static String categoryOf(String id) { return CATEGORY.getOrDefault(id, ""); }
    static Item icon(String id) { return ICON.getOrDefault(id, Items.NETHER_STAR); }
    static boolean installed() { return registered; }
    static int count() { return MINE.size(); }

    private static void tick(VibeClient vc, MinecraftClient mc) {
        if (absent) return;
        try {
            if (!registered && !register(vc, mc)) return;
            sync(vc);
        } catch (ClassNotFoundException e) {
            absent = true; // Meteor is not installed
        } catch (Throwable e) {
            if (!logged) { logged = true; LOG.error("Meteor bridge failed", e); }
        }
    }

    private static boolean register(VibeClient vc, MinecraftClient mc) throws Exception {
        Class<?> reg = Class.forName(PKG + "systems.modules.Modules");
        Class<?> moduleClass = Class.forName(PKG + "systems.modules.Module");
        Collection<?> all;
        try {
            Object modules = reg.getMethod("get").invoke(null);
            if (modules == null) return false;
            all = (Collection<?>) reg.getMethod("getAll").invoke(modules);
        } catch (InvocationTargetException e) {
            return false; // Meteor has not finished starting yet; try again next tick
        }
        if (all.isEmpty()) return false;
        isActive = moduleClass.getMethod("isActive");
        toggle = moduleClass.getMethod("toggle");

        List<Object> sorted = new ArrayList<>(all);
        sorted.sort(Comparator.comparing(m -> String.valueOf(field(m, "title")).toLowerCase(Locale.ROOT)));
        for (Object m : sorted) {
            String name = String.valueOf(field(m, "name"));
            String title = String.valueOf(field(m, "title"));
            Object d = field(m, "description");
            Object cat = field(m, "category");
            String catName = cat == null ? "Misc" : String.valueOf(field(cat, "name"));
            String base = "meteor." + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
            String id = base;
            for (int n = 2; MINE.containsKey(id); n++) id = base + "_" + n;
            Module vm = new Module(id, Module.Category.METEOR, title, d == null ? "" : String.valueOf(d), 0, 0, false, -1, false, List.of(), null);
            vc.modules.register(vm);
            MINE.put(id, vm);
            METEOR.put(id, m);
            CATEGORY.put(id, catName);
            if (cat != null && field(cat, "icon") instanceof ItemStack s && !s.isEmpty()) ICON.put(id, s.getItem());
            if (!CATEGORIES.contains(catName)) CATEGORIES.add(catName);
        }
        CATEGORIES.subList(1, CATEGORIES.size()).sort(Comparator.comparingInt((String s) -> ORDER.contains(s) ? ORDER.indexOf(s) : 99).thenComparing(s -> s));
        registered = true;
        freeRightShift(mc);
        LOG.info("Meteor bridge: {} modules available in the VIBEHACK menu", MINE.size());
        return true;
    }

    /** Meteor opens its own menu with Right Shift by default. VIBEHACK's menu lists every Meteor module, so give the key back. */
    private static void freeRightShift(MinecraftClient mc) {
        try {
            KeyBinding open = (KeyBinding) Class.forName(PKG + "utils.misc.input.KeyBinds").getField("OPEN_GUI").get(null);
            if (open.getDefaultKey().getCode() == GLFW.GLFW_KEY_RIGHT_SHIFT && open.matchesKey(GLFW.GLFW_KEY_RIGHT_SHIFT, 0)) {
                open.setBoundKey(InputUtil.UNKNOWN_KEY);
                KeyBinding.updateKeysByCode();
                mc.options.write();
            }
        } catch (Throwable e) {
            LOG.warn("Could not free Right Shift from Meteor's menu", e);
        }
    }

    private static void sync(VibeClient vc) throws Exception {
        for (var e : MINE.entrySet()) {
            String id = e.getKey();
            Object meteor = METEOR.get(id);
            FeatureConfig c = vc.config.get(e.getValue());
            boolean actual = (boolean) isActive.invoke(meteor);
            Boolean last = SEEN.get(id);
            if (last == null) c.enabled = actual;                                   // first look: believe Meteor
            else if (c.enabled != last) { if (c.enabled != actual) toggle.invoke(meteor); } // changed in VIBEHACK
            else if (actual != c.enabled) c.enabled = actual;                        // changed in Meteor
            SEEN.put(id, c.enabled);
        }
    }

    /** One editable setting of a Meteor module, ready to draw: label, current value text, and what the < and > buttons do. */
    record Row(String title, String value, Runnable down, Runnable up) {}

    /** Meteor module settings the VIBEHACK menu can edit itself (on/off, numbers, choices). Others stay in Meteor's own screen. */
    static List<Row> rows(String id) {
        List<Row> out = new ArrayList<>();
        Object m = METEOR.get(id);
        if (m == null) return out;
        try {
            Class<?> settingClass = Class.forName(PKG + "settings.Setting");
            java.lang.reflect.Method set = settingClass.getMethod("set", Object.class);
            java.lang.reflect.Method get = settingClass.getMethod("get");
            java.lang.reflect.Method visible = settingClass.getMethod("isVisible");
            Object settings = field(m, "settings");
            for (Object group : (List<?>) field(settings, "groups")) {
                for (Object st : (Iterable<?>) group) {
                    if (!(boolean) visible.invoke(st)) continue;
                    Object v = get.invoke(st);
                    String title = String.valueOf(field(st, "title"));
                    if (v instanceof Boolean b) {
                        Runnable flip = () -> put(set, st, !(Boolean) value(get, st));
                        out.add(new Row(title, b ? "On" : "Off", flip, flip));
                    } else if (v instanceof Integer i) {
                        int lo = (int) field(st, "min"), hi = (int) field(st, "max");
                        int sMin = (int) field(st, "sliderMin"), sMax = (int) field(st, "sliderMax");
                        int step = Math.max(1, (sMax - sMin) / 20);
                        out.add(new Row(title, String.valueOf(i),
                                () -> put(set, st, Math.max(lo, (Integer) value(get, st) - step)),
                                () -> put(set, st, Math.min(hi, (Integer) value(get, st) + step))));
                    } else if (v instanceof Double d) {
                        double lo = (double) field(st, "min"), hi = (double) field(st, "max");
                        double sMin = (double) field(st, "sliderMin"), sMax = (double) field(st, "sliderMax");
                        double step = Math.max(0.01, Math.round((sMax - sMin) / 20 * 100) / 100.0);
                        out.add(new Row(title, String.format(Locale.ROOT, "%.2f", d),
                                () -> put(set, st, Math.max(lo, (Double) value(get, st) - step)),
                                () -> put(set, st, Math.min(hi, (Double) value(get, st) + step))));
                    } else if (v instanceof Enum<?> e) {
                        Object[] all = e.getDeclaringClass().getEnumConstants();
                        out.add(new Row(title, String.valueOf(e),
                                () -> put(set, st, all[(((Enum<?>) value(get, st)).ordinal() + all.length - 1) % all.length]),
                                () -> put(set, st, all[(((Enum<?>) value(get, st)).ordinal() + 1) % all.length])));
                    }
                }
            }
        } catch (Throwable e) {
            if (!logged) { logged = true; LOG.error("Could not read Meteor settings for " + id, e); }
        }
        return out;
    }

    private static Object value(java.lang.reflect.Method get, Object setting) {
        try { return get.invoke(setting); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static void put(java.lang.reflect.Method set, Object setting, Object value) {
        try { set.invoke(setting, value); } catch (ReflectiveOperationException e) { LOG.warn("Could not change a Meteor setting", e); }
    }

    static void openSettings(MinecraftClient mc, String id) {
        Object m = METEOR.get(id);
        if (m == null) return;
        try {
            Object theme = Class.forName(PKG + "gui.GuiThemes").getMethod("get").invoke(null);
            Object screen = theme.getClass().getMethod("moduleScreen", Class.forName(PKG + "systems.modules.Module")).invoke(theme, m);
            mc.setScreen((Screen) screen);
        } catch (Throwable e) {
            LOG.error("Could not open Meteor's settings screen", e);
        }
    }

    private static Object field(Object o, String name) {
        try { return o.getClass().getField(name).get(o); } catch (ReflectiveOperationException e) { return null; }
    }
}
