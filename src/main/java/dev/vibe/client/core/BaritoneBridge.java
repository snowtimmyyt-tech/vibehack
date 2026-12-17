package dev.vibe.client.core;

import java.lang.reflect.InvocationTargetException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Talks to Baritone's public API by reflection, so VIBEHACK builds and runs without Baritone
 * and the LGPL jar stays a separate, user-replaceable file. Call from the client thread.
 */
public final class BaritoneBridge {
    public enum Result { OK, REJECTED, NOT_INSTALLED, ERROR }

    /** VIBEHACK option key -> Baritone setting name. */
    public static final Map<String, String> SETTINGS = new LinkedHashMap<>();
    static {
        SETTINGS.put("break", "allowBreak");
        SETTINGS.put("place", "allowPlace");
        SETTINGS.put("sprint", "allowSprint");
        SETTINGS.put("parkour", "allowParkour");
    }

    private final ClassLoader loader;
    private final Map<String, Boolean> applied = new LinkedHashMap<>();
    private boolean wasEnabled;
    private String lastError = "";

    public BaritoneBridge(ClassLoader loader) { this.loader = loader; }

    public String lastError() { return lastError; }

    public boolean available() {
        try {
            Class.forName("baritone.api.BaritoneAPI", false, loader);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public Result execute(String command) {
        if (!available()) return Result.NOT_INSTALLED;
        try {
            Object provider = type("BaritoneAPI").getMethod("getProvider").invoke(null);
            Object baritone = type("IBaritoneProvider").getMethod("getPrimaryBaritone").invoke(provider);
            Object manager = type("IBaritone").getMethod("getCommandManager").invoke(baritone);
            Object ok = type("command.manager.ICommandManager").getMethod("execute", String.class).invoke(manager, command);
            return Boolean.TRUE.equals(ok) ? Result.OK : Result.REJECTED;
        } catch (InvocationTargetException e) {
            lastError = String.valueOf(e.getCause());
            return Result.ERROR;
        } catch (ReflectiveOperationException | LinkageError e) {
            lastError = e.toString();
            return Result.ERROR;
        }
    }

    /**
     * Call every tick while in a world. Pushes changed settings to Baritone while the module is on,
     * and cancels whatever Baritone is doing at the moment the module is switched off.
     */
    public void sync(boolean enabled, Map<String, Boolean> options) {
        if (!enabled) {
            if (wasEnabled) execute("cancel");
            wasEnabled = false;
            applied.clear();
            return;
        }
        wasEnabled = true;
        if (!available()) return;
        for (var s : SETTINGS.entrySet()) {
            Boolean want = options.get(s.getKey());
            if (want == null || want.equals(applied.get(s.getKey()))) continue;
            execute("set " + s.getValue() + " " + want);
            // Recorded even on failure, so a broken install doesn't retry 20 times a second.
            applied.put(s.getKey(), want);
        }
    }

    private Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName("baritone.api." + name, true, loader);
    }
}
