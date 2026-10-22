package com.tonywww.elder_bosses.platforms.arena;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Save successful command placements through the same chunk records as world generation. */
public final class PlatformArenaCommandPlacement {
    private PlatformArenaCommandPlacement() {}

    public static void register(ServerLevel level, StructureStart start) {
        if (!start.isValid() || !(start.getStructure() instanceof PlatformArenaStructure
                || start.getStructure() instanceof PlatformMaleniaArenaStructure)) return;
        var structure = start.getStructure();
        var origin = start.getChunkPos();
        var originChunk = level.getChunk(origin.x, origin.z);
        originChunk.setStartForStructure(structure, start);
        originChunk.setUnsaved(true);
        var bounds = start.getBoundingBox();
        for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
            for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
                var chunk = level.getChunk(x, z);
                chunk.addReferenceForStructure(structure, origin.toLong());
                chunk.setUnsaved(true);
            }
        }
    }
}
