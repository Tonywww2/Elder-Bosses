package com.tonywww.elder_bosses.client.render.mounted;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** Shared cuboids. Limb instances and independent lamps use the same texture batch. */
public final class TrialMesh {
    static final ResourceLocation TEXTURE = PlatformResourceLocation.id("textures/entity/mounted_trial.png");
    private static final ResourceLocation MODEL = PlatformResourceLocation.id("boss/mounted_trial/parts.json");
    private static TrialMesh[] cache;

    enum Part {
        WAIST, BODY, COLLAR, CORE, SPINE, NAPE, HEAD, VISOR, STREAMER,
        FUSE0, FUSE1, FUSE2, FUSE3, BREAKER, CLAVICLE, JOINT, CONTACTS, ARM, FOREARM, WISP, CUFF, FIST, CONTACT,
        FRAME, SHELL, PLATES, GAUGES, NECK, BROW, FACE, EYES, NOZZLE, TAIL, TAIL_TIP,
        THIGH, SHIN, FOOT, TOE, BRIDGE, DRUM, CONDUITS, RING, BAND,
        POOL, CLEAVER, SPARK
    }

    enum Tone { ICE, AMBER, OFF }

    @FunctionalInterface
    interface Sink {
        void emit(Part part, int instance, Tone tone, PoseStack poses);
    }

    private final ModelPart metal;
    private final ModelPart[] lamps;

    private TrialMesh(JsonArray rows, int size) {
        metal = bake(rows, size, 0);
        lamps = new ModelPart[] {bake(rows, size, 1), bake(rows, size, 2), bake(rows, size, 3)};
    }

    // One row stores a local center, dimensions and either a single UV origin or three lamp origins.
    private static ModelPart bake(JsonArray rows, int size, int variant) {
        List<ModelPart.Cube> cubes = new ArrayList<>();
        for (JsonElement element : rows) {
            JsonArray row = element.getAsJsonArray();
            if (row.size() != (variant == 0 ? 8 : 12)) continue;
            int uv = 6 + 2 * Math.max(0, variant - 1);
            float w = row.get(3).getAsFloat(), h = row.get(4).getAsFloat(), d = row.get(5).getAsFloat();
            cubes.add(new ModelPart.Cube(row.get(uv).getAsInt(), row.get(uv + 1).getAsInt(),
                    row.get(0).getAsFloat() - w / 2, row.get(1).getAsFloat() - h / 2,
                    row.get(2).getAsFloat() - d / 2, w, h, d, 0, 0, 0, false,
                    size, size, EnumSet.allOf(Direction.class)));
        }
        return cubes.isEmpty() ? null : new ModelPart(cubes, Map.of());
    }

    public static void clear() {
        cache = null;
        MountedAnimation.clear();
    }

    static TrialMesh[] read(Reader reader) {
        JsonObject model = JsonParser.parseReader(reader).getAsJsonObject();
        JsonObject parts = model.getAsJsonObject("parts");
        int size = model.get("size").getAsInt();
        Part[] names = Part.values();
        TrialMesh[] result = new TrialMesh[names.length];
        for (Part name : names) {
            result[name.ordinal()] = new TrialMesh(parts.getAsJsonArray(name.name()), size);
        }
        return result;
    }

    static Sink batch(MultiBufferSource buffers, int light, int overlay, MountedMotion motion) {
        if (cache == null) {
            try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(MODEL)) {
                cache = read(reader);
            } catch (IOException error) {
                throw new UncheckedIOException("Cannot read " + MODEL, error);
            }
        }
        TrialMesh[] parts = cache;
        VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutout(TEXTURE));
        return (part, instance, tone, poses) -> {
            if (part == Part.CLEAVER && motion != null) motion.blade(poses);
            TrialMesh mesh = parts[part.ordinal()];
            if (mesh.metal != null) mesh.metal.render(poses, vertices, light, overlay);
            ModelPart lamp = mesh.lamps[tone.ordinal()];
            if (lamp != null) lamp.render(poses, vertices, tone == Tone.OFF ? light : LightTexture.FULL_BRIGHT, overlay);
        };
    }
}
