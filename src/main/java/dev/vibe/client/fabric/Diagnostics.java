package dev.vibe.client.fabric;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** /vhreport: builds a plain-text diagnostics report, copies it to the clipboard and saves it to vibehack/diagnostics.txt. */
final class Diagnostics {
    private Diagnostics() {}

    static void install(VibeClient vc) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                ClientCommandManager.literal("vhreport").executes(ctx -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    String text = report(vc, mc);
                    mc.keyboard.setClipboard(text);
                    String saved = save(text);
                    ctx.getSource().sendFeedback(Text.literal("VIBEHACK report copied to the clipboard" + (saved == null ? "." : " and saved to " + saved)));
                    return 1;
                })));
    }

    static String report(VibeClient vc, MinecraftClient mc) {
        FabricLoader fl = FabricLoader.getInstance();
        StringBuilder b = new StringBuilder();
        b.append("VIBEHACK diagnostics\n");
        b.append("VIBEHACK: ").append(fl.getModContainer("vibehack").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?")).append('\n');
        b.append("Minecraft: ").append(net.minecraft.SharedConstants.getGameVersion().getName()).append('\n');
        b.append("Java: ").append(System.getProperty("java.version")).append(" / ").append(System.getProperty("os.name")).append('\n');
        long enabled = vc.modules.all().stream().filter(m -> vc.config.get(m).enabled).count();
        b.append("Modules: ").append(vc.modules.all().size()).append(" total, ").append(enabled).append(" enabled\n");
        b.append("Meteor bridge: ").append(MeteorBridge.installed() ? "active, " + MeteorBridge.count() + " modules" : "not active").append('\n');
        b.append("Baritone: ").append(BaritoneModule.bridge == null ? "?" : BaritoneModule.bridge.lastError().isEmpty() ? "ok" : BaritoneModule.bridge.lastError()).append('\n');
        List<String> mods = new ArrayList<>();
        for (var m : fl.getAllMods()) {
            String id = m.getMetadata().getId();
            if (id.startsWith("fabric-") || id.equals("java") || id.equals("minecraft") || id.startsWith("mixinextras")) continue;
            mods.add(id + " " + m.getMetadata().getVersion().getFriendlyString());
        }
        b.append("Mods: ").append(String.join(", ", mods)).append('\n');
        b.append("Recent warnings/errors:\n");
        try {
            Path log = fl.getGameDir().resolve("logs/latest.log");
            if (Files.exists(log)) {
                List<String> hits = new ArrayList<>();
                for (String line : Files.readAllLines(log)) if (line.contains("/ERROR]") || line.contains("/WARN]")) hits.add(line);
                for (String line : hits.subList(Math.max(0, hits.size() - 25), hits.size())) b.append("  ").append(line).append('\n');
            } else b.append("  (no log file)\n");
        } catch (Exception e) {
            b.append("  (could not read log: ").append(e).append(")\n");
        }
        return b.toString();
    }

    private static String save(String text) {
        try {
            Path p = FabricLoader.getInstance().getGameDir().resolve("vibehack/diagnostics.txt");
            Files.createDirectories(p.getParent());
            Files.writeString(p, text);
            return "vibehack/diagnostics.txt";
        } catch (Exception e) {
            return null;
        }
    }
}
