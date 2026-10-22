package com.tonywww.elder_bosses.arena;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

public final class PromisedConsortArenaBinding {
    private static final double COMBAT_CENTER_GATE_OFFSET = 5.0;
    private final CompoundTag metadata;
    private final BlockPos origin;
    private final Rotation rotation;
    private final java.util.List<PromisedConsortArenaLayout.Volume> protectedVolumes;
    private final Vec3 logicalCenter;
    private final float logicalYaw;

    public PromisedConsortArenaBinding(CompoundTag metadata) {
        if (metadata.getBoolean("LogicalOnly")) {
            logicalCenter = new Vec3(metadata.getDouble("CenterX"), metadata.getDouble("CenterY"), metadata.getDouble("CenterZ"));
            logicalYaw = metadata.getFloat("Yaw");
            if (metadata.getInt("Format") != 1 || !Double.isFinite(logicalCenter.x)
                    || !Double.isFinite(logicalCenter.y) || !Double.isFinite(logicalCenter.z) || !Float.isFinite(logicalYaw)) {
                throw new IllegalArgumentException("Invalid logical arena binding");
            }
            this.metadata = metadata.copy();
            origin = BlockPos.containing(logicalCenter);
            rotation = Rotation.NONE;
            protectedVolumes = java.util.List.of();
            return;
        }
        logicalCenter = null;
        logicalYaw = 0;
        if (metadata.getInt("Format") != 1 || !metadata.contains("Origin", Tag.TAG_LONG)
                || !metadata.contains("Rotation", Tag.TAG_STRING) || metadata.getString("RootHash").isEmpty()) {
            throw new IllegalArgumentException("Invalid arena binding metadata");
        }
        this.metadata = new CompoundTag();
        for (String key : Set.of("Format","Origin","Rotation","RootHash","Anchors","Volumes")) {
            var value = metadata.get(key);
            if (value != null) this.metadata.put(key,value.copy());
        }
        origin = BlockPos.of(metadata.getLong("Origin"));
        rotation = Rotation.valueOf(metadata.getString("Rotation"));
        var protectedList=new java.util.ArrayList<PromisedConsortArenaLayout.Volume>();
        var volumes=metadata.getCompound("Volumes");
        for(String name:volumes.getAllKeys()) if(name.startsWith("protected_")) {
            var bounds=volumes.getCompound(name);
            protectedList.add(new PromisedConsortArenaLayout.Volume(BlockPos.of(bounds.getLong("Minimum")),BlockPos.of(bounds.getLong("Maximum"))));
        }
        protectedVolumes=java.util.List.copyOf(protectedList);
        var anchors = metadata.getCompound("Anchors");
        for (String anchor : Set.of("arena_origin", "arena_center", "boss_spawn", "phase_return",
                "meteor_departure", "player_entry", "fog_gate", "summon_altar")) {
            if (!anchors.contains(anchor, Tag.TAG_LONG)) throw new IllegalArgumentException("Missing arena anchor: " + anchor);
        }
        if (anchors.getLong("arena_origin") != BlockPos.ZERO.asLong()) throw new IllegalArgumentException("Invalid local arena origin");
    }

    public BlockPos origin() {
        return origin;
    }

    /** Entity-owned combat bounds only: no templates, structure lease, altar or block writes. */
    public static PromisedConsortArenaBinding logical(Vec3 center, float yaw) {
        var data = new CompoundTag();
        data.putInt("Format", 1);
        data.putBoolean("LogicalOnly", true);
        data.putDouble("CenterX", center.x);
        data.putDouble("CenterY", center.y);
        data.putDouble("CenterZ", center.z);
        data.putFloat("Yaw", yaw);
        return new PromisedConsortArenaBinding(data);
    }

    public boolean logicalOnly() { return logicalCenter != null; }

    public Rotation rotation() {
        return rotation;
    }
    public boolean protectsBlock(BlockPos world) {
        Rotation inverse=switch(rotation) {case CLOCKWISE_90->Rotation.COUNTERCLOCKWISE_90;case COUNTERCLOCKWISE_90->Rotation.CLOCKWISE_90;default->rotation;};
        BlockPos local=world.subtract(origin).rotate(inverse);
        for(var volume:protectedVolumes) if(local.getX()>=volume.minimum().getX() && local.getX()<=volume.maximum().getX()
                && local.getY()>=volume.minimum().getY() && local.getY()<=volume.maximum().getY()
                && local.getZ()>=volume.minimum().getZ() && local.getZ()<=volume.maximum().getZ()) return true;
        return false;
    }

    public BlockPos anchor(String name) {
        if (logicalOnly()) return BlockPos.containing(standingAnchor(name));
        var anchors = metadata.getCompound("Anchors");
        if (name.equals("meteor_default_impact") && !anchors.contains(name, Tag.TAG_LONG)) name = "arena_center";
        if (!anchors.contains(name, Tag.TAG_LONG)) throw new IllegalArgumentException("Missing arena anchor: " + name);
        return origin.offset(BlockPos.of(anchors.getLong(name)).rotate(rotation));
    }

    public Vec3 standingAnchor(String name) {
        if (logicalOnly()) {
            return switch (name) {
                case "arena_origin", "arena_center", "boss_spawn", "phase_return", "meteor_departure", "meteor_default_impact" -> logicalCenter;
                default -> throw new IllegalArgumentException("Logical arena has no structure anchor: " + name);
            };
        }
        var position = anchor(name);
        return new Vec3(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
    }

    public Vec3 dormantPosition() {
        return standingAnchor("boss_spawn");
    }

    /** The door lies 10% farther from the arena center than the platform anchor. */
    public Vec3 divineGatePosition() {
        if (logicalOnly()) {
            double yaw = Math.toRadians(logicalYaw);
            // Cinematic presentation point; there is no physical gate to build or protect.
            return logicalCenter.add(Math.sin(yaw) * 8, 0, -Math.cos(yaw) * 8);
        }
        Vec3 spawn=dormantPosition();
        return spawn.add(spawn.subtract(standingAnchor("arena_center")).multiply(.1,0,.1));
    }

    /** Shift the logical battle center toward the gate without moving structure anchors. */
    public Vec3 combatCenter() {
        if (logicalOnly()) return logicalCenter;
        Vec3 center = standingAnchor("arena_center");
        Vec3 towardGate = divineGatePosition().subtract(center).multiply(1, 0, 1).normalize();
        return center.add(towardGate.scale(COMBAT_CENTER_GATE_OFFSET));
    }

    public float dormantYaw() {
        if (logicalOnly()) return logicalYaw;
        Vec3 towardCenter = standingAnchor("arena_center").subtract(dormantPosition());
        return (float) Math.toDegrees(Math.atan2(-towardCenter.x, towardCenter.z));
    }

    public float yaw() {
        return dormantYaw();
    }

    public CompoundTag save() {
        return metadata.copy();
    }
}
