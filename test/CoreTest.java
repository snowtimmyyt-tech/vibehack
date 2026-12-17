import dev.vibe.client.core.*;
import java.nio.file.*;

public class CoreTest {
    static int failed = 0, total = 0;
    static void check(boolean ok, String name) {
        total++; if (!ok) failed++;
        System.out.println((ok ? "  PASS  " : "  FAIL  ") + name);
    }
    /** Runs the bridge against stand-in classes with the same signatures as Baritone 1.11.2's API. */
    static void baritone() throws Exception {
        var absent = new BaritoneBridge(ClassLoader.getPlatformClassLoader());
        check(!absent.available(), "baritone: detected as absent");
        check(absent.execute("goto 1 2 3") == BaritoneBridge.Result.NOT_INSTALLED, "baritone: absent is reported, not thrown");
        Path src = Files.createTempDirectory("fakebaritone");
        var files = new java.util.LinkedHashMap<String, String>();
        files.put("baritone/api/BaritoneAPI.java", "package baritone.api; public final class BaritoneAPI { public static IBaritoneProvider getProvider() { return () -> () -> new baritone.api.command.manager.ICommandManager() { public boolean execute(String c) { if (c.equals(\"boom\")) throw new IllegalStateException(\"kaboom\"); log.add(c); return !c.equals(\"nonsense\"); } }; } public static final java.util.List<String> log = new java.util.ArrayList<>(); }");
        files.put("baritone/api/IBaritoneProvider.java", "package baritone.api; public interface IBaritoneProvider { IBaritone getPrimaryBaritone(); }");
        files.put("baritone/api/IBaritone.java", "package baritone.api; public interface IBaritone { baritone.api.command.manager.ICommandManager getCommandManager(); }");
        files.put("baritone/api/command/manager/ICommandManager.java", "package baritone.api.command.manager; public interface ICommandManager { boolean execute(String c); }");
        var args = new java.util.ArrayList<String>(java.util.List.of("-d", src.toString()));
        for (var e : files.entrySet()) {
            Path p = src.resolve(e.getKey());
            Files.createDirectories(p.getParent());
            Files.writeString(p, e.getValue());
            args.add(p.toString());
        }
        check(javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(new String[0])) == 0, "baritone: stand-in API compiles");
        try (var cl = new java.net.URLClassLoader(new java.net.URL[]{src.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
            java.util.List<?> log = (java.util.List<?>) cl.loadClass("baritone.api.BaritoneAPI").getField("log").get(null);
            var b = new BaritoneBridge(cl);
            check(b.execute("goto 1 2 3") == BaritoneBridge.Result.OK && log.contains("goto 1 2 3"), "baritone: command is forwarded");
            check(b.execute("nonsense") == BaritoneBridge.Result.REJECTED, "baritone: unknown command is reported");
            check(b.execute("boom") == BaritoneBridge.Result.ERROR && b.lastError().contains("kaboom"), "baritone: exception is surfaced");
            log.clear();
            b.sync(false, java.util.Map.of());
            check(log.isEmpty(), "baritone: module off from the start sends nothing");
            var on = new java.util.HashMap<>(java.util.Map.of("break", true, "place", true, "sprint", true, "parkour", false));
            b.sync(true, on);
            check(log.equals(java.util.List.of("set allowBreak true", "set allowPlace true", "set allowSprint true", "set allowParkour false")), "baritone: enabling applies all settings");
            log.clear(); b.sync(true, on);
            check(log.isEmpty(), "baritone: unchanged settings are not resent");
            on.put("break", false); b.sync(true, on);
            check(log.equals(java.util.List.of("set allowBreak false")), "baritone: only the changed setting is sent");
            log.clear(); b.sync(false, on); b.sync(false, on);
            check(log.equals(java.util.List.of("cancel")), "baritone: disabling cancels exactly once");
        }
    }

    public static void main(String[] a) throws Exception {
        Feature fps = () -> "hud.fps";
        var r = new FeatureRegistry<Feature>();
        r.register(fps);
        check(r.all().size() == 1, "registers a feature");
        try { r.register(fps); check(false, "rejects duplicate id"); } catch (IllegalArgumentException e) { check(true, "rejects duplicate id"); }
        try { r.register(() -> "Bad ID!"); check(false, "rejects invalid id"); } catch (IllegalArgumentException e) { check(true, "rejects invalid id"); }

        Path dir = Files.createTempDirectory("vibe"), f = dir.resolve("cfg/features.json");
        var c = new ConfigManager(f);
        c.load();
        check(c.get(fps).enabled, "missing file gives defaults");
        c.get(fps).x = 0.5; c.save();
        var d = new ConfigManager(f); d.load();
        check(d.get(fps).x == 0.5, "save and reload round-trips");
        d.save();
        check(Files.exists(f.resolveSibling("features.json.bak")), "save creates backup");
        Files.writeString(f, "{\"hud.fps\":{\"x\":99,\"scale\":-3}}"); d.load();
        check(d.get(fps).x == 1 && d.get(fps).scale == 0.5, "out-of-range values are clamped");
        Files.writeString(f, "{\"hud.fps\":{\"x\":NaN}}"); d.load();
        check(Double.isFinite(d.get(fps).x), "NaN never reaches the renderer");
        Files.writeString(f, "{\"hud.fps\":{\"x\":\"banana\"},\"hud.cps\":{\"x\":0.3}}"); d.load();
        check(d.get(fps).x == 0.01 && d.get(() -> "hud.cps").x == 0.3, "one bad entry doesn't wipe the others");
        Files.writeString(f, "{ truncated"); d.load();
        check(!Files.exists(f), "corrupt file is moved aside");
        try (var s = Files.list(f.getParent())) {
            check(s.anyMatch(p -> p.getFileName().toString().contains(".corrupt-")), "corrupt file is preserved");
        }
        Path pf = Files.createTempDirectory("vibe-profiles").resolve("features.json");
        var p = new ConfigManager(pf);
        p.load(); p.get(fps).x = 0.2; p.save();
        p.create("My PvP");
        check(p.profile().equals("My PvP") && p.get(fps).x == 0.2, "new profile starts as a copy and becomes active");
        p.get(fps).x = 0.7;
        p.switchTo("Default");
        check(p.get(fps).x == 0.2, "editing a custom profile leaves Default alone");
        p.switchTo("My PvP");
        var again = new ConfigManager(pf); again.restore(); again.load();
        check(again.profile().equals("My PvP") && again.get(fps).x == 0.7, "active profile is remembered after a restart");
        check(again.profiles().contains("My PvP"), "custom profiles are remembered after a restart");
        check(p.problem("my pvp", null) != null, "duplicate names are refused, any case");
        check(p.problem("pvp", null) != null, "built-in names are refused");
        check(p.problem("../evil", null) != null && p.problem("a/b", null) != null && p.problem("", null) != null, "unsafe or empty names are refused");
        p.rename("My PvP", "Duels");
        check(p.profile().equals("Duels") && p.get(fps).x == 0.7 && !p.profiles().contains("My PvP"), "rename keeps the settings");
        p.rename("Duels", "DUELS");
        check(p.profiles().contains("DUELS") && p.get(fps).x == 0.7, "case-only rename works");
        try { p.delete("Default"); check(false, "built-ins can't be deleted"); } catch (IllegalArgumentException e) { check(true, "built-ins can't be deleted"); }
        p.delete("DUELS");
        check(p.profile().equals("Default") && !p.profiles().contains("DUELS"), "deleting the active profile falls back to Default");
        check(Files.exists(pf.resolveSibling("features-custom-duels.json.deleted")), "deleted profile is recoverable");

        baritone();
        System.out.println("\n" + (total - failed) + "/" + total + " passed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
