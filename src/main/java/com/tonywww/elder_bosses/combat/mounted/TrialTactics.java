package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.platforms.config.MountedTrialSettings;
import net.minecraft.nbt.CompoundTag;

/** One draw per decision, with a small pool of legal alternatives if the floor rejects a path. */
final class TrialTactics {
    private static final int COUNT = Move.values().length;
    private final int[] unlock = new int[COUNT];
    private final int[] reducedUntil = new int[COUNT];
    private final Move[] options = new Move[COUNT];
    private final int[] weights = new int[COUNT];
    private int count;
    private int total;
    private int now;
    private int maneuvers;
    private Move last = Move.IDLE;
    private Move lastWave = Move.IDLE;
    private boolean needsPhysical;
    private int recentSplit, recentWave, reactionDeadline;

    record Situation(double distance, double angle, int nearby, boolean guarding, boolean ghost, boolean splitAllowed) {
        double rangeUnits() { return distance / SCALE; }
        // Positive yaw in Vec3.yRot is the rider's left.
        boolean front(double halfAngle) { return Math.abs(angle) <= halfAngle; }
        boolean leftArc() { return angle >= -45 || angle <= -135; }
    }

    void reset() {
        java.util.Arrays.fill(unlock, 0);
        java.util.Arrays.fill(reducedUntil, 0);
        recentSplit = recentWave = reactionDeadline = 0;
        maneuvers = 0;
        last = lastWave = Move.IDLE;
        needsPhysical = false;
        count = total = 0;
    }

    CompoundTag save(int tick) {
        var data = new CompoundTag();
        var reduced = new CompoundTag();
        for (var move : Move.values()) {
            int remaining = unlock[move.ordinal()] - tick;
            if (remaining > 0) data.putInt(move.name(), remaining);
            int soft = reducedUntil[move.ordinal()] - tick;
            if (soft > 0) reduced.putInt(move.name(), soft);
        }
        data.put("Reduced", reduced);
        data.putInt("RecentSplit", Math.max(0, recentSplit - tick));
        data.putInt("RecentWave", Math.max(0, recentWave - tick));
        data.putInt("Reaction", Math.max(0, reactionDeadline - tick));
        data.putString("Last", last.name());
        data.putString("LastWave", lastWave.name());
        data.putBoolean("NeedsPhysical", needsPhysical);
        data.putInt("Maneuvers", maneuvers);
        return data;
    }

    void restore(CompoundTag data, int tick) {
        reset();
        var reduced = data.getCompound("Reduced");
        recentSplit = tick + data.getInt("RecentSplit");
        recentWave = tick + data.getInt("RecentWave");
        reactionDeadline = tick + data.getInt("Reaction");
        for (var move : Move.values()) {
            if (data.getInt(move.name()) > 0) defer(move, tick + data.getInt(move.name()));
            reducedUntil[move.ordinal()] = tick + reduced.getInt(move.name());
            if (move.name().equals(data.getString("Last"))) last = move;
            if (move.name().equals(data.getString("LastWave"))) lastWave = move;
        }
        needsPhysical = data.getBoolean("NeedsPhysical");
        maneuvers = data.getInt("Maneuvers");
    }

    static boolean maneuver(Move move) {
        return move == Move.ORBIT || move == Move.RETREAT || move == Move.TURN
                || move == Move.GALLOP || move == Move.WHEEL;
    }

    static boolean wave(Move move) {
        return move == Move.PULSE || FrostWave.special(move);
    }

    private static Move group(Move move) {
        return switch (move) {
            case SHORT_SPLIT -> Move.SPLIT;
            case CHASE, BACKSWING -> Move.SWEEP;
            case CRUSH, PUNISH -> Move.SLAM;
            case WIDE_COUNTER, REVERSE_SWEEP -> Move.COUNTER;
            case CUTBACK, CLOSE_GLIDE, RETURN_CUT -> Move.GLIDE;
            case REENTRY -> Move.BREAKOUT;
            case RETREAT -> Move.ORBIT;
            default -> move;
        };
    }

    private static int cooldown(Move move, MountedTrialSettings settings) {
        return switch (group(move)) {
            case SPLIT -> settings.splitCooldownTicks();
            case PULSE -> settings.pulseCooldownTicks();
            case RELAY -> settings.relayCooldownTicks();
            case RUSH_THROW -> settings.rushThrowCooldownTicks();
            case STOMP -> settings.stompCooldownTicks();
            case UNDERTOW -> settings.undertowCooldownTicks();
            case FAN -> settings.fanCooldownTicks();
            case SWEEP -> settings.sweepCooldownTicks();
            case GLIDE -> settings.glideCooldownTicks();
            case SPIT -> settings.spitCooldownTicks();
            case SLAM -> settings.slamCooldownTicks();
            case COUNTER -> settings.counterCooldownTicks();
            case HOOK -> settings.hookCooldownTicks();
            case BREAKOUT -> settings.breakoutCooldownTicks();
            case WHIRL -> settings.whirlCooldownTicks();
            case ORBIT -> settings.orbitCooldownTicks();
            default -> 0;
        };
    }

    boolean ready(Move move, int tick) {
        return tick >= unlock[group(move).ordinal()];
    }

    void defer(Move move, int until) {
        int index = group(move).ordinal();
        unlock[index] = Math.max(unlock[index], until);
    }

    void started(Move move, int tick, MountedTrialSettings settings) {
        if (maneuver(move)) {
            maneuvers++;
        } else {
            maneuvers = 0;
            last = group(move);
            if (wave(move)) {
                lastWave = move;
                needsPhysical = true;
            }
        }
        int cooldown = cooldown(move, settings);
        defer(move, tick + cooldown);
        // The configured cooldown stays a hard minimum. Physical openers
        // return at weight one before recovering their normal weight.
        if (!wave(move) && !maneuver(move) && move != Move.STOMP) {
            reducedUntil[group(move).ordinal()] = tick + cooldown + cooldown / 2;
        }
        if (move == Move.PULSE) defer(Move.UNDERTOW, tick + 200);
        if (move == Move.UNDERTOW) defer(Move.PULSE, tick + 200);
    }

    // Interrupted windups and movement don't pay for a second spell.
    void physicalReleased() { needsPhysical = false; }

    void rememberSplit(int tick) { recentSplit = tick + 1000; }
    void rememberWave(int tick) { recentWave = tick + 1000; }
    boolean splitRecent(int tick) { return tick < recentSplit; }
    boolean waveRecent(int tick) { return tick < recentWave; }

    boolean canCast(Move move, int tick) {
        return !needsPhysical && ready(move, tick);
    }

    // A real hit arms a shared ten-second timer. Further hits can trigger
    // one response, but cannot queue it through a protected animation.
    boolean react(int tick, double range, boolean eligible, double roll) {
        if (tick >= reactionDeadline) {
            reactionDeadline = tick + 200;
            return false;
        }
        if (!eligible || range >= 25.5) return false;
        int elapsed = 200 - (reactionDeadline - tick);
        double chance = Math.min(1, 0.4 + 0.2 * (elapsed / (range >= 7 ? 80 : 40)));
        if (roll >= chance) return false;
        reactionDeadline = tick;
        return true;
    }

    static Move opening(boolean retry, double roll) {
        if (!retry || roll >= 0.75) return Move.SPLIT;
        return roll < 0.375 ? Move.GLIDE : Move.WIDE_COUNTER;
    }

    void prepare(Situation s, int tick, double magicRoll, double magicChance) {
        now = tick;
        count = total = 0;
        double d = s.rangeUnits();
        if (!s.front(135) && maneuvers < 2) {
            if (d <= 4) add(Move.COUNTER, 70);
            add(Move.TURN, d <= 4 ? 30 : 35);
            if (d > 4) add(Move.WHEEL, 25);
            add(Move.GALLOP, d <= 4 ? 10 : 40);
            return;
        }

        // One probability gate per decision, even if a route or escape lane fails.
        if (s.ghost && !needsPhysical && magicRoll < magicChance) {
            if (d >= 1 && d < 16) add(Move.UNDERTOW, d < 4.5 ? 35 : d < 9 ? 20 : 10);
            if (d >= 9) add(Move.FAN, d >= 18 ? 100 : 80);
            if (d >= 9 && d < 28) add(Move.PULSE, d < 16 || d >= 25 ? 30 : 10);
            if (count > 0) return;
        }
        physical(s);
    }

    void physical(Situation s) {
        count = total = 0;
        double d = s.rangeUnits();
        boolean front = s.front(45);
        boolean right = s.angle < -45;
        if (d >= 25) {
            if (s.ghost) add(Move.RUSH_THROW, 80);
            if (maneuvers < 2) add(Move.GALLOP, 20);
        } else if (d >= 16) {
            if (!s.ghost) add(Move.HOOK, d >= 18 ? 80 : 40);
            add(Move.WIDE_COUNTER, d >= 18 ? 15 : 50);
            if (d >= 18) add(Move.GLIDE, 5);
            if (s.splitAllowed) add(Move.SPLIT, d >= 18 ? 50 : 40);
        } else if (d >= 9) {
            add(Move.GLIDE, 60);
            add(Move.BREAKOUT, 10);
            if (s.splitAllowed) add(Move.SPLIT, 40);
        } else if (d >= 4.5) {
            if (!right) add(Move.SWEEP, front ? 50 : 60);
            add(Move.SLAM, (front ? 25 : 20) + (s.guarding ? 15 : 0));
            if (front || right) add(Move.BREAKOUT, right ? 50 : 10);
            if (!front) add(Move.RELAY, 5);
            if (!front && !right && maneuvers < 2) add(Move.ORBIT, 20);
            add(Move.STOMP, right ? 15 : 10);
            add(Move.REVERSE_SWEEP, right ? 10 : 5);
            if (s.splitAllowed) add(Move.SPLIT, 30);
        } else {
            if (front) add(Move.SLAM, s.guarding ? 45 : 30);
            if (right) {
                add(Move.BREAKOUT, 50);
                add(Move.COUNTER, 10);
            } else {
                add(Move.SWEEP, front ? 10 : 25);
                add(Move.WHIRL, (front ? 10 : 35) + (s.nearby >= 2 ? 20 : 0));
            }
            if (!front) add(Move.RELAY, 10);
            add(Move.SPIT, front ? 20 : right ? 5 : 10);
            add(Move.STOMP, right ? 15 : 10);
            add(Move.CLOSE_GLIDE, front ? 20 : 10);
            if (s.splitAllowed) add(Move.SPLIT, 20);
        }
        // Keep moving when every preferred opener is cooling down.
        if (count == 0 && d < 25) {
            if (d >= 6) add(Move.RELAY, 5);
            if (d < 19) add(Move.SPIT, 5);
            if (maneuvers < 2) add(d < 5 ? Move.RETREAT : Move.GALLOP, 5);
        }
    }

    private void add(Move move, int weight) {
        if (group(move) == last || !ready(move, now)) return;
        boolean reduced = now < reducedUntil[group(move).ordinal()]
                && move != Move.REVERSE_SWEEP && move != Move.CLOSE_GLIDE;
        if (move == lastWave || reduced) weight = 1;
        options[count] = move;
        weights[count++] = weight;
        total += weight;
    }

    Move draw(double roll) {
        if (count == 0) return Move.IDLE;
        int ticket = (int) (roll * total);
        int selected = 0;
        while (selected < count - 1 && ticket >= weights[selected]) ticket -= weights[selected++];
        Move result = options[selected];
        total -= weights[selected];
        options[selected] = options[--count];
        weights[selected] = weights[count];
        return result;
    }
}
