import com.google.gson.*;
import software.bernie.geckolib.loading.object.BakedAnimations;

import java.lang.management.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.*;

/** Actual GeckoLib baking and retained-heap comparison; no Minecraft world is launched. */
public final class AnimationMemoryBenchmark {
    private static final MemoryMXBean MEMORY = ManagementFactory.getMemoryMXBean();
    private static final com.sun.management.ThreadMXBean ALLOCATIONS =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static volatile Object retained;
    private static Gson gson;
    private static Path originalDirectory;
    private static Field constantCache;
    private static final AtomicBoolean sampling = new AtomicBoolean();
    private static final AtomicBoolean running = new AtomicBoolean(true);
    private static final AtomicLong peak = new AtomicLong();

    record Input(String path, String hash, long keys) {}
    record Census(long files, long animations, long bones, long axisKeyframes) {}

    private static void cache(boolean loading) throws Exception {
        if (constantCache != null) constantCache.set(null, loading ? new ConcurrentHashMap<>() : null);
    }

    private static long used() { return MEMORY.getHeapMemoryUsage().getUsed(); }

    private static long settledHeap() throws Exception {
        long last = Long.MAX_VALUE, current = used();
        for (int i = 0; i < 6; i++) {
            System.gc();
            Thread.sleep(120);
            current = used();
            if (i >= 2 && Math.abs(current - last) < 256 * 1024) break;
            last = current;
        }
        return current;
    }

    private static long collections() {
        long result = 0;
        for (var collector : ManagementFactory.getGarbageCollectorMXBeans()) result += Math.max(0, collector.getCollectionCount());
        return result;
    }

    private static long collectionMillis() {
        long result = 0;
        for (var collector : ManagementFactory.getGarbageCollectorMXBeans()) result += Math.max(0, collector.getCollectionTime());
        return result;
    }

    private static BakedAnimations bake(String text) {
        // Same string -> JSON tree -> baked adapter pipeline as FileLoader.loadAnimationsFile.
        JsonObject document = gson.fromJson(text, JsonObject.class);
        JsonObject animations = document.getAsJsonObject("animations");
        BakedAnimations result = gson.fromJson(animations, BakedAnimations.class);
        if (result.animations().size() != animations.size()) throw new AssertionError("GeckoLib skipped an animation");
        return result;
    }

    private static byte[] read(Input input, String variant) throws Exception {
        byte[] raw = Files.readAllBytes(variant.equals("original")
                ? originalDirectory.resolve(input.path()) : Path.of(input.path()));
        String hash = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(raw));
        if (!hash.equals(input.hash())) throw new AssertionError("Input checksum differs: " + input.path());
        return raw;
    }

    private static List<BakedAnimations> load(List<Input> inputs, String variant) throws Exception {
        List<BakedAnimations> results = new ArrayList<>(inputs.size());
        for (Input input : inputs) {
            results.add(bake(new String(read(input, variant), StandardCharsets.UTF_8)));
            peak.accumulateAndGet(used(), Math::max);
            if (results.size() % 30 == 0) System.out.println("Loaded " + results.size() + "/" + inputs.size());
        }
        return results;
    }

    private static Object invoke(Object object, String method) throws Exception {
        return object.getClass().getMethod(method).invoke(object);
    }

    private static Census census(List<BakedAnimations> files) throws Exception {
        long animations = 0, bones = 0, keys = 0;
        for (BakedAnimations file : files) for (Object animation : file.animations().values()) {
            animations++;
            for (Object bone : (Object[]) invoke(animation, "boneAnimations")) {
                bones++;
                for (String channel : List.of("rotationKeyFrames", "positionKeyFrames", "scaleKeyFrames")) {
                    Object stack = invoke(bone, channel);
                    for (String axis : List.of("xKeyframes", "yKeyframes", "zKeyframes")) {
                        keys += ((List<?>) invoke(stack, axis)).size();
                    }
                }
            }
        }
        return new Census(files.size(), animations, bones, keys);
    }

    public static void main(String[] args) throws Exception {
        String variant = args[0];
        originalDirectory = Path.of(System.getProperty("elder.memory.originalDirectory"));
        Path backupFolder = Path.of(args[1]), output = Path.of(args[2]);
        int limit = args.length > 3 ? Integer.parseInt(args[3]) : Integer.MAX_VALUE;
        JsonObject report;
        try (var reader = Files.newBufferedReader(backupFolder.resolve("compression-report.json"))) {
            report = JsonParser.parseReader(reader).getAsJsonObject();
        }
        List<Input> inputs = new ArrayList<>();
        for (var entry : report.getAsJsonArray("files")) {
            var row = entry.getAsJsonObject();
            inputs.add(new Input(row.get("path").getAsString(),
                    row.get(variant.equals("original") ? "original_sha256" : "sha256").getAsString(),
                    row.get(variant.equals("original") ? "keys_before" : "keys_after").getAsLong()));
        }
        inputs = inputs.subList(0, Math.min(limit, inputs.size()));
        try {
            gson = (Gson) Class.forName("software.bernie.geckolib.util.JsonUtil").getField("GEO_GSON").get(null);
        } catch (NoSuchFieldException ignored) {
            gson = (Gson) Class.forName("software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter").getField("GEO_GSON").get(null);
        }
        try {
            constantCache = Class.forName("software.bernie.geckolib.loading.json.typeadapter.BakedAnimationsAdapter").getField("COMPRESSION_CACHE");
        } catch (NoSuchFieldException ignored) { /* GeckoLib 4.8.4 has no constant cache. */ }
        cache(true);
        for (int i = 0; i < 6; i++) bake("{\"animations\":{\"memory_warmup\":{\"animation_length\":1,\"bones\":{\"root\":{\"rotation\":{\"0\":[1,2,3],\"1\":[4,5,6]},\"position\":{\"0\":[0,\"0.0000001\",0]},\"scale\":{\"0\":[1,1,1]}}}}}}");
        cache(false);
        ALLOCATIONS.setThreadAllocatedMemoryEnabled(true);
        Thread sampler = new Thread(() -> {
            while (running.get()) {
                if (sampling.get()) peak.accumulateAndGet(used(), Math::max);
                try { Thread.sleep(5); } catch (InterruptedException ignored) { return; }
            }
        }, "heap-sampler");
        sampler.setDaemon(true);
        sampler.start();
        JsonObject result = new JsonObject();
        {
            long baseline = settledHeap();
            long gcBefore = collections(), gcMillisBefore = collectionMillis();
            long allocatedBefore = ALLOCATIONS.getThreadAllocatedBytes(Thread.currentThread().getId());
            peak.set(baseline);
            sampling.set(true);
            long start = System.nanoTime();
            cache(true);
            List<BakedAnimations> baked = load(inputs, variant);
            retained = baked;
            cache(false); // Matches GeckoLib's post-load completion on NeoForge.
            long duration = System.nanoTime() - start;
            long allocations = ALLOCATIONS.getThreadAllocatedBytes(Thread.currentThread().getId()) - allocatedBefore;
            long duringGc = collections() - gcBefore, duringGcMillis = collectionMillis() - gcMillisBefore;
            sampling.set(false);
            long retainedHeap = settledHeap();
            Census census = census(baked);
            long expectedKeys = 3 * inputs.stream().mapToLong(Input::keys).sum();
            if (census.axisKeyframes() != expectedKeys) throw new AssertionError("Actual baked keyframe count differs: " + census.axisKeyframes() + " vs " + expectedKeys);
            result.addProperty("variant", variant);
            result.addProperty("java_version", System.getProperty("java.runtime.version"));
            result.addProperty("vm", System.getProperty("java.vm.name"));
            result.add("vm_arguments", new Gson().toJsonTree(ManagementFactory.getRuntimeMXBean().getInputArguments()));
            result.addProperty("constant_dedup_during_load", constantCache != null);
            result.addProperty("resource_input", "Both variants use Files.readAllBytes from verified local directories; backup extraction occurs before measurement");
            result.addProperty("baseline_heap_bytes", baseline);
            result.addProperty("retained_heap_bytes", retainedHeap);
            result.addProperty("net_animation_heap_bytes", retainedHeap - baseline);
            result.addProperty("sampled_peak_heap_bytes", peak.get());
            result.addProperty("sample_interval_ms", 5);
            result.addProperty("loading_thread_allocated_bytes", allocations);
            result.addProperty("loading_ms", duration / 1_000_000.0);
            result.addProperty("loading_gc_count", duringGc);
            result.addProperty("loading_gc_ms", duringGcMillis);
            result.add("census", new Gson().toJsonTree(census));
            result.addProperty("scope", "Actual GeckoLib string/JSON/baked animation loading, serial resource order; all baked results strongly retained; settled full-GC heap minus warmed baseline. No Minecraft world, GPU assets or server caches. Peak is sampled and depends on GC/heap settings; timing includes SHA-256 input validation.");
        }
        running.set(false);
        sampler.join();
        Files.createDirectories(output.getParent());
        Files.writeString(output, new GsonBuilder().setPrettyPrinting().create().toJson(result) + "\n");
        System.out.println("RESULT " + new Gson().toJson(result));
    }
}
