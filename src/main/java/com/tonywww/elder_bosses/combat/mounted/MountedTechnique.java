package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.distance;
import static com.tonywww.elder_bosses.combat.mounted.MountedDamage.*;
import static com.tonywww.elder_bosses.combat.mounted.MountedRanges.Key.*;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import java.util.EnumMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Shared warning windows, physical attack footprints and movement in the trial's local clock. */
public final class MountedTechnique {
    // The lifted muzzle converges onto the same player-height line after the wind-up.
    public static final double SPIT_HEIGHT = 1.45;
    private static final double SPIT_START = distance(1.6);

    /** [start, end) in ticks. A sector uses radians, a fixed line uses reach, a charge sweeps its own path. */
    public record Strike(int segment, int start, int end, double radius, double halfAngle, double reach,
                         MountedDamage damage) {
        public boolean sector() { return halfAngle > 0; }
        public boolean line() { return reach > 0; }
        public boolean path() { return !sector() && !line(); }
        public boolean hoof() { return damage == STOMP; }
    }

    private MountedTechnique() {}

    static EnumMap<Move, Strike[]> build(MountedRanges h) {
        var attacks = new EnumMap<Move, Strike[]>(Move.class);
        add(attacks, Move.SWEEP, arc(0, 17, h.get(SWEEP_RADIUS), h.get(SWEEP_HALF_ANGLE), SWEEP));
        add(attacks, Move.BACKSWING, arc(0, 15, h.get(BACKSWING_RADIUS), h.get(BACKSWING_HALF_ANGLE), BACKSWING));
        add(attacks, Move.CHASE, rush(18, 27, h.get(CHASE_RADIUS), CHASE));
        add(attacks, Move.SLAM, line(0, 25, 29, h.get(SLAM_RADIUS), h.get(SLAM_REACH), SLAM));
        add(attacks, Move.CRUSH, arc(0, 14, h.get(SWEEP_RADIUS), h.get(SWEEP_HALF_ANGLE), CRUSH),
                line(1, 32, 36, h.get(CRUSH_RADIUS), h.get(CRUSH_REACH), CRUSH));
        add(attacks, Move.COUNTER, arc(0, 15, h.get(COUNTER_RADIUS), h.get(COUNTER_HALF_ANGLE), COUNTER));
        add(attacks, Move.WIDE_COUNTER, arc(0, 27, h.get(WIDE_COUNTER_RADIUS), h.get(WIDE_COUNTER_HALF_ANGLE), WIDE_COUNTER));
        add(attacks, Move.GLIDE, rush(21, 33, h.get(GLIDE_RADIUS), GLIDE));
        add(attacks, Move.CUTBACK, rush(17, 29, h.get(CUTBACK_RADIUS), CUTBACK));
        add(attacks, Move.HOOK, arc(0, 18, h.get(HOOK_RADIUS), h.get(HOOK_HALF_ANGLE), HOOK));
        add(attacks, Move.SPIT, line(0, 22, 28, h.get(SPIT_RADIUS), h.get(SPIT_REACH), SPIT));
        // 3011 and 3016 share B235 at the forehoof. A230 has no positive hit slots.
        add(attacks, Move.RUSH_THROW, rush(20, 35, h.get(RUSH_THROW_RADIUS), RUSH_THROW),
                arc(1, 43, h.get(STOMP_RADIUS), 180, STOMP));
        add(attacks, Move.STOMP, arc(0, 23, h.get(STOMP_RADIUS), 180, STOMP));
        add(attacks, Move.REVERSE_SWEEP, arc(0, 25, h.get(WIDE_COUNTER_RADIUS), h.get(WIDE_COUNTER_HALF_ANGLE), WIDE_COUNTER));
        add(attacks, Move.CLOSE_GLIDE, rush(17, 27, h.get(GLIDE_RADIUS), GLIDE));
        add(attacks, Move.RETURN_CUT, rush(16, 28, h.get(CUTBACK_RADIUS), CUTBACK));
        add(attacks, Move.PUNISH, line(0, 18, 22, h.get(PUNISH_RADIUS), h.get(PUNISH_REACH), PUNISH));
        add(attacks, Move.BREAKOUT, rush(18, 30, h.get(BREAKOUT_RADIUS), BREAKOUT));
        add(attacks, Move.REENTRY, rush(18, 30, h.get(REENTRY_RADIUS), REENTRY));
        add(attacks, Move.WHIRL, arc(0, 27, h.get(WHIRL_FIRST_RADIUS), h.get(WHIRL_FIRST_HALF_ANGLE), WHIRL_FIRST),
                arc(1, 43, h.get(WHIRL_SECOND_RADIUS), h.get(WHIRL_SECOND_HALF_ANGLE), WHIRL_SECOND),
                arc(2, 60, h.get(WHIRL_FINISH_RADIUS), h.get(WHIRL_FINISH_HALF_ANGLE), WHIRL_FINISH));
        return attacks;
    }

    private static void add(EnumMap<Move, Strike[]> attacks, Move move, Strike... strikes) {
        attacks.put(move, strikes);
    }

    private static Strike arc(int id, int start, double radius, double degrees, MountedDamage damage) {
        return new Strike(id, start, start + 4, radius, Math.toRadians(degrees), 0, damage);
    }

    private static Strike rush(int start, int end, double radius, MountedDamage damage) {
        return new Strike(0, start, end, radius, 0, 0, damage);
    }

    private static Strike line(int id, int start, int end, double radius, double reach, MountedDamage damage) {
        return new Strike(id, start, end, radius, 0, reach, damage);
    }

    public static boolean handles(Move move) {
        return strike(move, 0) != null || move == Move.ORBIT || move == Move.RETREAT || move == Move.TURN;
    }

    public static boolean travels(Move move) {
        Strike first = strike(move, 0);
        return advanceBeforeHit(move) || move == Move.ORBIT || move == Move.RETREAT
                || first != null && first.path();
    }

    public static boolean advanceBeforeHit(Move move) {
        return move == Move.HOOK || move == Move.STOMP || move == Move.REVERSE_SWEEP;
    }

    /** Animation poses and the movement clock only need the authored timing. */
    public static Strike strike(Move move, int tick) {
        return MountedRanges.DEFAULTS.strike(move, tick);
    }

    public static boolean active(Move move, int tick) {
        Strike strike = strike(move, tick);
        return strike != null && tick >= strike.start();
    }

    /** Swept strikes move from start-1 to end-1. The hook finishes its approach before contact. */
    public static Vec3 position(Move move, Vec3 origin, Vec3 aim, float tick) {
        if (!travels(move)) return origin;
        int start = 0;
        int end = MountedPattern.duration(move);
        Strike first = strike(move, 0);
        if (first != null) {
            boolean step = advanceBeforeHit(move);
            start = step ? 8 : first.start() - 1;
            end = step ? first.start() : first.end() - 1;
        }
        if (tick <= start) return origin;
        if (tick >= end) return aim;
        double t = (tick - start) / (double) (end - start);
        t = t * t * (3 - 2 * t);
        Vec3 at = origin.lerp(aim, t);
        boolean returning = move == Move.CUTBACK || move == Move.RETURN_CUT;
        if (move != Move.GLIDE && move != Move.CLOSE_GLIDE && !returning && move != Move.ORBIT) return at;
        double dx = aim.x - origin.x, dz = aim.z - origin.z;
        double length = Math.max(1, Math.hypot(dx, dz));
        double bend = move == Move.ORBIT ? Math.min(0.20, distance(2) / length) : Math.min(0.13, distance(1.5) / length);
        double offset = (returning ? -1 : 1) * bend * 4 * t * (1 - t);
        return at.add(dz * offset, 0, -dx * offset);
    }

    // Both the rider and the client use the same circular track. The end heading
    // is just short of a half turn so it unambiguously encodes the chosen side.
    static double turn(Vec3 from, Vec3 to) {
        return Math.atan2(from.z * to.x - from.x * to.z, from.dot(to));
    }

    private static double wheelAngle(Vec3 initial, Vec3 forward, float tick) {
        double t = Math.max(0, Math.min(1, tick / MountedPattern.duration(Move.WHEEL)));
        return turn(initial, forward) * t * t * (3 - 2 * t);
    }

    public static Vec3 wheelFacing(Vec3 initial, Vec3 forward, float tick) {
        return initial.yRot((float) wheelAngle(initial, forward, tick));
    }

    public static Vec3 wheelPosition(Vec3 origin, Vec3 initial, Vec3 forward, float tick) {
        double angle = wheelAngle(initial, forward, tick);
        double radius = distance(1.65);
        Vec3 side = new Vec3(initial.z, 0, -initial.x);
        return origin.add(initial.scale(radius * Math.sin(Math.abs(angle))))
                .add(side.scale(Math.signum(angle) * radius * (1 - Math.cos(angle))));
    }

    /** Shared by the swept hit test, the lane warning and the spray kicked up by the cutting edge. */
    public static Vec3 cuttingEdge(Move move, Vec3 origin, Vec3 aim, float tick) {
        Vec3 at = position(move, origin, aim, tick);
        if (move != Move.RUSH_THROW) return at;
        Strike hit = strike(move, 0);
        double s = Math.max(0, Math.min(1, (tick - hit.start() + 1.0) / (hit.end() - hit.start())));
        // Match 3011's forward arc in model space (24..84..24 px).
        return at.add(aim.subtract(origin).multiply(1, 0, 1).normalize()
                .scale(distance(1.5 + 3.75 * 4 * s * (1 - s))));
    }

    public static Vec3 hoofCenter(Vec3 stance, Vec3 forward) {
        return stance.add(forward.scale(distance(1.5)));
    }

    public static Vec3 lineStart(Move move, Vec3 origin, Vec3 forward) {
        return origin.add(forward.scale(move == Move.SPIT ? SPIT_START : distance(0.8)));
    }

    public static Vec3 lineEnd(Move move, Vec3 origin, Vec3 forward, MountedTrialEntity actor, Strike strike) {
        return lineEnd(move, origin, forward, actor, actor.aim(), strike);
    }

    static Vec3 lineEnd(Move move, Vec3 origin, Vec3 forward, MountedTrialEntity actor, Vec3 aim) {
        return lineEnd(move, origin, forward, actor, aim, actor.hitboxes().strike(move, 0));
    }

    /** Clip the outer cap as well as the centreline. A blocked muzzle gives a zero-length line. */
    private static Vec3 lineEnd(Move move, Vec3 origin, Vec3 forward, MountedTrialEntity actor, Vec3 aim, Strike strike) {
        double reach = strike.reach();
        double slope = 0;
        if (move == Move.SPIT) {
            Vec3 source = origin.add(0, SPIT_HEIGHT, 0);
            double range = Math.max(SPIT_START, aim.subtract(origin).horizontalDistance());
            slope = Math.max(-.6, Math.min(.6, (aim.y - origin.y) / range));
            Vec3 far = source.add(forward.add(0, slope, 0).scale(reach + strike.radius()));
            HitResult hit = ray(actor, source, far);
            if (hit.getType() != HitResult.Type.MISS) {
                reach = hit.getLocation().subtract(source).horizontalDistance() - strike.radius();
                if (reach <= SPIT_START) return lineStart(move, origin, forward);
            }
        }
        return origin.add(forward.add(0, slope, 0).scale(reach));
    }

    static boolean sprayReaches(Entity actor, Vec3 origin, Entity target) {
        Vec3 source = origin.add(0, SPIT_HEIGHT, 0);
        Vec3 point = target.position().add(0, Math.min(SPIT_HEIGHT, target.getBbHeight() * 0.8), 0);
        return ray(actor, source, point).getType() == HitResult.Type.MISS;
    }

    /** Following the target's ground must not let a melee hit pass through a separate storey. */
    static boolean visibleAcrossSlope(Entity actor, Entity target) {
        return ray(actor, actor.getEyePosition(), target.getEyePosition()).getType() == HitResult.Type.MISS;
    }

    private static HitResult ray(Entity actor, Vec3 source, Vec3 end) {
        return actor.level().clip(new ClipContext(source, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, actor));
    }
}
