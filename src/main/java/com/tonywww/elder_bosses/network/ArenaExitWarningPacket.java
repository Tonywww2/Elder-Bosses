package com.tonywww.elder_bosses.network;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/** Private to a player outside the encounter, or near the edge of one without an arena.
 * Zero remaining ticks dismisses this boss's warning. */
public record ArenaExitWarningPacket(UUID boss, Vec3 center, double radius, double minY, double maxY, int remainingTicks) {
    public ArenaExitWarningPacket {
        Objects.requireNonNull(boss);
        if (remainingTicks < 0 || remainingTicks > NetworkLimits.MAX_TICKS
                || !Double.isFinite(center.lengthSqr()) || !Double.isFinite(radius)
                || radius < 0 || (remainingTicks > 0 && radius == 0)
                || !Double.isFinite(minY) || !Double.isFinite(maxY) || minY > maxY) {
            throw new IllegalArgumentException("Invalid arena exit warning");
        }
    }

    public static ArenaExitWarningPacket hide(UUID boss) {
        return new ArenaExitWarningPacket(boss, Vec3.ZERO, 0, 0, 0, 0);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeUUID(boss);
        buffer.writeVarInt(remainingTicks);
        if (remainingTicks == 0) return;
        buffer.writeDouble(center.x);
        buffer.writeDouble(center.y);
        buffer.writeDouble(center.z);
        buffer.writeDouble(radius);
        buffer.writeDouble(minY);
        buffer.writeDouble(maxY);
    }

    public static ArenaExitWarningPacket read(FriendlyByteBuf buffer) {
        UUID boss = buffer.readUUID();
        int remainingTicks = buffer.readVarInt();
        if (remainingTicks == 0) return hide(boss);
        Vec3 center = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        return new ArenaExitWarningPacket(boss, center, buffer.readDouble(), buffer.readDouble(),
                buffer.readDouble(), remainingTicks);
    }
}
