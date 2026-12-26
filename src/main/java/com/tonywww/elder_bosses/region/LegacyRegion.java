package com.tonywww.elder_bosses.region;

import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Local coordinates are in blocks, identical for every copy. Only X and Z are translated. */
public enum LegacyRegion {
    TOWER("enir_ilim", "belurat_gateway", "promised_consort_arena", new BlockPos(136,345,-248)),
    TREE("haligtree", "ordina_gateway", "malenia_arena", new BlockPos(184,-30,40));

    public static final int MIN_Y = -128;
    public static final int HEIGHT = 640;
    public final ResourceKey<Level> dimension;
    public final String gateway;
    public final String arena;
    public final BlockPos core;

    LegacyRegion(String dimension, String gateway, String arena, BlockPos core) {
        this.dimension = ResourceKey.create(Registries.DIMENSION, PlatformResourceLocation.id(dimension));
        this.gateway = gateway;
        this.arena = arena;
        this.core = core;
    }

    public static LegacyRegion in(Level level) {
        return level.dimension() == TOWER.dimension ? TOWER : level.dimension() == TREE.dimension ? TREE : null;
    }

    public static LegacyRegion named(String name) {
        if (TOWER.dimension.location().getPath().equals(name)) return TOWER;
        if (TREE.dimension.location().getPath().equals(name)) return TREE;
        throw new IllegalArgumentException("Unknown legacy region " + name);
    }

    public boolean inSnowTown(int x, int z) {
        return this == TREE && x >= -2512 && x < -2256 && z >= 104 && z < 376;
    }

    public boolean contains(int x, int z) {
        return (x >= -528 && x < 528 && z >= -432 && z < 432) || inSnowTown(x, z);
    }
}
