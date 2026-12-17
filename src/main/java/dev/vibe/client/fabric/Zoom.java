package dev.vibe.client.fabric;

public final class Zoom {
    private static double factor = 1;
    static void set(double f) { factor = f; }
    public static double apply(double fov) { return fov / factor; }
}
