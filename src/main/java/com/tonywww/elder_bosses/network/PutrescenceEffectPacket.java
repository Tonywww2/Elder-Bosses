package com.tonywww.elder_bosses.network;

import java.util.Objects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/** Fixed visual anchor for a remembrance skill or a server-confirmed knight contact. */
public record PutrescenceEffectPacket(Kind kind, int emitterId, Vec3 origin, float yaw, float radius) {
    public enum Kind {
        SLASH_LEFT, SLASH_RIGHT, CHOP, VORTEX, BLADE_HIT, HEAVY_HIT, MUD_HIT, FROST_HIT, SHIELD_HIT;

        public boolean contact() {
            return this != CHOP && this != SLASH_LEFT && this != SLASH_RIGHT && this != VORTEX;
        }
    }
    public static final int WAVE_TICKS = 12;

    public PutrescenceEffectPacket {
        Objects.requireNonNull(kind);
        if (!Double.isFinite(origin.lengthSqr()) || !Float.isFinite(yaw) || !(radius > 0 && radius <= 12)) {
            throw new IllegalArgumentException("Invalid putrescence effect");
        }
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeEnum(kind);
        buffer.writeVarInt(emitterId);
        buffer.writeDouble(origin.x);
        buffer.writeDouble(origin.y);
        buffer.writeDouble(origin.z);
        buffer.writeFloat(yaw);
        buffer.writeFloat(radius);
    }

    public static PutrescenceEffectPacket read(FriendlyByteBuf buffer) {
        return new PutrescenceEffectPacket(buffer.readEnum(Kind.class), buffer.readVarInt(),
                new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
                buffer.readFloat(), buffer.readFloat());
    }
}
