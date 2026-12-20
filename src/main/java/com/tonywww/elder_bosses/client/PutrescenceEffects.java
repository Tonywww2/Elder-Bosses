package com.tonywww.elder_bosses.client;

import com.tonywww.elder_bosses.combat.mounted.TrialSurface;
import com.tonywww.elder_bosses.network.PutrescenceEffectPacket;
import com.tonywww.elder_bosses.network.PutrescenceEffectPacket.Kind;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** One impact packet per cast. Vanilla particles handle lighting, frustum and particle settings. */
public final class PutrescenceEffects {
    private static final DustParticleOptions MUD = new DustParticleOptions(new Vector3f(.19F, .17F, .32F), .94F);
    private static final DustParticleOptions BONE = new DustParticleOptions(new Vector3f(.96F, .93F, .83F), .62F);
    private static final DustParticleOptions ICE = new DustParticleOptions(new Vector3f(.47F, .77F, 1F), .74F);
    private static final DustParticleOptions AMBER = new DustParticleOptions(new Vector3f(1F, .71F, .26F), .64F);
    private static final Int2IntOpenHashMap CONTACTS = new Int2IntOpenHashMap();
    private static final int MAX_CASTS = 6;
    private static final List<PutrescenceEffects> ACTIVE = new ArrayList<>(MAX_CASTS);

    private final PutrescenceEffectPacket cast;
    private final Vec3 origin;
    private final float yaw;
    private int age;

    private PutrescenceEffects(PutrescenceEffectPacket cast) {
        this.cast = cast;
        this.origin = cast.origin();
        this.yaw = cast.yaw() * Mth.DEG_TO_RAD;
    }

    public static void receive(PutrescenceEffectPacket packet) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return;
        Vec3 eye = client.player.position();
        double distance = eye.distanceToSqr(packet.origin());
        double range = 32 + packet.radius();
        if (distance > range * range) return;
        if (packet.kind().contact()) {
            contact(client.level, packet, distance);
            return;
        }
        // Keep nearby cues readable even if several other players cast at once.
        if (ACTIVE.size() >= MAX_CASTS) {
            int replace = -1;
            for (int i = 0; i < ACTIVE.size(); i++) {
                double other = eye.distanceToSqr(ACTIVE.get(i).origin);
                if (other >= distance) {
                    replace = i;
                    distance = other;
                }
            }
            if (replace < 0) return;
            ACTIVE.remove(replace);
        }
        ACTIVE.add(new PutrescenceEffects(packet));
    }

    public static void clear() {
        ACTIVE.clear();
        CONTACTS.clear();
    }

    public static void tick() {
        CONTACTS.clear();
        if (ACTIVE.isEmpty()) return;
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null) {
            clear();
            return;
        }
        if (client.isPaused()) return;
        int budget = Math.min(36, 96 / ACTIVE.size());
        for (int i = ACTIVE.size() - 1; i >= 0; i--) {
            var effect = ACTIVE.get(i);
            int points = effect.origin.distanceToSqr(client.player.position()) > 18 * 18 ? budget / 2 : budget;
            if (effect.advance(client.level, points)) ACTIVE.remove(i);
        }
    }

    /** A resolved hit is an immediate burst, separate from the longer player spell animations. */
    private static void contact(ClientLevel level, PutrescenceEffectPacket packet, double distanceSq) {
        var config = ElderBossesCommonConfig.VALUES.skillVfx();
        if (!config.enabled() || distanceSq > config.renderDistance() * config.renderDistance()) return;
        int remaining = config.particleBudgetPerBossPerTick() - CONTACTS.get(packet.emitterId());
        if (remaining <= 0) return;
        Kind kind = packet.kind();
        int points = Math.min(remaining, distanceSq > 18 * 18 ? 4 : kind == Kind.HEAVY_HIT ? 12 : 8);
        CONTACTS.addTo(packet.emitterId(), points);
        Vec3 at = packet.origin();
        float yaw = packet.yaw() * Mth.DEG_TO_RAD;
        float nx = -Mth.sin(yaw), nz = Mth.cos(yaw);
        for (int i = 0; i < points; i++) {
            float angle = i * 2.4F;
            double reach = packet.radius() * (.28 + .20 * (i % 4));
            double side = Mth.sin(angle) * reach;
            double y = Mth.cos(angle) * reach;
            double out = .05;
            double lift = .04 + y * .19;
            ParticleOptions particle;
            switch (kind) {
                case SHIELD_HIT -> {
                    particle = i % 3 == 0 ? ParticleTypes.ELECTRIC_SPARK : i % 2 == 0 ? BONE : AMBER;
                    out = .12;
                }
                case FROST_HIT -> {
                    particle = i % 3 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : i % 2 == 0 ? ICE : ParticleTypes.SNOWFLAKE;
                    lift = .04 + Math.abs(y) * .21;
                    y *= .4;
                }
                case MUD_HIT -> {
                    particle = i % 3 == 0 ? ICE : MUD;
                    lift = .05 + Math.abs(y) * .28;
                    y *= .45;
                    out = -.06;
                }
                case HEAVY_HIT -> {
                    particle = i % 3 == 0 ? ParticleTypes.CRIT : i % 2 == 0 ? BONE : MUD;
                    side *= .55;
                    lift -= .08;
                }
                case BLADE_HIT -> {
                    particle = i % 3 == 0 ? ParticleTypes.CRIT : i % 2 == 0 ? BONE : ICE;
                    y = side * .56;
                }
                default -> throw new IllegalArgumentException("Not a knight contact");
            }
            level.addParticle(particle, at.x + nz * side, at.y + y, at.z - nx * side,
                    nx * out + nz * side * .28, lift, nz * out - nx * side * .28);
        }
    }

    private boolean advance(ClientLevel level, int points) {
        age++;
        switch (cast.kind()) {
            case VORTEX -> {
                vortex(level, points);
                return age >= PutrescenceEffectPacket.WAVE_TICKS;
            }
            case CHOP -> chop(level, points);
            case SLASH_LEFT, SLASH_RIGHT -> diagonal(level, points);
        }
        return age >= 4;
    }

    private void chop(ClientLevel level, int points) {
        if (age == 1) {
            // A full overhead crescent on contact, with a dark broken spine behind its cutting edge.
            int steps = points * 2 / 3;
            for (int i = 0; i < steps; i++) {
                float a = Mth.HALF_PI * i / (steps - 1);
                double d = .52 + (cast.radius() - .52) * Mth.sin(a);
                double x = origin.x - Mth.sin(yaw) * d, z = origin.z + Mth.cos(yaw) * d;
                double y = origin.y + .12 + 2.83 * Mth.cos(a);
                level.addParticle(i % 3 == 0 ? ICE : BONE, x, y, z, 0, -.08, 0);
                if ((i & 1) == 0) level.addParticle(MUD, x + Mth.sin(yaw) * .13, y - .12,
                        z - Mth.cos(yaw) * .13, 0, -.05, 0);
            }
            return;
        }
        // Split the splash to both sides of the blade, all the way to the cone edges.
        int steps = Math.min(6, points / 2);
        for (int i = 0; i < steps; i++) {
            float offset = (age - 2 + (float) i / (steps - 1)) * Mth.PI / 12;
            double r = cast.radius() - .12 * (i % 3);
            for (int side = -1; side <= 1; side += 2) {
                float a = yaw + side * offset;
                double x = origin.x - Mth.sin(a) * r, z = origin.z + Mth.cos(a) * r;
                double y = TrialSurface.height(level, x, z, origin.y);
                if (Double.isFinite(y)) level.addParticle(i == 0 ? ParticleTypes.SOUL_FIRE_FLAME : i % 2 == 0 ? MUD : ICE,
                        x, y + .09, z, -.05 * Mth.sin(a), .04, .05 * Mth.cos(a));
            }
        }
    }

    private void diagonal(ClientLevel level, int points) {
        // Cross the same forward cone in opposite directions, then leave a short muddy wake.
        float side = cast.kind() == Kind.SLASH_LEFT ? -1 : 1;
        int count = age == 1 ? points : Math.min(points, 12);
        for (int i = 0; i < count; i++) {
            float t = i / (float) Math.max(1, count - 1);
            float a = yaw + side * (t - .5F) * Mth.HALF_PI;
            double r = cast.radius() * (.78 + .22 * Mth.sin(t * Mth.PI)) - (age - 1) * .11;
            double x = origin.x - Mth.sin(a) * r, z = origin.z + Mth.cos(a) * r;
            double y = origin.y + 2.18 - 1.75 * t - .1 * (age - 1);
            level.addParticle(age == 1 ? (i % 4 == 0 ? ICE : BONE) : i < 2 ? ParticleTypes.SOUL_FIRE_FLAME : MUD,
                    x, y, z, -.06 * side * Mth.cos(a), -.045, -.06 * side * Mth.sin(a));
        }
    }

    private void vortex(ClientLevel level, int points) {
        // Three curled arms share the server's expanding front, with dark silt trailing the fire.
        double front = cast.radius() * age / PutrescenceEffectPacket.WAVE_TICKS;
        int samples = Math.min(points / 3, 3 + Mth.ceil(front));
        for (int arm = 0; arm < 3; arm++) {
            float head = yaw + arm * Mth.TWO_PI / 3 + age * .38F;
            for (int i = 0; i < samples; i++) {
                float t = (float) i / samples;
                float a = head - 1.85F * t;
                double r = front - Math.min(1.45, front * .58) * t * t;
                double x = origin.x - Mth.sin(a) * r, z = origin.z + Mth.cos(a) * r;
                double floor = TrialSurface.height(level, x, z, origin.y);
                if (!Double.isFinite(floor)) continue;
                double y = floor + .08 + .19 * (1 - t);
                level.addParticle(i == 0 ? ParticleTypes.SOUL_FIRE_FLAME : i == 1 ? BONE : i % 2 == 0 ? ICE : MUD,
                        x, y, z, -.055 * Mth.cos(a), i == 0 ? .052 : .01, -.055 * Mth.sin(a));
            }
        }
    }
}
