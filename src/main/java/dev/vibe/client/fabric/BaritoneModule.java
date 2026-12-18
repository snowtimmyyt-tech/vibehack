package dev.vibe.client.fabric;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.vibe.client.core.BaritoneBridge;
import dev.vibe.client.core.FeatureConfig;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.text.Text;

import java.util.HashMap;
import java.util.Map;

/** Connects the Baritone module in the mod menu, and the /vh command, to Baritone. */
final class BaritoneModule {
    static final String ID = "baritone.main";
    static BaritoneBridge bridge;

    static void install(VibeClient vc) {
        bridge = new BaritoneBridge(BaritoneModule.class.getClassLoader());
        Module module = vc.find(ID);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.world == null) return;
            FeatureConfig c = vc.config.get(module);
            Map<String, Boolean> options = new HashMap<>();
            for (String key : BaritoneBridge.SETTINGS.keySet()) options.put(key, key.equals("parkour") ? module.option(c, key) == 1 : module.option(c, key) == 0);
            bridge.sync(c.enabled, options);
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                ClientCommandManager.literal("vh").then(
                        ClientCommandManager.argument("command", StringArgumentType.greedyString()).executes(ctx -> {
                            String command = StringArgumentType.getString(ctx, "command");
                            return run(ctx.getSource(), bridge, vc.config.get(module).enabled, command);
                        }))));
    }

    private static int run(FabricClientCommandSource source, BaritoneBridge bridge, boolean enabled, String command) {
        // Stopping must always work, even with the module off.
        boolean stopping = command.equals("stop") || command.equals("cancel");
        if (!enabled && !stopping) {
            source.sendError(Text.literal("Turn on Baritone in the VIBEHACK menu first (Right Shift)."));
            return 0;
        }
        String error = switch (bridge.execute(command)) {
            case OK -> null;
            case REJECTED -> "Baritone didn't recognize: " + command;
            case NOT_INSTALLED -> "Baritone isn't installed. Put baritone-api-fabric-1.11.2.jar in your mods folder.";
            case ERROR -> "Baritone failed: " + bridge.lastError();
        };
        if (error == null) return 1;
        source.sendError(Text.literal(error));
        return 0;
    }
}
