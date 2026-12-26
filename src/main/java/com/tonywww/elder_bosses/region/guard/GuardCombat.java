package com.tonywww.elder_bosses.region.guard;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** Owns one cast. A post cannot change target or inherit another post's warning mid-attack. */
final class GuardCombat {
    private final RegionGuardEntity guard;
    private final GuardStrikes strikes;
    private UUID target;
    private boolean released, specialNext;
    private long readyAt, overturnedUntil;

    GuardCombat(RegionGuardEntity guard) {
        this.guard = guard;
        this.strikes = new GuardStrikes(guard);
    }

    GuardMove nextMove() {
        if (guard.operatingBallista()) return GuardMove.BALLISTA;
        return specialNext ? guard.kind().special : guard.kind().normal;
    }

    static Vec3 horizontal(Vec3 vec) { return new Vec3(vec.x, 0, vec.z).normalize(); }

    boolean detect(ServerPlayer player, GuardMove move) {
        Vec3 delta = player.position().subtract(guard.position());
        double range = move.ranged() ? move.reach : 8;
        if (delta.lengthSqr() > range * range || Math.abs(delta.y) > (move.ranged() ? 8 : 3)) return false;
        if (move.ranged() && delta.y > 2 && delta.y > delta.horizontalDistance()) return false;
        if ((move == GuardMove.SEED || move == GuardMove.BALLISTA)
                && horizontal(delta).dot(guard.postFacing()) < .5) return false;
        return guard.hasLineOfSight(player);
    }

    /** Only consult loaded neighbours when a guard wants to act. No per-world maps to leak across unload. */
    boolean available(ServerLevel level, GuardMove move, ServerPlayer player) {
        int occupied = 0;
        for (var other : level.getEntitiesOfClass(RegionGuardEntity.class, guard.bounds().inflate(25, 8, 25))) {
            if (other == guard || !other.isAlive()) continue;
            GuardCombat combat = other.combat;
            GuardMove cast = other.moveInProgress();
            if (cast == null || !other.bounds().intersects(guard.bounds())) continue;
            if (cast == GuardMove.SALUTE && other.encounterId().equals(guard.encounterId())) return false;
            if (cast.ranged() != move.ranged()) continue;
            if (!move.ranged() && player.getUUID().equals(combat.target)
                    && Math.abs(cast.impact - other.elapsed() - move.impact) < 10) return false;
            if (!combat.released || combat.strikes.inFlight()) {
                if (++occupied >= (move.ranged() ? 1 : 2)) return false;
            }
        }
        return true;
    }

    boolean start(ServerLevel level, ServerPlayer player, GuardMove move) {
        if (!aim(level, move, player)) return false;
        guard.halt();
        target = player.getUUID();
        released = false;
        guard.beginMove(move);
        readyAt = level.getGameTime() + move.impact + move.recovery;
        guard.playSound(switch (move) {
            case SHUTTLE, SEED, STORM, LIGHTNING -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case BOLT, BALLISTA -> SoundEvents.WOODEN_TRAPDOOR_OPEN;
            case CHAIN -> SoundEvents.BELL_BLOCK;
            case SCISSORS, STITCH -> SoundEvents.SHEEP_SHEAR;
            case DIVE, GALE -> SoundEvents.VEX_CHARGE;
            case SALUTE, YOKE -> SoundEvents.IRON_GOLEM_STEP;
            case WEDGE, POUNCE -> SoundEvents.SCULK_CLICKING;
            default -> SoundEvents.CHAIN_PLACE;
        }, .85F, guard.kind().elite() ? .72F : 1.2F);
        return true;
    }

    private boolean aim(ServerLevel level, GuardMove move, ServerPlayer player) {
        Vec3 point = move.form == GuardMove.Form.SHOT ? player.getBoundingBox().getCenter() : player.position();
        if (move == GuardMove.DIVE || move.form == GuardMove.Form.STORM) {
            point = strikes.floor(level, point);
            if (point == null) return false;
            if (move == GuardMove.DIVE && !strikes.wideLanding(level, point)) return false;
        }
        if (move.ranged() && !strikes.clearAim(level, move, point)) return false;
        guard.face(point);
        guard.aimAt(point);
        return true;
    }

    boolean tick(ServerLevel level) {
        long now = level.getGameTime();
        strikes.tick(level);
        GuardMove move = guard.moveInProgress();
        if (move == null || released) {
            if (now < readyAt || strikes.inFlight()) return true;
            if (move != null || readyAt != 0) {
                guard.clearMove();
                readyAt = 0;
                target = null;
            }
            return false;
        }
        long elapsed = guard.elapsed();
        if (!(level.getPlayerByUUID(target) instanceof ServerPlayer player) || !guard.eligible(level, player)
                || elapsed <= move.lock && (!detect(player, move) || !aim(level, move, player))) {
            cancel(move.recovery);
            return true;
        }
        guard.halt();
        guard.face(guard.aimPoint());
        if (elapsed == 7 && (move == GuardMove.BOLT || move == GuardMove.BALLISTA)) {
            guard.playSound(SoundEvents.WOODEN_TRAPDOOR_OPEN, .75F, 1.45F);
        }
        if (elapsed < move.impact) return true;
        if (move.ranged() && (!strikes.clearAim(level, move, guard.aimPoint()) || !guard.hasLineOfSight(player))) {
            cancel(move.recovery);
            return true;
        }
        released = true;
        if (move.form != GuardMove.Form.CALL) specialNext = !specialNext;
        int penalty = strikes.release(level, move);
        if (penalty > 0) {
            readyAt += penalty;
            if (move == GuardMove.WEDGE) {
                overturnedUntil = readyAt;
                guard.stagger();
            }
        }
        return true;
    }

    boolean overturned() { return guard.level().getGameTime() < overturnedUntil; }

    void onHurt(double front) {
        GuardMove move = guard.moveInProgress();
        if (move == null || released || guard.elapsed() >= move.interruptEnd) return;
        boolean vulnerable = switch (move) {
            case POUNCE -> front > .15;
            case THRUST, GALE -> front < .4;
            case RIME -> front < -.35;
            case CHAIN -> Math.abs(front) < .8;
            case ROOTS -> front > .4;
            default -> true;
        };
        if (vulnerable) interrupt(move.recovery);
    }

    void interrupt(int recovery) {
        cancel(recovery);
        guard.stagger();
        if (guard.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CRIT, guard.getX(), guard.getY(.73), guard.getZ(), 8,
                    .23, .15, .23, .13);
        }
    }

    private void cancel(int recovery) {
        guard.halt();
        guard.clearMove();
        strikes.cancelShot();
        target = null;
        readyAt = guard.level().getGameTime() + recovery;
    }

    void reset() {
        cancel(0);
        strikes.reset();
        specialNext = false;
        overturnedUntil = 0;
    }

    void save(CompoundTag tag) {
        tag.putBoolean("Alternate", specialNext);
        tag.putLong("ReadyAt", readyAt);
        tag.putLong("Overturned", overturnedUntil);
    }

    void load(CompoundTag tag) {
        // Preserve recovery and the next variant. Never resolve an unseen, pre-unload attack.
        guard.clearMove();
        strikes.reset();
        specialNext = tag.getBoolean("Alternate");
        readyAt = tag.getLong("ReadyAt");
        overturnedUntil = tag.getLong("Overturned");
        if (overturned()) guard.stagger();
    }
}
