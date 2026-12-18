package dev.vibe.client.fabric;

import dev.vibe.client.core.FeatureRegistry;
import dev.vibe.client.fabric.Module.Category;
import dev.vibe.client.fabric.Module.Option;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

final class Modules {
    private static final Clicks LEFT = new Clicks(), RIGHT = new Clicks();

    static void sample(MinecraftClient mc) {
        long window = mc.getWindow().getHandle();
        boolean playing = mc.currentScreen == null;
        LEFT.update(playing && GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS);
        RIGHT.update(playing && GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS);
    }

    // IDs from 0.4 are unchanged so existing users keep their settings.
    static void registerAll(FeatureRegistry<Module> r) {
        hud(r, "hud.fps", Category.HUD, "FPS", "Frames per second", 0.01, 0.01, true, mc -> mc.getCurrentFps() + " FPS");
        hud(r, "hud.coords", Category.HUD, "Coordinates", "Your XYZ position", 0.01, 0.05, true, mc ->
                "XYZ " + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ());
        hud(r, "hud.clock", Category.HUD, "Clock", "Your local time", 0.01, 0.09, true, mc ->
                LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a")));
        hud(r, "hud.memory", Category.HUD, "Memory", "RAM Minecraft is using", 0.01, 0.13, true, mc -> {
            Runtime rt = Runtime.getRuntime();
            return "RAM " + ((rt.totalMemory() - rt.freeMemory()) >> 20) + " / " + (rt.maxMemory() >> 20) + " MB";
        });
        hud(r, "hud.direction", Category.HUD, "Direction", "Which way you are facing", 0.01, 0.17, false, mc ->
                "Facing " + mc.player.getHorizontalFacing().asString());
        hud(r, "survival.biome", Category.HUD, "Biome", "The biome you are standing in", 0.01, 0.21, false, mc ->
                mc.world.getBiome(mc.player.getBlockPos()).getKey()
                        .map(k -> Text.translatable(k.getValue().toTranslationKey("biome")).getString()).orElse("Unknown biome"));
        hud(r, "survival.day", Category.HUD, "Day counter", "Days passed in this world", 0.01, 0.25, false, mc ->
                "Day " + (mc.world.getTimeOfDay() / 24000 + 1));
        hud(r, "survival.speed", Category.HUD, "Speed", "Your speed in blocks per second", 0.01, 0.29, false, mc -> {
            double dx = mc.player.getX() - mc.player.prevX, dz = mc.player.getZ() - mc.player.prevZ;
            return String.format(Locale.ROOT, "%.1f b/s", Math.sqrt(dx * dx + dz * dz) * 20);
        });

        hud(r, "pvp.cps", Category.PVP, "CPS", "Left and right clicks per second", 0.01, 0.35, false, mc ->
                LEFT.count() + " | " + RIGHT.count() + " CPS");
        hud(r, "pvp.keys", Category.PVP, "Keystrokes", "Shows which movement keys are held", 0.01, 0.39, false, mc ->
                key(mc.options.forwardKey.isPressed(), "W") + key(mc.options.leftKey.isPressed(), "A")
                + key(mc.options.backKey.isPressed(), "S") + key(mc.options.rightKey.isPressed(), "D")
                + key(mc.options.jumpKey.isPressed(), "SPACE"));
        hud(r, "pvp.armor", Category.PVP, "Armor", "Durability of each armor piece", 0.01, 0.43, false, mc -> {
            StringBuilder s = new StringBuilder("Armor");
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack i = mc.player.getEquippedStack(slot);
                s.append(' ').append(i.isDamageable() ? (100 * (i.getMaxDamage() - i.getDamage()) / i.getMaxDamage()) + "%" : "-");
            }
            return s.toString();
        });
        hud(r, "pvp.potions", Category.PVP, "Potions", "Active effects and time left", 0.01, 0.47, false, mc -> {
            StringBuilder s = new StringBuilder();
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                if (!s.isEmpty()) s.append(", ");
                s.append(Text.translatable(e.getTranslationKey()).getString()).append(' ');
                int sec = e.getDuration() / 20;
                s.append(e.isInfinite() ? "∞" : String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60));
            }
            return s.toString();
        });
        hud(r, "survival.tool", Category.PVP, "Item durability", "Durability of the item in your hand", 0.01, 0.51, false, mc -> {
            ItemStack i = mc.player.getMainHandStack();
            return i.isDamageable() ? (i.getMaxDamage() - i.getDamage()) + " / " + i.getMaxDamage() : "";
        });

        add(r, "visual.zoom", Category.VISUAL, "Zoom", "Hold the key to zoom in", 0, 0, true, GLFW.GLFW_KEY_C, true,
                List.of(new Option("factor", "Zoom amount", 2, 10, 1, 4)), null);
        add(r, "visual.crosshair", Category.VISUAL, "Crosshair dot", "Adds a colored dot to your crosshair", 0, 0, false, -1, false,
                List.of(new Option("size", "Dot size", 1, 6, 1, 2)), null);

        add(r, "visual.blood", Category.VISUAL, "Blood", "Red particles when something you hit takes damage", 0, 0, false, -1, false,
                List.of(new Option("amount", "Amount", 5, 60, 5, 20)), null);
        add(r, "visual.killfx", Category.VISUAL, "Kill effects", "20 effects that play when you kill something", 0, 0, false, -1, false,
                List.of(Option.choice("style", "Style", Fx.KILLS)), null);

        hud(r, "hud.server", Category.MULTIPLAYER, "Server address", "The server you are connected to", 0.01, 0.57, false, mc ->
                mc.getCurrentServerEntry() == null ? "Singleplayer" : mc.getCurrentServerEntry().address);
        hud(r, "pvp.ping", Category.MULTIPLAYER, "Ping", "Your latency to the server", 0.01, 0.61, false, mc -> {
            PlayerListEntry e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            return (e == null ? 0 : e.getLatency()) + " ms";
        });
        hud(r, "multiplayer.players", Category.MULTIPLAYER, "Player count", "How many players are online", 0.01, 0.65, false, mc ->
                mc.getNetworkHandler() == null ? "" : mc.getNetworkHandler().getPlayerList().size() + " online");

        add(r, "chat.mention", Category.CHAT, "Mention alert", "Plays a ding when someone says your name in chat", 0, 0, false, -1, false,
                List.of(new Option("pitch", "Ding pitch", 0.5, 2, 0.25, 1)), null);
        add(r, "chat.counter", Category.CHAT, "Unread counter", "Counts chat messages since you last opened chat", 0.01, 0.71, false, -1, false,
                List.of(), mc -> ChatState.unread + " new messages");

        add(r, "custom.theme", Category.CUSTOM, "Menu theme", "Color of this menu and the aura around it", 0, 0, true, -1, false,
                List.of(Option.choice("theme", "Color", List.of("Violet", "Magenta", "Blue", "Green", "Red")),
                        new Option("aura", "Menu aura", 0, 10, 1, 6), new Option("speed", "Aura speed", 0, 5, 1, 2),
                        Option.choice("anims", "Menu animations", List.of("On", "Off"))), null);
        add(r, "custom.style", Category.CUSTOM, "HUD style", "50 looks for your HUD elements", 0, 0, false, -1, false,
                List.of(Option.choice("style", "Style", Styles.names())), null);
        add(r, "visual.sky", Category.VISUAL, "Animated sky", "20 animated skies with ambient particles", 0, 0, false, -1, false,
                List.of(Option.choice("sky", "Sky", Sky.NAMES), new Option("speed", "Speed", 1, 5, 1, 1), new Option("particles", "Particles", 0, 1, 1, 1)), null);
        add(r, "cosmetic.main", Category.COSMETIC, "Cosmetic", "40 free cosmetics. Press F5 to see them on you", 0, 0, false, -1, false,
                List.of(Option.choice("id", "Cosmetic", Fx.cosmetics()), new Option("firstperson", "In 1st person", 0, 1, 1, 0)), null);
        add(r, "cosmetic.second", Category.COSMETIC, "Second cosmetic", "Wear two at once", 0, 0, false, -1, false,
                List.of(Option.choice("id", "Cosmetic", Fx.cosmetics()), new Option("firstperson", "In 1st person", 0, 1, 1, 0)), null);
        add(r, "cosmetic.aura", Category.COSMETIC, "Aura", "A particle aura around you, your way", 0, 0, false, -1, false,
                List.of(Option.choice("type", "Type", Fx.AURAS), new Option("density", "Density", 1, 10, 1, 3), new Option("radius", "Radius", 0.5, 3, 0.25, 1)), null);

        String[][] extra = {{"hud.health","Health"},{"hud.food","Food warning"},{"hud.xp","XP level"},{"hud.held","Held item"},{"hud.count","Item counter"},
                {"hud.slots","Free slots"},{"hud.light","Light level"},{"hud.target","Target info"},{"hud.death","Death coordinates"},{"hud.time","World time"},
                {"hud.dimension","Dimension"},{"hud.yaw","Yaw and pitch"},{"hud.session","Session timer"},{"hud.date","Date"}};
        String[] about = {"Your health in hearts", "Warns you when hunger is low", "Your experience level", "Name of the item in your hand", "How many of your held item you have",
                "Empty inventory slots", "Light level where you stand", "Health of the mob or player you look at", "Where you last died", "In-game time of day",
                "Which dimension you are in", "Exact view angles", "How long you have been playing", "Today's date"};
        for (int i = 0; i < extra.length; i++) {
            String id = extra[i][0];
            hud(r, id, Category.HUD, extra[i][1], about[i], 0.72, 0.08 + i * 0.045, false, mc -> extra(id, mc));
        }
        hud(r, "hud.fpsgraph", Category.HUD, "FPS graph", "A live graph of your FPS", 0.4, 0.02, false, mc -> "FPS graph");
        hud(r, "pvp.preview", Category.PVP, "Armor preview", "Shows the armor you are wearing", 0.4, 0.2, false, mc -> "Armor");
        hud(r, "hud.arraylist", Category.HUD, "Active modules", "Lists every module that is switched on", 0.22, 0.02, true, mc ->
                "ACTIVE (" + Extras.active.size() + ")");
        hud(r, "hud.blocks", Category.HUD, "Block history", "The last few blocks you looked at", 0.3, 0.75, false, mc ->
                Extras.blocks.isEmpty() ? "No blocks yet" : String.join("  |  ", Extras.blocks));
        add(r, "visual.crosshairstudio", Category.VISUAL, "Crosshair Studio", "Draw your own crosshair: shape, size, gap, color", 0, 0, false, -1, false,
                List.of(Option.choice("shape", "Shape", Extras.CROSSHAIRS), new Option("size", "Size", 3, 20, 1, 7), new Option("gap", "Gap", 0, 10, 1, 3)), null);
        add(r, "perf.distance", Category.CUSTOM, "Dynamic render distance", "Lowers render distance when FPS drops, raises it back after", 0, 0, false, -1, false,
                List.of(new Option("target", "Target FPS", 30, 240, 10, 60), new Option("min", "Lowest", 2, 16, 1, 6)), null);
        add(r, "qol.autotool", Category.CUSTOM, "Auto Tool", "Picks your best tool while mining. Singleplayer only", 0, 0, false, -1, false,
                List.of(), null);
        List<String> onOff = List.of("On", "Off");
        add(r, BaritoneModule.ID, Category.BARITONE, "Baritone", "Pathfinding. Turn on, then type /vh goto <x> <y> <z>. /vh stop to stop", 0, 0, false, -1, false,
                List.of(Option.choice("break", "Break blocks", onOff), Option.choice("place", "Place blocks", onOff),
                        Option.choice("sprint", "Sprint", onOff), Option.choice("parkour", "Parkour", List.of("Off", "On"))), null);
        add(r, "custom.watermark", Category.CUSTOM, "Watermark", "Shows the VIBEHACK name on screen", 0.82, 0.01, false, -1, false,
                List.of(), mc -> "VIBEHACK");
    }

    private static final long START = System.currentTimeMillis();
    private static String death = "No deaths yet";

    static void trackDeath(MinecraftClient mc) {
        if (mc.player != null && mc.player.getHealth() <= 0)
            death = "Died at " + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ();
    }

    private static String extra(String id, MinecraftClient mc) {
        var p = mc.player;
        return switch (id) {
            case "hud.health" -> String.format(Locale.ROOT, "%.1f hearts", p.getHealth() / 2);
            case "hud.food" -> p.getHungerManager().getFoodLevel() <= 6 ? "\u00a7cLow food! Eat something" : "Food " + p.getHungerManager().getFoodLevel() + "/20";
            case "hud.xp" -> "Level " + p.experienceLevel;
            case "hud.held" -> p.getMainHandStack().isEmpty() ? "Empty hand" : p.getMainHandStack().getName().getString();
            case "hud.count" -> {
                ItemStack held = p.getMainHandStack();
                int n = 0;
                if (!held.isEmpty()) for (int i = 0; i < 36; i++) if (p.getInventory().getStack(i).getItem() == held.getItem()) n += p.getInventory().getStack(i).getCount();
                yield n + " in inventory";
            }
            case "hud.slots" -> {
                int n = 0;
                for (int i = 0; i < 36; i++) if (p.getInventory().getStack(i).isEmpty()) n++;
                yield n + " free slots";
            }
            case "hud.light" -> "Light " + mc.world.getLightLevel(p.getBlockPos());
            case "hud.target" -> mc.targetedEntity instanceof net.minecraft.entity.LivingEntity t
                    ? t.getName().getString() + String.format(Locale.ROOT, "  %.1f HP", t.getHealth()) : "No target";
            case "hud.death" -> death;
            case "hud.time" -> {
                long t = (mc.world.getTimeOfDay() + 6000) % 24000;
                yield String.format(Locale.ROOT, "World %02d:%02d", t / 1000, t % 1000 * 60 / 1000);
            }
            case "hud.dimension" -> mc.world.getRegistryKey().getValue().getPath();
            case "hud.yaw" -> String.format(Locale.ROOT, "Yaw %.1f  Pitch %.1f", p.getYaw(), p.getPitch());
            case "hud.session" -> {
                long s = (System.currentTimeMillis() - START) / 1000;
                yield String.format(Locale.ROOT, "Playing %d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
            }
            default -> java.time.LocalDate.now().toString();
        };
    }

    private static void hud(FeatureRegistry<Module> r, String id, Category cat, String name, String desc,
                            double x, double y, boolean on, Function<MinecraftClient, String> text) {
        add(r, id, cat, name, desc, x, y, on, -1, false, List.of(), text);
    }

    private static void add(FeatureRegistry<Module> r, String id, Category cat, String name, String desc,
                            double x, double y, boolean on, int key, boolean hold, List<Option> options,
                            Function<MinecraftClient, String> text) {
        r.register(new Module(id, cat, name, desc, x, y, on, key, hold, options,
                text == null ? null : mc -> mc.player == null || mc.world == null ? "" : text.apply(mc)));
    }

    private static String key(boolean down, String label) {
        return (down ? "§d" : "§7") + label + "§r ";
    }

    private static final class Clicks {
        private final ArrayDeque<Long> times = new ArrayDeque<>();
        private boolean was;
        void update(boolean down) {
            if (down && !was) times.add(System.currentTimeMillis());
            was = down;
            count();
        }
        int count() {
            long cutoff = System.currentTimeMillis() - 1000;
            while (!times.isEmpty() && times.peekFirst() < cutoff) times.removeFirst();
            return times.size();
        }
    }
}
