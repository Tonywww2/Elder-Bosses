import com.google.gson.*;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Compare every lazily packaged FXR node with the immutable pre-optimization runtime. */
public final class FxProgramValidation {
    static Object call(Object target, String name) throws Exception {
        return target.getClass().getMethod(name).invoke(target);
    }
    public static void main(String[] args) throws Exception {
        var urls = new ArrayList<URL>();
        urls.add(Path.of(args[0]).toUri().toURL());
        for (String path : Files.readString(Path.of(args[1])).split(java.util.regex.Pattern.quote(File.pathSeparator)))
            urls.add(Path.of(path).toUri().toURL());
        var index = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/boss/promised_consort/fxr/index.json"))).getAsJsonObject();
        var data = PromisedConsortSourceFfx.get();
        var effects = data.getClass().getDeclaredField("effects"); effects.setAccessible(true);
        var bytes = data.getClass().getDeclaredField("cachedBytes"); bytes.setAccessible(true);
        for (var entry : index.getAsJsonArray("effects"))
            if (!data.has(entry.getAsJsonObject().get("id").getAsInt())) throw new AssertionError("Missing indexed program");
        if (!((Map<?,?>) effects.get(data)).isEmpty()) throw new AssertionError("has() eagerly decoded programs");
        long nodes = 0, actions = 0, parents = 0, peak = 0;
        try (var old = new URLClassLoader(urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            var oldType = old.loadClass(PromisedConsortSourceFfx.class.getName());
            var original = oldType.getMethod("get").invoke(null);
            for (var entry : index.getAsJsonArray("effects")) {
                int id = entry.getAsJsonObject().get("id").getAsInt();
                var expected = (List<?>) oldType.getMethod("nodes", int.class).invoke(original, id);
                var actual = data.nodes(id);
                if (expected.size() != actual.size()) throw new AssertionError("Node count changed: " + id);
                for (int i = 0; i < actual.size(); i++) {
                    var a = expected.get(i); var b = actual.get(i); nodes++;
                    if (!call(a, "path").equals(b.path())) throw new AssertionError("Node order/path changed");
                    if (!JsonParser.parseString(call(a, "actions").toString()).equals(new Gson().toJsonTree(b.actions())))
                        throw new AssertionError("FXR action data changed: " + id + " / " + b.path());
                    actions += b.actions().size();
                    var ancestors = (List<?>) call(a, "parents");
                    if (ancestors.size() != b.parents().size()) throw new AssertionError("Parent links changed");
                    for (int p = 0; p < ancestors.size(); p++) {
                        if (!call(ancestors.get(p), "path").equals(b.parents().get(p).path()))
                            throw new AssertionError("Parent order changed");
                        parents++;
                    }
                }
                if (data.nodes(id) != actual) throw new AssertionError("Immediate cache reuse failed");
                peak = Math.max(peak, bytes.getLong(data));
                if (peak > 32L * 1024 * 1024) throw new AssertionError("FX cache budget exceeded");
            }
        }
        int retained = ((Map<?,?>) effects.get(data)).size();
        if (retained >= index.getAsJsonArray("effects").size()) throw new AssertionError("Cache did not evict");
        PromisedConsortSourceFfx.clearCache();
        if (bytes.getLong(data) != 0 || !((Map<?,?>) effects.get(data)).isEmpty()) throw new AssertionError("Cache did not clear");
        if (data.has(214) || !data.nodes(214).isEmpty() || !data.nodes(-1).isEmpty()) throw new AssertionError("Unknown/debug FX behavior changed");
        var result = new JsonObject();
        result.addProperty("effects", index.getAsJsonArray("effects").size());
        result.addProperty("exact_nodes", nodes); result.addProperty("exact_actions", actions);
        result.addProperty("exact_parent_links", parents); result.addProperty("cache_peak_estimated_bytes", peak);
        result.addProperty("cache_retained_programs_after_full_scan", retained);
        result.addProperty("has_decodes_programs", false); result.addProperty("clear_releases_programs", true);
        Files.writeString(Path.of(args[2]), new GsonBuilder().setPrettyPrinting().create().toJson(result));
        System.out.println(result);
    }
}
