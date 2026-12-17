import dev.vibe.client.core.*;
import java.nio.file.*;

public class CoreTest {
    static int failed = 0, total = 0;
    static void check(boolean ok, String name) {
        total++; if (!ok) failed++;
        System.out.println((ok ? "  PASS  " : "  FAIL  ") + name);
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
        System.out.println("\n" + (total - failed) + "/" + total + " passed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
