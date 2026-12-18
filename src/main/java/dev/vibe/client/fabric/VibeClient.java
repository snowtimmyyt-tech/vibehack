package dev.vibe.client.fabric;

import dev.vibe.client.core.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

public final class VibeClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("VIBEHACK");
    final FeatureRegistry<Module> modules = new FeatureRegistry<>();
    final ConfigManager config = new ConfigManager(
            FabricLoader.getInstance().getConfigDir().resolve("vibehack/features.json"));
    private final Set<String> heldLastTick = new HashSet<>();
    int mentionAlerts = 0;
    Effects effects;

    @Override
    public void onInitializeClient() {
        Modules.registerAll(modules);
        try {
            config.restore();
            config.load();
            modules.all().forEach(config::get);
            config.save();
        } catch (IOException e) {
            LOG.error("Config unavailable, using defaults", e);
        }

        effects = new Effects(this);
        BaritoneModule.install(this);
        MeteorBridge.install(this);
        Diagnostics.install(this);
        HackerFx.install();
        ClientTickEvents.END_CLIENT_TICK.register(effects::tick);

        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Open VIBEHACK mod menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "VIBEHACK"));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.wasPressed()) if (mc.currentScreen == null) mc.setScreen(new ModMenuScreen(modules, config));
            if (mc.currentScreen instanceof ChatScreen) ChatState.unread = 0;
            keys(mc);
            ambient(mc);
            Extras.tick(this, mc);
            updateActive();
        });
        HudRenderCallback.EVENT.register((ctx, tick) -> render(ctx));
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (sender != null && mc.player != null && mc.player.getUuid().equals(sender.getId())) return;
            onChat(signed != null ? signed.getContent().getString() : message.getString());
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onChat(message.getString());
        });
        if (Boolean.getBoolean("vibeclient.selftest")) SelfTest.install(this);
    }

    private void updateActive() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (Module m : modules.all())
            if (m.text() == null && !m.holdKey() && m.category() != Module.Category.CUSTOM && !m.id().startsWith("visual.crosshair") && config.get(m).enabled)
                out.add(m.name());
        out.sort(java.util.Comparator.comparingInt(String::length).reversed());
        Extras.active = out.size() > 16 ? out.subList(0, 16) : out;
    }

    void onChat(String text) {
        ChatState.unread++;
        MinecraftClient mc = MinecraftClient.getInstance();
        Module m = find("chat.mention");
        FeatureConfig c = config.get(m);
        if (c.enabled && ChatState.mentions(text, mc.getSession().getUsername())) {
            mentionAlerts++;
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, (float) m.option(c, "pitch")));
        }
    }

    Module find(String id) {
        return modules.all().stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
    }

    private void keys(MinecraftClient mc) {
        double zoom = 1;
        for (Module m : modules.all()) {
            FeatureConfig c = config.get(m);
            boolean down = c.key >= 0 && mc.currentScreen == null
                    && InputUtil.isKeyPressed(mc.getWindow().getHandle(), c.key);
            boolean was = down ? !heldLastTick.add(m.id()) : heldLastTick.remove(m.id());
            if (m.holdKey()) {
                if (down && c.enabled && m.id().equals("visual.zoom")) zoom = m.option(c, "factor");
            } else if (down && !was) {
                c.enabled = !c.enabled;
                c.lastUsed = System.currentTimeMillis();
                try { config.save(); } catch (IOException e) { LOG.error("Could not save", e); }
            }
        }
        Zoom.set(zoom);
    }

    private long ambientTick = 0;

    private void ambient(MinecraftClient mc) {
        Module sky = find("visual.sky");
        FeatureConfig s = config.get(sky);
        Sky.active = s.enabled ? (int) sky.option(s, "sky") : -1;
        Sky.speed = sky.option(s, "speed");
        if (mc.player == null || mc.world == null || mc.isPaused()) return;
        Modules.trackDeath(mc);
        if (++ambientTick % 2 != 0) return;
        if (s.enabled && sky.option(s, "particles") > 0) Sky.particles(mc, Sky.active);
        boolean first = mc.options.getPerspective().isFirstPerson();
        for (String id : new String[]{"cosmetic.main", "cosmetic.second"}) {
            Module m = find(id);
            FeatureConfig c = config.get(m);
            if (c.enabled && (!first || m.option(c, "firstperson") > 0)) Fx.cosmetic(mc, mc.player, (int) m.option(c, "id"), ambientTick);
        }
        Module aura = find("cosmetic.aura");
        FeatureConfig a = config.get(aura);
        if (a.enabled && !first) Fx.aura(mc, mc.player, (int) aura.option(a, "type"), (int) aura.option(a, "density"), aura.option(a, "radius"));
    }

    private void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Modules.sample(mc);
        if (mc.options.hudHidden) return;
        for (Module m : modules.all()) {
            FeatureConfig c = config.get(m);
            if (!c.enabled) continue;
            if (m.id().equals("visual.crosshair")) {
                int s = (int) m.option(c, "size");
                int x = (ctx.getScaledWindowWidth() - s) / 2, y = (ctx.getScaledWindowHeight() - s) / 2;
                ctx.fill(x, y, x + s, y + s, c.color);
            }
            if (m.id().equals("visual.crosshairstudio"))
                Extras.crosshair(ctx, (int) m.option(c, "shape"), (int) m.option(c, "size"), (int) m.option(c, "gap"), c.color);
            if (m.text() == null) continue;
            var matrices = ctx.getMatrices();
            matrices.push();
            matrices.translate(c.x * ctx.getScaledWindowWidth(), c.y * ctx.getScaledWindowHeight(), 0);
            matrices.scale((float) c.scale, (float) c.scale, 1);
            String line = m.text().apply(mc);
            Module style = find("custom.style");
            FeatureConfig sc = config.get(style);
            if (sc.enabled && !line.isEmpty()) Styles.draw(ctx, (int) style.option(sc, "style"), 0, 0, mc.textRenderer.getWidth(line), 8);
            ctx.drawTextWithShadow(mc.textRenderer, line, 0, 0, c.color);
            Extras.draw(m.id(), ctx, mc, c.color);
            matrices.pop();
        }
    }
}
