package dev.vibe.client.core;

import java.util.HashMap;
import java.util.Map;

/** Per-module settings. x/y are fractions of the screen so layouts survive resolution changes. */
public final class FeatureConfig {
    public boolean enabled = true;
    public double x = 0.01, y = 0.01, scale = 1.0;
    public int color = 0xFFD946EF;
    /** GLFW key code, or -1 for unbound. */
    public int key = -1;
    public boolean favorite = false;
    public long lastUsed = 0;
    public Map<String, Double> options = new HashMap<>();

    public FeatureConfig validate() {
        x = clamp(x, 0, 1, 0.01);
        y = clamp(y, 0, 1, 0.01);
        scale = clamp(scale, 0.5, 4, 1);
        if (key < -1) key = -1;
        if (lastUsed < 0) lastUsed = 0;
        if (options == null) options = new HashMap<>();
        options.values().removeIf(v -> v == null || !Double.isFinite(v));
        return this;
    }

    private static double clamp(double v, double min, double max, double fallback) {
        return Double.isFinite(v) ? Math.max(min, Math.min(max, v)) : fallback;
    }
}
