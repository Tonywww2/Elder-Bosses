package com.tonywww.elder_bosses.region.guard;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;

/** Immutable placement. The dimension's encounter ledger owns casualties, never the chunk. */
record GuardPost(BlockPos home, String kind, String encounter, String id, AABB bounds, float yaw, BlockPos patrol) {
    GuardPost {
        home = home.immutable();
        if (patrol != null) patrol = patrol.immutable();
    }

    boolean managed() { return !id.isEmpty(); }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Home", home.asLong());
        tag.putString("Duty", kind);
        tag.putString("Encounter", encounter);
        tag.putString("Post", id);
        tag.putFloat("Facing", yaw);
        if (patrol != null) tag.putLong("Patrol", patrol.asLong());
        tag.putDouble("MinX", bounds.minX);
        tag.putDouble("MinY", bounds.minY);
        tag.putDouble("MinZ", bounds.minZ);
        tag.putDouble("MaxX", bounds.maxX);
        tag.putDouble("MaxY", bounds.maxY);
        tag.putDouble("MaxZ", bounds.maxZ);
        return tag;
    }

    static GuardPost read(CompoundTag tag) {
        AABB bounds = new AABB(tag.getDouble("MinX"), tag.getDouble("MinY"), tag.getDouble("MinZ"),
                tag.getDouble("MaxX"), tag.getDouble("MaxY"), tag.getDouble("MaxZ"));
        return new GuardPost(BlockPos.of(tag.getLong("Home")), tag.getString("Duty"),
                tag.getString("Encounter"), tag.getString("Post"), bounds, tag.getFloat("Facing"),
                tag.contains("Patrol") ? BlockPos.of(tag.getLong("Patrol")) : null);
    }
}
