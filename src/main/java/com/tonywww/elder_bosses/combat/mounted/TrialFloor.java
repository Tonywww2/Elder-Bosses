package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.distance;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Route selection and preflight use the same footprints as actual movement. */
final class TrialFloor {
    private final MountedTrialEntity rider;
    private final Level level;

    TrialFloor(MountedTrialEntity rider) {
        this.rider = rider;
        this.level = rider.level();
    }

    private boolean available(AABB box) {
        return box.minY >= level.getMinBuildHeight() && box.maxY <= level.getMaxBuildHeight()
                && level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                && level.getWorldBorder().isWithinBounds(box.minX, box.minZ)
                && level.getWorldBorder().isWithinBounds(box.maxX, box.maxZ);
    }

    private boolean clear(AABB box) {
        return available(box) && !level.getBlockCollisions(rider, box.deflate(0.001)).iterator().hasNext();
    }

    private boolean inside(Vec3 point, double radius) {
        double limit = MountedTrialEntity.ARENA_RADIUS - radius;
        return point.subtract(rider.arena()).horizontalDistanceSqr() <= limit * limit;
    }

    /** Sweep horizontally on the higher plane and check the vertical leg on the lower side. */
    private boolean traverse(Vec3 from, Vec3 to, double radius, double height) {
        double top = Math.max(from.y, to.y);
        if (!clear(new AABB(from.x, top, from.z, to.x, top + height, to.z).inflate(radius, 0, radius))) return false;
        if (from.y == to.y) return true;
        Vec3 low = from.y < to.y ? from : to;
        return clear(new AABB(low.x, low.y, low.z, low.x, top + height, low.z).inflate(radius, 0, radius));
    }

    private Vec3 grounded(Vec3 from, Vec3 target, double width, double height, double footprint) {
        double radius = width * 0.5;
        if (!inside(target, radius)) return null;
        int steps = from == null ? 1 : Math.max(1, (int) Math.ceil(target.subtract(from).horizontalDistance() / 0.45));
        Vec3 last = from;
        for (int n = 1; n <= steps; n++) {
            Vec3 at = n == steps ? target : from.lerp(target, n / (double) steps);
            Vec3 point;
            if (last == null) {
                point = TrialSurface.stand(level, at, rider.arena().y, footprint);
                if (point == null) return null;
                last = point;
            } else {
                double y = TrialSurface.step(level, at.x, at.z, rider.arena().y, footprint, last.y);
                if (!Double.isFinite(y)) return null;
                point = new Vec3(at.x, y, at.z);
            }
            if (!traverse(last, point, radius, height)) return null;
            last = point;
        }
        return last;
    }

    Vec3 walk(Vec3 from, Vec3 target) {
        return grounded(from, target, rider.getBbWidth(), rider.getBbHeight(), rider.getBbWidth());
    }

    TrialFrame planWheel(Vec3 initial, Vec3 target) {
        Vec3 start = rider.position();
        double sign = MountedTechnique.turn(initial, target) < 0 ? -1 : 1;
        for (int side = 0; side < 2; side++) {
            Vec3 facing = initial.yRot((float) Math.toRadians(side == 0 ? 176 * sign : -176 * sign));
            Vec3 step = start;
            for (int tick = 1; tick <= MountedPattern.duration(Move.WHEEL); tick++) {
                step = walk(step, MountedTechnique.wheelPosition(start, initial, facing, tick));
                if (step == null) break;
            }
            if (step != null) return new TrialFrame(Move.WHEEL, level.getGameTime(), rider.arena(),
                    start, start, facing, step, initial);
        }
        return null;
    }

    /** Check every future footfall before advertising a charge. Recheck each actual step on the live clock. */
    Vec3 plan(Move move, Vec3 facing, double distance, int preferred) {
        Vec3 start = rider.position();
        int attempts = switch (move) {
            case HOOK, STOMP, RUSH_THROW, REVERSE_SWEEP -> 1;
            default -> 4;
        };
        for (int i = 0; i < attempts; i++) {
            int side = i % 2 == 0 ? preferred : -preferred;
            Vec3 end = destination(move, start, facing, distance, side, i >= 2);
            if (!inside(end, rider.getBbWidth() * 0.5)) continue;
            Vec3 step = start;
            for (int tick = 1; tick <= MountedPattern.duration(move); tick++) {
                Vec3 proposed = MountedTechnique.position(move, start, end, tick);
                if (sameColumn(step, proposed)) continue;
                step = walk(step, proposed);
                if (step == null) break;
            }
            if (step != null) return step;
        }
        return null;
    }

    static Vec3 destination(Move move, Vec3 start, Vec3 facing, double range, int side, boolean shortPath) {
        Vec3 across = new Vec3(facing.z, 0, -facing.x).scale(side);
        return switch (move) {
            case HOOK -> start.add(facing.scale(Math.max(0, range - distance(2))));
            case REVERSE_SWEEP -> start.add(facing.scale(Math.max(0, range - distance(3.8))));
            case STOMP, RUSH_THROW -> start.add(facing.scale(Math.max(0, range - distance(1.5))));
            case CHASE -> start.add(facing.scale(range - distance(shortPath ? 1.2 : 0.45)))
                    .add(across.scale(distance(shortPath ? 0.35 : 0.65)));
            case BREAKOUT, REENTRY -> start.add(facing.scale(range + distance(shortPath ? 0 : 4)))
                    .add(across.scale(distance(shortPath ? 1.1 : 1.9)));
            case GLIDE, CUTBACK, CLOSE_GLIDE, RETURN_CUT -> start.add(facing.scale(range + distance(shortPath ? 0 : 3.25)))
                    .add(across.scale(distance(shortPath ? 0.65 : 1.15)));
            case ORBIT -> {
                double turn = Math.min(Math.toRadians(70), distance(shortPath ? 3.5 : 6.0) / Math.max(1, range));
                yield start.add(facing.scale(range * (1 - Math.cos(turn))))
                        .add(across.scale(range * Math.sin(turn)));
            }
            case RETREAT -> start.add(facing.scale(distance(shortPath ? -1.5 : -3.7))).add(across.scale(distance(1.8)));
            default -> throw new IllegalArgumentException("No riding route for " + move);
        };
    }

    boolean canEscape(LivingEntity target, Vec3 opening) {
        // The player can stand on a lower stair even if the rider would already straddle the next one.
        double width = target.getBbWidth();
        Vec3 ground = TrialSurface.stand(level, target.position(), rider.arena().y, width);
        return ground != null && grounded(ground, opening, width, target.getBbHeight(), width) != null;
    }

    Vec3 mountStep(Vec3 from, Vec3 target) {
        // The horse and rider need the same support when they share the saddle on ticks 111–113.
        return grounded(from, target, TrialMountEntity.FOOTPRINT, TrialMountEntity.HEIGHT, rider.getBbWidth());
    }

    /** Drop straight down only if the complete body fits between the interrupted jump and floor. */
    Vec3 landing(Vec3 from) {
        Vec3 ground = walk(null, from);
        if (ground == null || ground.y > from.y) return null;
        double radius = rider.getBbWidth() * 0.5;
        return clear(new AABB(ground, from.add(0, rider.getBbHeight(), 0)).inflate(radius, 0, radius))
                ? ground : null;
    }

    Vec3 riderStep(Vec3 from, TrialFrame frame, float phase) {
        Vec3 next = frame.rider(phase);
        if (phase > 28) return walk(from, next);
        double radius = rider.getBbWidth() * 0.5;
        if (!inside(next, radius) || !traverse(from, next, radius, rider.getBbHeight())) return null;
        if (phase == 28) {
            double y = TrialSurface.step(level, next.x, next.z, rider.arena().y, rider.getBbWidth(), next.y);
            if (!Double.isFinite(y) || Math.abs(y - next.y) > .001) return null;
        }
        return next;
    }

    /** Keep the landing fixed. Change the heading before discarding the return pass. */
    TrialFrame lock(TrialFrame initial) {
        Vec3 delta = initial.center().subtract(initial.arena()).multiply(1, 0, 1);
        Vec3 straight = initial.forward();
        Vec3 tangent = MountedPattern.tangent(initial.arena(), initial.center(), straight);
        Vec3 radial = delta.lengthSqr() < 0.01 ? straight : delta.normalize();
        Vec3[] directions = delta.lengthSqr() > distance(18) * distance(18)
                ? new Vec3[]{tangent, straight, radial, radial.scale(-1)}
                : new Vec3[]{straight, tangent, new Vec3(-straight.z, 0, straight.x)};
        if (initial.move() == Move.SPLIT) {
            for (Vec3 heading : directions) {
                TrialFrame candidate = initial.split(Move.SPLIT, heading);
                if (fits(candidate)) return candidate;
            }
        }
        for (Vec3 heading : directions) {
            TrialFrame candidate = initial.split(Move.SHORT_SPLIT, heading);
            if (fits(candidate)) return candidate;
        }
        return null;
    }

    private boolean fits(TrialFrame frame) {
        int lanes = frame.move() == Move.SPLIT ? 2 : 1;
        for (int lane = 0; lane < lanes; lane++) {
            if (!inside(MountedPattern.laneStart(frame.center(), frame.forward(), lane), TrialMountEntity.FOOTPRINT / 2)
                    || !inside(MountedPattern.laneEnd(frame.center(), frame.forward(), lane), TrialMountEntity.FOOTPRINT / 2)) return false;
        }
        return fitsFrom(frame, frame.origin(), 13);
    }

    // Recheck only the unannounced pass, without replaying the jump or first charge.
    boolean canReturn(TrialFrame frame) {
        return fitsFrom(frame, rider.position(), 64);
    }

    private boolean fitsFrom(TrialFrame frame, Vec3 previous, int start) {
        Vec3 horse = null;
        for (int tick = start; tick <= MountedPattern.duration(frame.move()) - 22; tick++) {
            float phase = MountedPattern.phase(frame.move(), tick);
            Vec3 point = frame.rider(phase);
            if (phase <= 28 || !sameColumn(point, previous)) {
                previous = riderStep(previous, frame, phase);
                if (previous == null) return false;
            }
            if (MountedPattern.horseVisible(phase)) {
                Vec3 next = frame.mount(phase);
                if (horse == null || !sameColumn(next, horse)) {
                    horse = mountStep(horse, next);
                    if (horse == null) return false;
                }
            } else {
                horse = null;
            }
        }
        return true;
    }

    private static boolean sameColumn(Vec3 a, Vec3 b) {
        return a.x == b.x && a.z == b.z;
    }

    boolean relayClear(Vec3 from, Vec3 to) {
        return inside(to, RelayPath.RADIUS) && clear(new AABB(from, to).inflate(RelayPath.RADIUS));
    }

    /** Lock the casting foot, the receiving foot and both arcs in one action frame. */
    TrialFrame planRelay(Vec3 aim, boolean requireRetreat) {
        Vec3 start = rider.position();
        Vec3 offset = aim.subtract(start).multiply(1, 0, 1);
        if (offset.lengthSqr() < .01) return null;
        Vec3 facing = offset.normalize();
        Vec3 side = new Vec3(facing.z, 0, -facing.x);
        if (side.dot(rider.arena().subtract(start)) < 0) side = side.scale(-1);
        // Try both sides at full then reduced stride. Only an ordinary cast may stand still.
        double back = distance(requireRetreat ? 3.7 : 1.8);
        for (int i = 0; i < 4; i++) {
            double stride = i < 2 ? 1 : .5;
            Vec3 end = start.subtract(facing.scale(back * stride))
                    .add(side.scale(distance(3) * stride * (i % 2 == 0 ? 1 : -1)));
            if (!inside(end, rider.getBbWidth() * .5)) continue;
            Vec3 step = start;
            for (int tick = RelayPath.LAUNCH + 1; tick <= RelayPath.RETURN; tick++) {
                step = walk(step, RelayPath.rider(start, end, facing, tick));
                if (step == null) break;
            }
            if (step == null) continue;
            TrialFrame route = relayRoute(start, step, aim, facing);
            if (route != null) return route;
        }
        return requireRetreat ? null : relayRoute(start, start, aim, facing);
    }

    /** Raise the wheel just enough to clear low treads. Walls and low ceilings still block it. */
    private TrialFrame relayRoute(Vec3 start, Vec3 catchPoint, Vec3 aim, Vec3 initialFacing) {
        Vec3 facing = aim.subtract(catchPoint).multiply(1, 0, 1).normalize();
        TrialFrame route = new TrialFrame(Move.RELAY, level.getGameTime(), rider.arena(), start,
                catchPoint, facing, aim, initialFacing);
        byte[] lift = new byte[RelayPath.SAMPLES];
        boolean adjusted = false;
        Vec3 last = route.relayPosition(RelayPath.LAUNCH);
        if (!inside(last, RelayPath.RADIUS)) return null;
        for (int i = 1; i < lift.length; i++) {
            int tick = RelayPath.LAUNCH + i;
            if (!RelayPath.active(tick)) continue;
            Vec3 next = route.relayPosition(tick);
            AABB box = new AABB(last, next).inflate(RelayPath.RADIUS);
            if (!inside(next, RelayPath.RADIUS) || !available(box)) return null;
            AABB swept = box.deflate(.001);
            for (var obstacle : level.getBlockCollisions(rider, swept)) {
                for (AABB part : obstacle.toAabbs()) {
                    if (!part.intersects(swept)) continue;
                    double rise = part.maxY - box.minY;
                    if (rise > TrialSurface.STEP + .001) return null;
                    int offset = (int) Math.ceil(rise * 32);
                    lift[i - 1] = (byte) Math.max(lift[i - 1], offset);
                    lift[i] = (byte) Math.max(lift[i], offset);
                    adjusted = true;
                }
            }
            last = next;
        }
        if (!adjusted) return route;
        // Keep the hover stationary and ease in and out of each rise over several ticks.
        int a = RelayPath.ARRIVE - RelayPath.LAUNCH, b = RelayPath.RETURN - RelayPath.LAUNCH;
        for (int i = 1; i < lift.length; i++) lift[i] = (byte) Math.max(lift[i], lift[i - 1] - (i > a && i <= b ? 0 : 10));
        for (int i = lift.length - 2; i >= 0; i--) lift[i] = (byte) Math.max(lift[i], lift[i + 1] - (i >= a && i < b ? 0 : 10));
        route = new TrialFrame(Move.RELAY, route.start(), route.arena(), start, catchPoint, facing, aim, initialFacing, lift);
        last = route.relayPosition(RelayPath.LAUNCH);
        for (int tick = RelayPath.LAUNCH + 1; tick <= RelayPath.CATCH; tick++) {
            if (!RelayPath.active(tick)) continue;
            Vec3 next = route.relayPosition(tick);
            if (!relayClear(last, next)) return null;
            last = next;
        }
        return route;
    }
}
