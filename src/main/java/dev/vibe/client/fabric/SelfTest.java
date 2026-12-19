package dev.vibe.client.fabric;

import dev.vibe.client.core.ConfigManager;
import dev.vibe.client.core.FeatureConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** In-game test run by CI with -Dvibeclient.selftest=true. Does nothing in normal play. */
final class SelfTest {
    private final VibeClient vc;
    private final List<Runnable> steps = new ArrayList<>();
    private int ticks, step, wait = 100, failures;
    private boolean started, built;
    private ModMenuScreen menu;

    private SelfTest(VibeClient vc) { this.vc = vc; }

    static void install(VibeClient vc) {
        SelfTest t = new SelfTest(vc);
        ClientTickEvents.END_CLIENT_TICK.register(t::tick);
    }

    private void check(boolean ok, String name) {
        if (!ok) failures++;
        System.out.println("[SELFTEST] " + (ok ? "PASS " : "FAIL ") + name);
    }

    private void tick(MinecraftClient mc) {
        if (++ticks > 20 * 1500) { System.out.println("[SELFTEST] FAIL timed out at step " + step); Runtime.getRuntime().halt(3); }
        if (mc.getOverlay() != null) return;
        if (!started) {
            if (--wait > 0) return;
            started = true;
            System.out.println("[SELFTEST] creating world");
            mc.createIntegratedServerLoader().createAndStart("vibetest",
                    new LevelInfo("vibetest", GameMode.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), DataConfiguration.SAFE_MODE),
                    new GeneratorOptions(1L, false, false), WorldPresets::createDemoOptions, mc.currentScreen);
            wait = 200;
            return;
        }
        if (mc.player == null || mc.world == null) return;
        if (--wait > 0) return;
        if (!built) { built = true; build(mc); }
        if (step < steps.size()) {
            wait = 15;
            try { steps.get(step).run(); } catch (Throwable e) { e.printStackTrace(); check(false, "step " + step + " threw " + e); }
            step++;
        } else {
            System.out.println("[SELFTEST] DONE failures=" + failures);
            Runtime.getRuntime().halt(failures == 0 ? 0 : 1);
        }
    }

    private void shot(MinecraftClient mc, String name) {
        ScreenshotRecorder.saveScreenshot(FabricLoader.getInstance().getGameDir().toFile(), name + ".png", mc.getFramebuffer(), t -> {});
    }

    private void click(String id) {
        int[] p = menu.centerOf(id);
        check(p != null && menu.mouseClicked(p[0], p[1], 0), "click " + id);
    }

    private void command(MinecraftClient mc, String cmd) {
        var server = mc.getServer();
        server.execute(() -> {
            try { server.getCommandManager().getDispatcher().execute(cmd, server.getCommandSource()); }
            catch (Exception e) { e.printStackTrace(); }
        });
    }

    private net.minecraft.entity.passive.PigEntity pig(MinecraftClient mc) {
        for (var e : mc.world.getEntities())
            if (e instanceof net.minecraft.entity.passive.PigEntity p && p.isAlive() && p.squaredDistanceTo(mc.player) < 9) return p;
        return null;
    }

    private FeatureConfig cfg(String id) { return vc.config.get(vc.find(id)); }

    private final double[] start = new double[3];
    private int meteorOn, meteorSelfOff;
    private final List<String> meteorFailed = new ArrayList<>();
    /** Modules that would end the session (disconnect) or are meaningless to switch on in singleplayer. */
    private static final java.util.Set<String> METEOR_SKIP = java.util.Set.of("auto-log", "auto-reconnect", "panic");

    /**
     * Switches every Meteor module on in a live world, waits, switches it off, and records what happened.
     * Meteor is reached by reflection so VIBEHACK has no compile-time dependency on it.
     * A module counts as passing if enabling and disabling it throws nothing; a hard crash fails the whole run.
     */
    private void meteor(MinecraftClient mc) {
        List<Object> mods = new ArrayList<>();
        steps.add(() -> {
            try {
                Class<?> reg = Class.forName("meteordevelopment.meteorclient.systems.modules.Modules");
                Object modules = reg.getMethod("get").invoke(null);
                for (Object m : (Iterable<?>) reg.getMethod("getAll").invoke(modules)) mods.add(m);
            } catch (Throwable e) { e.printStackTrace(); }
            check(mods.size() >= 100, "Meteor is loaded with its module list: " + mods.size() + " modules");
            mc.player.getAbilities().flying = false;
            mc.setScreen(null);
        });
        steps.add(() -> {
            for (Object m : new ArrayList<>(mods)) {
                String name = String.valueOf(field(m, "name"));
                if (METEOR_SKIP.contains(name)) { System.out.println("[SELFTEST] METEOR skip " + name); mods.remove(m); }
            }
        });
        // One step per module; the runner already waits between steps, which is the time each module runs.
        for (int i = 0; i < 230; i++) {
            final int idx = i;
            steps.add(() -> {
                if (idx >= mods.size()) return;
                Object m = mods.get(idx);
                String name = String.valueOf(field(m, "name"));
                try {
                    if (call(m, "isActive")) call(m, "toggle");
                    call(m, "toggle");
                    boolean on = call(m, "isActive");
                    if (on) meteorOn++; else meteorSelfOff++;
                    System.out.println("[SELFTEST] METEOR " + name + " enabled=" + on);
                    if (call(m, "isActive")) call(m, "toggle");
                } catch (Throwable e) {
                    Throwable c = e.getCause() != null ? e.getCause() : e;
                    meteorFailed.add(name + ": " + c);
                    System.out.println("[SELFTEST] METEOR " + name + " THREW " + c);
                    try { if (call(m, "isActive")) call(m, "toggle"); } catch (Throwable ignored) {}
                }
            });
        }
        steps.add(() -> {
            System.out.println("[SELFTEST] METEOR summary: tested=" + (meteorOn + meteorSelfOff + meteorFailed.size()) + " stayedOn=" + meteorOn
                    + " switchedThemselvesOff=" + meteorSelfOff + " threw=" + meteorFailed.size());
            for (String f : meteorFailed) System.out.println("[SELFTEST] METEOR failure: " + f);
            check(meteorFailed.isEmpty(), "no Meteor module threw when switched on and off (" + meteorFailed.size() + " did)");
        });
        steps.add(() -> {
            String r = Diagnostics.report(vc, mc);
            System.out.println("[SELFTEST] DIAG\n" + r);
            check(r.contains("VIBEHACK:") && r.contains("Minecraft:") && r.contains("Meteor bridge:") && r.contains("Mods:"), "diagnostics report is built");
        });
        steps.add(() -> {
            var rows = MeteorBridge.rows("meteor.fullbright");
            System.out.println("[SELFTEST] meteor fullbright settings in the menu: " + rows.size());
            check(!rows.isEmpty(), "Meteor module settings can be edited in the VIBEHACK menu");
            int changed = 0;
            for (int i = 0; i < rows.size(); i++) {
                String before = rows.get(i).value();
                rows.get(i).up().run();
                var after = MeteorBridge.rows("meteor.fullbright");
                if (i < after.size() && !after.get(i).value().equals(before)) changed++;
                MeteorBridge.rows("meteor.fullbright").get(i).down().run();
            }
            check(changed > 0, "pressing > on a Meteor setting changes it (" + changed + " of " + rows.size() + ")");
        });
        steps.add(() -> mc.setScreen(new HackerTitleScreen()));
        for (int i = 0; i < 10; i++) steps.add(() -> {});
        steps.add(() -> {
            shot(mc, "05-hack-title");
            check(mc.currentScreen instanceof HackerTitleScreen ts && ts.children().size() == 4, "hacker title screen shows its four buttons");
            mc.setScreen(new net.minecraft.client.gui.screen.ProgressScreen(true));
        });
        for (int i = 0; i < 30; i++) steps.add(() -> {});
        steps.add(() -> {
            shot(mc, "06-hack-loading");
            check(HackerFx.loadingScreens().size() >= 2, "hacker loading overlay covers " + HackerFx.loadingScreens().size() + " loading screens");
            check(HackerFx.overlaysDrawn > 0, "hacker loading overlay was drawn");
            System.out.println("[SELFTEST] hacker overlay frames per screen: " + HackerFx.DRAWN);
            mc.setScreen(null);
        });
        steps.add(() -> {
            var studio = new HudStudioScreen(vc.modules, vc.config);
            mc.setScreen(studio);
            var m = vc.modules.all().stream().filter(x -> x.id().equals("hud.arraylist")).findFirst().orElseThrow();
            studio.selected = m;
            double x0 = vc.config.get(m).x;
            studio.keyPressed(GLFW.GLFW_KEY_RIGHT, 0, GLFW.GLFW_MOD_SHIFT);
            double x1 = vc.config.get(m).x;
            studio.keyPressed(GLFW.GLFW_KEY_LEFT, 0, GLFW.GLFW_MOD_SHIFT);
            check(x1 > x0, "HUD Studio arrow keys nudge the selected element (" + x0 + " -> " + x1 + ")");
            check(Math.abs(vc.config.get(m).x - x0) < 0.02, "HUD Studio nudge left undoes the nudge right");
        });
        for (int i = 0; i < 8; i++) steps.add(() -> {});
        steps.add(() -> { shot(mc, "07-hud-studio-purple"); mc.setScreen(null); });
        steps.add(() -> { HackerFx.forceMenuBackground = true; mc.setScreen(new net.minecraft.client.gui.screen.world.SelectWorldScreen(new HackerTitleScreen())); });
        for (int i = 0; i < 12; i++) steps.add(() -> {});
        steps.add(() -> { shot(mc, "08-menu-background"); HackerFx.forceMenuBackground = false; mc.setScreen(null); });
        // The VIBEHACK menu must really drive Meteor, and Right Shift must belong to VIBEHACK.
        steps.add(() -> {
            long n = vc.modules.all().stream().filter(m -> m.id().startsWith("meteor.")).count();
            check(n >= 100, "Meteor modules appear in the VIBEHACK menu: " + n);
            try {
                var open = (net.minecraft.client.option.KeyBinding) Class.forName("meteordevelopment.meteorclient.utils.misc.input.KeyBinds").getField("OPEN_GUI").get(null);
                check(open.isUnbound(), "Meteor's own menu key is unbound, so Right Shift belongs to VIBEHACK");
            } catch (Exception e) { check(false, "meteor menu key: " + e); }
            net.minecraft.client.option.KeyBinding mine = null;
            for (var k : mc.options.allKeys) if (k.getTranslationKey().equals("Open VIBEHACK mod menu")) mine = k;
            check(mine != null && mine.getDefaultKey().getCode() == GLFW.GLFW_KEY_RIGHT_SHIFT, "VIBEHACK menu opens with Right Shift");
            cfg("meteor.fullbright").enabled = true;
        });
        steps.add(() -> {
            check(meteorActive("fullbright"), "switching Fullbright on in the VIBEHACK menu turns it on in Meteor");
            cfg("meteor.fullbright").enabled = false;
        });
        steps.add(() -> check(!meteorActive("fullbright"), "switching Fullbright off in the VIBEHACK menu turns it off in Meteor"));
        steps.add(() -> {
            try {
                var reg = Class.forName("meteordevelopment.meteorclient.systems.modules.Modules");
                Object modules = reg.getMethod("get").invoke(null);
                for (Object m : (Iterable<?>) reg.getMethod("getAll").invoke(modules))
                    if ("sprint".equals(field(m, "name")) && !call(m, "isActive")) call(m, "toggle");
            } catch (Throwable e) { check(false, "toggle sprint inside Meteor: " + e); }
        });
        steps.add(() -> check(cfg("meteor.sprint").enabled, "switching a module on inside Meteor updates the VIBEHACK card"));
        steps.add(() -> {
            cfg("hud.fps").enabled = true;
            cfg("hud.arraylist").enabled = true;
            cfg("meteor.fullbright").enabled = true;
        });
        steps.add(() -> shot(mc, "03-hud-active"));
        steps.add(() -> {
            vc.config.get(vc.find("hud.fps")).enabled = false;
            cfg("hud.arraylist").enabled = false;
            cfg("meteor.fullbright").enabled = false;
            cfg("meteor.sprint").enabled = false;
            ModMenuScreen s = new ModMenuScreen(vc.modules, vc.config);
            s.tab = "Meteor";
            mc.setScreen(s);
        });
        steps.add(() -> shot(mc, "04-meteor-tab"));
        steps.add(() -> mc.setScreen(null));
    }

    private static boolean meteorActive(String name) {
        try {
            var reg = Class.forName("meteordevelopment.meteorclient.systems.modules.Modules");
            Object modules = reg.getMethod("get").invoke(null);
            for (Object m : (Iterable<?>) reg.getMethod("getAll").invoke(modules))
                if (name.equals(field(m, "name"))) return call(m, "isActive");
        } catch (Throwable e) { e.printStackTrace(); }
        return false;
    }

    private static Object field(Object o, String name) {
        try { var f = o.getClass().getField(name); return f.get(o); } catch (ReflectiveOperationException e) { return "?"; }
    }

    private static boolean call(Object o, String method) throws Throwable {
        try {
            Object r = o.getClass().getMethod(method).invoke(o);
            return r instanceof Boolean b && b;
        } catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
    }


    /** Real Baritone must be installed (CI downloads it): the player has to actually walk to the goal. */
    private void baritone(MinecraftClient mc) {
        final double[] goal = new double[2];
        for (int i = 0; i < 10; i++) steps.add(() -> { mc.player.getAbilities().flying = false; });
        steps.add(() -> {
            System.out.println("[SELFTEST] baritone start: onGround=" + mc.player.isOnGround() + " pos=" + mc.player.getBlockPos().toShortString());
            check(BaritoneModule.bridge.available(), "real Baritone is loaded");
            cfg(BaritoneModule.ID).enabled = true;
            mc.setScreen(null);
            mc.player.getAbilities().flying = false;
            start[0] = Math.floor(mc.player.getX()) + 0.5;
            start[1] = mc.player.getBlockY();
            start[2] = Math.floor(mc.player.getZ()) + 0.5;
            // The test world is random: pick a goal that is really standable (air at feet and head, solid below).
            goal[0] = start[0] + 6; goal[1] = start[2];
            boolean found = false;
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            outer:
            for (int dist : new int[]{6, 5, 4}) for (int[] dir : dirs) {
                var feet = new net.minecraft.util.math.BlockPos((int) Math.floor(start[0]) + dir[0] * dist, (int) start[1], (int) Math.floor(start[2]) + dir[1] * dist);
                if (mc.world.getBlockState(feet).getCollisionShape(mc.world, feet).isEmpty()
                        && mc.world.getBlockState(feet.up()).getCollisionShape(mc.world, feet.up()).isEmpty()
                        && !mc.world.getBlockState(feet.down()).getCollisionShape(mc.world, feet.down()).isEmpty()
                        && mc.world.getFluidState(feet).isEmpty() && mc.world.getFluidState(feet.down()).isEmpty()) {
                    goal[0] = feet.getX() + 0.5; goal[1] = feet.getZ() + 0.5; found = true; break outer;
                }
            }
            System.out.println("[SELFTEST] baritone goal " + goal[0] + ", " + goal[1] + " standable=" + found);
            var r = BaritoneModule.bridge.execute("goto " + (int) Math.floor(goal[0]) + " " + (int) start[1] + " " + (int) Math.floor(goal[1]));
            check(r == dev.vibe.client.core.BaritoneBridge.Result.OK, "baritone accepts goto: " + r + " " + BaritoneModule.bridge.lastError());
        });
        for (int i = 0; i < 20; i++) steps.add(() -> {});
        steps.add(() -> {
            double d = Math.hypot(mc.player.getX() - goal[0], mc.player.getZ() - goal[1]);
            System.out.println("[SELFTEST] baritone end: onGround=" + mc.player.isOnGround() + " pos=" + mc.player.getBlockPos().toShortString());
            check(d < 2.5, "baritone walked the player to the goal (distance left " + d + ")");
            BaritoneModule.bridge.execute("cancel");
        });
        // The bundled schematic must load with Baritone's own build command (this is what /vh build and #build run).
        // Baritone reports a load failure only in chat, so watch the chat as well as the command result.
        final java.util.List<String> chat = new java.util.ArrayList<>();
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((m, overlay) -> chat.add(m.getString()));
        steps.add(() -> {
            var r = BaritoneModule.bridge.execute("build skullgate-spire-citadel.schem " + (int) start[0] + " " + ((int) start[1] + 30) + " " + ((int) start[2] + 20));
            System.out.println("[SELFTEST] baritone build result: " + r + " " + BaritoneModule.bridge.lastError());
            check(r == dev.vibe.client.core.BaritoneBridge.Result.OK, "Baritone accepts build for the Skullgate Spire Citadel: " + r);
        });
        for (int i = 0; i < 40; i++) steps.add(() -> {});
        steps.add(() -> {
            boolean failed = chat.stream().anyMatch(t -> t.contains("Couldn't load") || t.contains("corrupt") || t.contains("does not exist") || t.contains("not found"));
            System.out.println("[SELFTEST] baritone chat during build: " + chat);
            check(!failed, "Baritone really loaded the Skullgate Spire Citadel schematic (no load error in chat)");
            BaritoneModule.bridge.execute("cancel");
        });
        for (int i = 0; i < 5; i++) steps.add(() -> {});
    }

    private void build(MinecraftClient mc) {
        steps.add(() -> {
            mc.setScreen(null);
            for (Module m : vc.modules.all()) {
                if (m.text() == null) continue;
                String s = m.text().apply(mc);
                check(s != null, m.id() + " renders in a live world -> '" + s + "'");
                vc.config.get(m).enabled = true;
            }
            cfg("visual.crosshair").enabled = true;
        });
        steps.add(() -> shot(mc, "01-all-hud-modules"));
        steps.add(() -> {
            try {
                var fov = mc.gameRenderer.getClass().getDeclaredMethod("getFov", net.minecraft.client.render.Camera.class, float.class, boolean.class);
                fov.setAccessible(true);
                Zoom.set(1);
                double normal = ((Number) fov.invoke(mc.gameRenderer, mc.gameRenderer.getCamera(), 1f, true)).doubleValue();
                Zoom.set(4);
                double zoomed = ((Number) fov.invoke(mc.gameRenderer, mc.gameRenderer.getCamera(), 1f, true)).doubleValue();
                Zoom.set(1);
                check(Math.abs(zoomed - normal / 4) < 0.01, "zoom changes the real camera fov: " + normal + " -> " + zoomed);
            } catch (Exception e) { check(false, "zoom: " + e); }
        });
        steps.add(() -> {
            int before = vc.mentionAlerts;
            cfg("chat.mention").enabled = true;
            vc.onChat("hey " + mc.getSession().getUsername() + " come here");
            check(vc.mentionAlerts == before + 1, "mention alert fires on own name");
            vc.onChat("nothing to see");
            check(vc.mentionAlerts == before + 1, "mention alert stays quiet otherwise");
            check(ChatState.unread >= 2, "unread counter counts messages");
            cfg("chat.mention").enabled = false;
            vc.onChat(mc.getSession().getUsername());
            check(vc.mentionAlerts == before + 1, "disabled mention alert does nothing");
        });
        steps.add(() -> {
            cfg("visual.blood").enabled = true;
            cfg("visual.killfx").enabled = true;
            command(mc, String.format(java.util.Locale.ROOT, "summon minecraft:pig %.2f %.2f %.2f {NoAI:1b,NoGravity:1b,Tags:[\"vibetest\"]}",
                    mc.player.getX() + 1, mc.player.getY(), mc.player.getZ()));
        });
        steps.add(() -> {
            var p = pig(mc);
            check(p != null, "test pig spawned");
            if (p != null) mc.interactionManager.attackEntity(mc.player, p);
        });
        steps.add(() -> {
            check(vc.effects.bloodBursts > 0, "blood appears when a hit lands");
            check(vc.effects.killBursts == 0, "no kill effect while it is alive");
            command(mc, "kill @e[tag=vibetest]");
        });
        steps.add(() -> {
            check(vc.effects.killBursts == 1, "kill effect fires once when it dies");
            cfg("visual.blood").enabled = false;
            cfg("visual.killfx").enabled = false;
        });
        steps.add(() -> {
            long widgets = vc.modules.all().stream().filter(m -> m.text() != null).count();
            check(widgets >= 30, "30+ HUD widgets: " + widgets);
            check(new java.util.HashSet<>(Styles.names()).size() == 50, "50 visual styles");
            check(new java.util.HashSet<>(Fx.cosmetics()).size() == 40, "40 cosmetics");
            check(new java.util.HashSet<>(Fx.KILLS).size() == 20, "20 kill effects");
            check(new java.util.HashSet<>(Sky.NAMES).size() == 20, "20 animated skies");
            int ok = 0;
            for (int i = 0; i < 20; i++) if (Fx.kill(mc, mc.player, i) > 0) ok++;
            check(ok == 20, "all 20 kill effects spawn");
            ok = 0;
            for (int i = 0; i < 40; i++) if (Fx.cosmetic(mc, mc.player, i, 7) > 0) ok++;
            check(ok == 40, "all 40 cosmetics spawn");
            ok = 0;
            for (int i = 0; i < 10; i++) if (Fx.aura(mc, mc.player, i, 3, 1) == 3) ok++;
            check(ok == 10, "all 10 auras spawn");
            ok = 0;
            for (int i = 0; i < 20; i++) if (Sky.particles(mc, i) > 0 && Sky.color(i, 1000) != Sky.color(i, 4700)) ok++;
            check(ok == 20, "all 20 skies animate");
            cfg("visual.sky").enabled = true;
            cfg("custom.style").enabled = true;
            cfg("custom.style").options.put("style", 27.0);
            Sky.hookCalls = 0;
        });
        steps.add(() -> {
            if (Boolean.parseBoolean(System.getProperty("vibeclient.skyhook", "true")))
                check(Sky.hookCalls > 0, "sky color hook runs in the real renderer: " + Sky.hookCalls);
            check(Sky.active == 0, "sky module drives the active sky");
        });
        steps.add(() -> {
            try {
                cfg("hud.fps").scale = 2;
                vc.config.switchTo("PvP");
                cfg("hud.fps").scale = 3;
                vc.config.switchTo("Default");
                check(cfg("hud.fps").scale == 2, "profiles keep settings separate (Default)");
                vc.config.switchTo("PvP");
                check(cfg("hud.fps").scale == 3, "profiles keep settings separate (PvP)");
                vc.config.switchTo("Default");
                cfg("hud.fps").scale = 1;
            } catch (Exception e) { check(false, "profiles: " + e); }
            mc.setScreen(new HudStudioScreen(vc.modules, vc.config));
        });
        steps.add(() -> shot(mc, "02b-hud-studio"));
        steps.add(() -> {
            HudStudioScreen s = (HudStudioScreen) mc.currentScreen;
            Module fps = vc.find("hud.fps");
            cfg("hud.fps").enabled = true;
            int px = (int) (cfg("hud.fps").x * s.width) + 2, py = (int) (cfg("hud.fps").y * s.height) + 2;
            check(s.mouseClicked(px, py, 0) && s.selected != null, "HUD Studio picks up an element");
            s.moveTo(fps, s.width / 2.0, s.height / 2.0);
            check(Math.abs(cfg("hud.fps").x - 0.5) < 0.02 && Math.abs(cfg("hud.fps").y - 0.5) < 0.02, "HUD Studio moves an element");
            s.selected = fps;
            s.mouseClicked(s.width / 2.0 - 124 + 63 + 5, s.height - 20, 0);
            check(cfg("hud.fps").scale == 1.25, "HUD Studio resizes an element");
            cfg("hud.fps").scale = 1; cfg("hud.fps").x = 0.01; cfg("hud.fps").y = 0.01;
            cfg("visual.sky").enabled = false;
            cfg("custom.style").enabled = false;
        });
        steps.add(() -> {
            check(Extras.nextDistance(30, 60, 12, 6, 16) == 11, "render distance drops when FPS is low");
            check(Extras.nextDistance(120, 60, 12, 6, 16) == 13, "render distance recovers when FPS is high");
            check(Extras.nextDistance(30, 60, 6, 6, 16) == 6, "render distance respects the minimum");
            check(!Extras.autoToolAllowed(false), "auto tool is off on servers");
            var inv = mc.player.getInventory();
            var old = inv.getStack(4);
            inv.setStack(4, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_PICKAXE));
            int slot = Extras.bestSlot(mc, net.minecraft.block.Blocks.STONE.getDefaultState());
            check(slot == 4, "auto tool picks the pickaxe for stone: slot " + slot);
            Extras.select(mc, 4);
            check(mc.player.getMainHandStack().getItem() == net.minecraft.item.Items.DIAMOND_PICKAXE, "auto tool switches to that slot");
            Extras.select(mc, 0);
            inv.setStack(4, old);
            Extras.blocks.clear();
            for (String s : new String[]{"Stone", "Dirt", "Stone", "Sand", "Clay", "Gravel"}) Extras.remember(s);
            check(String.join(",", Extras.blocks).equals("Gravel,Clay,Sand,Stone"), "block history keeps the last four, no repeats");
            cfg("visual.crosshairstudio").enabled = true;
        });
        steps.add(() -> {
            check(Extras.CROSSHAIRS.size() == 5, "five crosshair shapes");
            cfg("visual.crosshairstudio").enabled = false;
        });
        if (Boolean.getBoolean("vibehack.baritonetest")) baritone(mc);
        if (Boolean.getBoolean("vibehack.meteortest")) meteor(mc);
        steps.add(() -> {
            for (Module m : vc.modules.all()) if (m.text() != null) vc.config.get(m).enabled = false;
            menu = new ModMenuScreen(vc.modules, vc.config);
            mc.setScreen(menu);
        });
        steps.add(() -> shot(mc, "02-menu-all"));
        for (Module.Category cat : Module.Category.values()) {
            steps.add(() -> click("tab:" + cat.label));
            for (Module m : vc.modules.all()) {
                if (m.category() != cat || cat == Module.Category.METEOR) continue;
                // Search isolates the row, so every module is reachable regardless of scrolling.
                steps.add(() -> { menu.search = m.name(); menu.selected = null; });
                steps.add(() -> {
                    boolean before = cfg(m.id()).enabled;
                    click("toggle:" + m.id());
                    check(cfg(m.id()).enabled != before, m.id() + " toggles from the menu");
                    click("toggle:" + m.id());
                    check(cfg(m.id()).enabled == before, m.id() + " toggles back");
                    click("edit:" + m.id());
                    check(menu.selected == m, m.id() + " opens its settings");
                });
            }
        }
        steps.add(() -> { menu.selected = vc.find("visual.zoom"); });
        steps.add(() -> shot(mc, "03-settings-zoom"));
        steps.add(() -> { click("factor+"); check(vc.find("visual.zoom").option(cfg("visual.zoom"), "factor") == 5, "option stepper changes value"); });
        steps.add(() -> {
            FeatureConfig t = cfg("custom.theme");
            t.options.put("theme", 3.0);
            check(menu.accent() == 0xFF10B981, "theme changes the menu color");
            t.enabled = false;
            check(menu.accent() == 0xFF8B5CF6, "disabled theme falls back to the default color");
            t.enabled = true;
            t.options.clear();
        });
        steps.add(() -> { menu.selected = vc.find("hud.fps"); });
        steps.add(() -> {
            click("bind");
            menu.keyPressed(GLFW.GLFW_KEY_C, 0, 0);
            check(cfg("hud.fps").key == -1, "keybind conflict with zoom is refused");
            menu.keyPressed(GLFW.GLFW_KEY_J, 0, 0);
            check(cfg("hud.fps").key == GLFW.GLFW_KEY_J, "keybind is saved");
        });
        steps.add(() -> shot(mc, "04-settings-fps"));
        steps.add(() -> { click("color:3"); check(cfg("hud.fps").color == 0xFF38BDF8, "color picker applies"); });
        steps.add(() -> { click("tab:All"); menu.search = "ping"; });
        steps.add(() -> { shot(mc, "05-search"); click("star:pvp.ping"); check(cfg("pvp.ping").favorite, "favorite is set"); });
        steps.add(() -> click("tab:Favorites"));
        steps.add(() -> { check(menu.centerOf("toggle:pvp.ping") != null, "favorites tab lists it"); check(menu.centerOf("toggle:hud.fps") == null, "favorites tab hides others"); });
        steps.add(() -> click("tab:Recent"));
        steps.add(() -> { check(cfg("pvp.ping").lastUsed > 0, "recents records usage"); shot(mc, "06-recent"); });
        // Keybind manager
        steps.add(() -> click("tab:Keybinds"));
        steps.add(() -> shot(mc, "02c-keybinds"));
        steps.add(() -> { menu.search = vc.find("hud.clock").name(); });
        steps.add(() -> {
            click("bind:hud.clock");
            menu.keyPressed(GLFW.GLFW_KEY_C, 0, 0);
            check(cfg("hud.clock").key == -1, "keybind manager refuses a key already in use");
            menu.keyPressed(GLFW.GLFW_KEY_K, 0, 0);
            check(cfg("hud.clock").key == GLFW.GLFW_KEY_K, "keybind manager sets a key");
            String before = menu.search;
            menu.charTyped('k', 0);
            check(menu.search.equals(before), "the bound key doesn't leak into the search box");
        });
        steps.add(() -> { click("unbind:hud.clock"); check(cfg("hud.clock").key == -1, "keybind manager clears a key"); });
        // Profiles
        steps.add(() -> click("tab:All"));
        steps.add(() -> click("profile"));
        steps.add(() -> {
            for (char ch : "Tourney".toCharArray()) menu.charTyped(ch, 0);
            click("profile:submit");
            check(vc.config.profile().equals("Tourney"), "a new profile can be created from the menu");
            try {
                ConfigManager again = new ConfigManager(FabricLoader.getInstance().getConfigDir().resolve("vibehack/features.json"));
                again.restore();
                check(again.profile().equals("Tourney"), "the active profile survives a restart");
            } catch (Exception e) { check(false, "restore: " + e); }
        });
        steps.add(() -> shot(mc, "02d-profiles"));
        steps.add(() -> click("rename:Tourney"));
        steps.add(() -> {
            for (char ch : "Scrims".toCharArray()) menu.charTyped(ch, 0);
            menu.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
            check(vc.config.profiles().contains("Scrims") && !vc.config.profiles().contains("Tourney"), "a profile can be renamed from the menu");
        });
        steps.add(() -> { click("delete:Scrims"); check(vc.config.profiles().contains("Scrims"), "delete asks for confirmation first"); });
        steps.add(() -> {
            click("delete:Scrims");
            check(!vc.config.profiles().contains("Scrims"), "a profile can be deleted from the menu");
            check(vc.config.profile().equals("Default"), "deleting the active profile returns to Default");
        });
        steps.add(() -> click("profiles:back"));
        // Animations
        steps.add(() -> {
            menu.close();
            check(mc.currentScreen == menu, "closing the menu plays an animation first");
        });
        steps.add(() -> {
            check(mc.currentScreen == null, "the menu is gone once the animation ends");
            cfg("custom.theme").options.put("anims", 1.0);
            menu = new ModMenuScreen(vc.modules, vc.config);
            mc.setScreen(menu);
        });
        steps.add(() -> {
            menu.close();
            check(mc.currentScreen == null, "with animations off the menu closes instantly");
            cfg("custom.theme").options.remove("anims");
        });
        steps.add(() -> {
            mc.setScreen(null);
            try {
                ConfigManager fresh = new ConfigManager(FabricLoader.getInstance().getConfigDir().resolve("vibehack/features.json"));
                fresh.load();
                FeatureConfig c = fresh.get(vc.find("hud.fps"));
                check(c.key == GLFW.GLFW_KEY_J && c.color == 0xFF38BDF8, "keybind and color persist to disk");
                check(fresh.get(vc.find("pvp.ping")).favorite, "favorite persists to disk");
            } catch (Exception e) { check(false, "reload config: " + e); }
        });
    }
}
