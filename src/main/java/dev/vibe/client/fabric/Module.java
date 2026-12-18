package dev.vibe.client.fabric;

import dev.vibe.client.core.Feature;
import dev.vibe.client.core.FeatureConfig;
import net.minecraft.client.MinecraftClient;

import java.util.List;
import java.util.function.Function;

/** One VIBEHACK module. text is null for modules that don't draw a line of HUD text. */
public record Module(String id, Category category, String name, String description,
                     double defaultX, double defaultY, boolean defaultOn, int defaultKey, boolean holdKey,
                     List<Option> options, Function<MinecraftClient, String> text) implements Feature {
    public enum Category {
        PVP("PvP"), VISUAL("Visual"), HUD("HUD"), COSMETIC("Cosmetics"), MULTIPLAYER("Multiplayer"), CHAT("Chat"), CUSTOM("Customization"), BARITONE("Baritone"), METEOR("Meteor");
        public final String label;
        Category(String label) { this.label = label; }
    }

    public record Option(String key, String label, double min, double max, double step, double def, List<String> names) {
        public Option(String key, String label, double min, double max, double step, double def) {
            this(key, label, min, max, step, def, List.of());
        }
        static Option choice(String key, String label, List<String> names) {
            return new Option(key, label, 0, names.size() - 1, 1, 0, names);
        }
    }

    public double option(FeatureConfig c, String key) {
        for (Option o : options)
            if (o.key.equals(key)) return Math.max(o.min, Math.min(o.max, c.options.getOrDefault(key, o.def)));
        throw new IllegalArgumentException(key);
    }

    @Override
    public FeatureConfig defaults() {
        FeatureConfig c = new FeatureConfig();
        c.x = defaultX;
        c.y = defaultY;
        c.enabled = defaultOn;
        c.key = defaultKey;
        return c;
    }
}
