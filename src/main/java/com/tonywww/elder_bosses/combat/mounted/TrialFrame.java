package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** One authoritative action start and its world-space anchors, also sent to late trackers. */
record TrialFrame(Move move, long start, Vec3 arena, Vec3 origin, Vec3 center, Vec3 forward, Vec3 aim,
                  Vec3 initialFacing, byte[] relayLift) {
    static final TrialFrame EMPTY = new TrialFrame(Move.IDLE, 0, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, new Vec3(0, 0, 1));

    TrialFrame(Move move, long start, Vec3 arena, Vec3 origin, Vec3 center, Vec3 forward) {
        this(move, start, arena, origin, center, forward, center);
    }

    TrialFrame(Move move, long start, Vec3 arena, Vec3 origin, Vec3 center, Vec3 forward, Vec3 aim) {
        this(move, start, arena, origin, center, forward, aim, forward);
    }

    TrialFrame(Move move, long start, Vec3 arena, Vec3 origin, Vec3 center, Vec3 forward, Vec3 aim, Vec3 initialFacing) {
        this(move, start, arena, origin, center, forward, aim, initialFacing, RelayPath.FLAT);
    }

    TrialFrame split(Move chain, Vec3 heading) {
        return new TrialFrame(chain, start, arena, origin, center, heading);
    }

    float tick(long gameTime, float partial) {
        return Math.max(0, gameTime - start + partial);
    }

    float phase(long gameTime, float partial) {
        return MountedPattern.phase(move, tick(gameTime, partial));
    }

    Vec3 rider(float phase) {
        return MountedPattern.rider(origin, center, forward, move, phase);
    }

    Vec3 mount(float phase) {
        return MountedPattern.horse(center, forward, phase);
    }

    Vec3 relayRider(float tick) {
        return RelayPath.rider(origin, center, initialFacing, tick);
    }

    Vec3 relayFacing(float tick) {
        if (tick <= RelayPath.LAUNCH) return initialFacing;
        if (tick >= RelayPath.RETURN || origin.equals(center)) return forward;
        return aim.subtract(relayRider(tick)).multiply(1, 0, 1).normalize();
    }

    Vec3 relayPosition(float tick) {
        return RelayPath.position(origin, center, aim, tick, relayLift);
    }

    Vec3 landing(float tick) {
        double t = Math.min(1, Math.max(0, tick / MountedPattern.duration(Move.LANDING)));
        return origin.lerp(center, t * t);
    }

    CompoundTag encode() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Move", move.name());
        tag.putLong("Start", start);
        write(tag, "Arena", arena);
        write(tag, "Origin", origin);
        write(tag, "Center", center);
        write(tag, "Forward", forward);
        if (!aim.equals(center)) write(tag, "Aim", aim);
        if (!initialFacing.equals(forward)) write(tag, "Initial", initialFacing);
        if (relayLift.length != 0) tag.putByteArray("Lift", relayLift);
        return tag;
    }

    static TrialFrame decode(CompoundTag tag) {
        if (tag.isEmpty()) return EMPTY;
        Move move = Move.valueOf(tag.getString("Move"));
        Vec3 center = read(tag, "Center");
        Vec3 forward = read(tag, "Forward");
        return new TrialFrame(move, tag.getLong("Start"), read(tag, "Arena"), read(tag, "Origin"), center,
                forward, tag.contains("AimX") ? read(tag, "Aim") : center,
                tag.contains("InitialX") ? read(tag, "Initial") : forward, tag.contains("Lift") ? tag.getByteArray("Lift") : RelayPath.FLAT);
    }

    private static void write(CompoundTag tag, String key, Vec3 position) {
        tag.putDouble(key + "X", position.x);
        tag.putDouble(key + "Y", position.y);
        tag.putDouble(key + "Z", position.z);
    }

    private static Vec3 read(CompoundTag tag, String key) {
        return new Vec3(tag.getDouble(key + "X"), tag.getDouble(key + "Y"), tag.getDouble(key + "Z"));
    }
}
