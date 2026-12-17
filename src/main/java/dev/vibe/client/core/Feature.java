package dev.vibe.client.core;

public interface Feature {
    /** Stable unique id, e.g. "hud.fps". Used as the config key. */
    String id();
    default FeatureConfig defaults() { return new FeatureConfig(); }
}
