package com.tonywww.elder_bosses.client.vfx;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.io.Reader;
import net.minecraft.server.packs.resources.ResourceProvider;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Folded petal mesh, baked from the source opening into nine small morph targets. */
public final class MaleniaAeoniaModel {
    private static volatile MaleniaAeoniaModel current;
    private final float openingTicks;
    private final float[] times;
    private final float[][] frames;
    private final float[] uv;
    private final int[] indices;
    private final int[] colors;

    private MaleniaAeoniaModel(Reader reader) {
        var json = JsonParser.parseReader(reader).getAsJsonObject();
        if (json.get("schema").getAsInt() != 1) throw new IllegalArgumentException("Aeonia model schema");
        openingTicks = json.get("opening_ticks").getAsFloat();
        times = floats(json.getAsJsonArray("times"));
        var poses = json.getAsJsonArray("frames");
        frames = new float[poses.size()][];
        for (int i = 0; i < frames.length; i++) frames[i] = floats(poses.get(i).getAsJsonArray());
        var uvs = json.getAsJsonArray("uv");
        uv = new float[uvs.size() * 2];
        for (int i = 0; i < uvs.size(); i++) {
            uv[i * 2] = uvs.get(i).getAsJsonArray().get(0).getAsFloat();
            uv[i * 2 + 1] = uvs.get(i).getAsJsonArray().get(1).getAsFloat();
        }
        var quads = json.getAsJsonArray("quads");
        indices = new int[quads.size() * 4];
        colors = new int[quads.size() * 3];
        var rgb = json.getAsJsonArray("colors");
        for (int i = 0; i < quads.size(); i++) {
            for (int c = 0; c < 4; c++) indices[i * 4 + c] = quads.get(i).getAsJsonArray().get(c).getAsInt();
            // Quantized plane lighting may exceed 255; never let byte packing wrap it to black.
            for (int c = 0; c < 3; c++) colors[i * 3 + c] = Math.max(0, Math.min(255, rgb.get(i).getAsJsonArray().get(c).getAsInt()));
        }
        validate();
    }

    /** ModLauncher exposes assets through packs, not necessarily Class.getResource. */
    public static void reload(ResourceProvider resources) {
        var path = PlatformResourceLocation.id("models/effect/malenia_aeonia.json");
        try (var reader = new InputStreamReader(resources.getResourceOrThrow(path).open(), StandardCharsets.UTF_8)) {
            current = new MaleniaAeoniaModel(reader);
        } catch (java.io.IOException | RuntimeException exception) {
            // Keep the last valid mesh on a bad pack reload; initial failure only
            // suppresses this cosmetic mesh and can recover on the next reload.
            com.mojang.logging.LogUtils.getLogger().error("Cannot load Aeonia model {}; retaining last valid mesh", path, exception);
        }
    }

    private void validate() {
        if (!(openingTicks > 0) || !Float.isFinite(openingTicks) || times.length < 2 || frames.length != times.length
                || times[0] != 0 || times[times.length - 1] != 1 || uv.length == 0 || uv.length % 2 != 0)
            throw new IllegalArgumentException("Invalid Aeonia opening data");
        for (int i = 0; i < frames.length; i++) {
            if (frames[i].length != uv.length / 2 * 3 || (i > 0 && !(times[i] > times[i - 1])))
                throw new IllegalArgumentException("Invalid Aeonia morph frame");
            for (float value : frames[i]) if (!Float.isFinite(value)) throw new IllegalArgumentException("Nonfinite Aeonia vertex");
        }
        for (int index : indices) if (index < 0 || index >= uv.length / 2) throw new IllegalArgumentException("Invalid Aeonia face");
    }

    static void render(VertexConsumer out, PoseStack.Pose pose, Vec3 center, double radius, double age, float alpha) {
        var model = current;
        if (model != null) model.draw(out, pose, center, (float) radius, age, Math.round(alpha * 255));
    }

    private void draw(VertexConsumer out, PoseStack.Pose pose, Vec3 center, float radius, double age, int alpha) {
        float progress = (float) Math.max(0, Math.min(1, age / openingTicks));
        int frame = 0;
        while (frame < times.length - 2 && progress > times[frame + 1]) frame++;
        float mix = (progress - times[frame]) / (times[frame + 1] - times[frame]);
        float[] a = frames[frame], b = frames[frame + 1];
        // Minima can change petals between two poses. Re-anchor the interpolated
        // mesh as well, so morphing cannot lift the whole flower off the ground.
        float floor = Float.POSITIVE_INFINITY;
        for (int i = 1; i < a.length; i += 3) floor = Math.min(floor, a[i] + (b[i] - a[i]) * mix);
        for (int i = 0; i < indices.length; i++) {
            int index = indices[i], point = index * 3, color = i / 4 * 3;
            float x = a[point] + (b[point] - a[point]) * mix;
            float y = a[point + 1] + (b[point + 1] - a[point + 1]) * mix - floor;
            float z = a[point + 2] + (b[point + 2] - a[point + 2]) * mix;
            PlatformVertexConsumer.addPositionColorUv(out, pose,
                    (float) center.x + x * radius, (float) center.y + y * radius, (float) center.z + z * radius,
                    colors[color], colors[color + 1], colors[color + 2], alpha, uv[index * 2], uv[index * 2 + 1]);
        }
    }

    private static float[] floats(JsonArray array) {
        float[] result = new float[array.size()];
        for (int i = 0; i < result.length; i++) result[i] = array.get(i).getAsFloat();
        return result;
    }
}
