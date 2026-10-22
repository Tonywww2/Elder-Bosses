package com.tonywww.elder_bosses.platforms.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.phys.AABB;

/** Only world bounds constrain summoning; terrain, fluids and support do not. */
public final class PlatformArenaSummonSpace {
    private PlatformArenaSummonSpace() {}

    public static Failure check(ServerLevel level, Entity boss) {
        AABB space = boss.getBoundingBox();
        if (!level.getWorldBorder().isWithinBounds(space)) {
            return new Failure("border", boss.blockPosition());
        }
        return checkHeight(level, space);
    }

    public static Failure checkHeight(LevelHeightAccessor level, AABB space) {
        BlockPos feet = BlockPos.containing(space.getCenter().x, space.minY, space.getCenter().z);
        if (space.minY < level.getMinBuildHeight() || space.maxY > level.getMaxBuildHeight()) {
            return new Failure("height", feet);
        }
        return null;
    }

    public record Failure(String reason, BlockPos position) {
        public Component message() {
            return Component.translatable("message.elder_bosses.summon_blocked." + reason,
                    position.toShortString());
        }
    }
}
