package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.TrialTactics.Situation;
import java.util.EnumMap;

/** Timing is in the retargeted clips' server ticks, independent of render rate. */
final class TrialCombo {
    static final int MAX_CHAIN = 5;

    record Intent(Move move, Move then) {
        static final Intent NONE = new Intent(Move.IDLE);
        Intent(Move move) { this(move, Move.IDLE); }
    }

    // Observation can occur during a hit. Switching must wait for all
    // strikes (and, for the fan, its final travelling wave) to finish.
    record Window(int observe, int handoff) {}
    private static final EnumMap<Move, Window> WINDOWS = new EnumMap<>(Move.class);
    static {
        WINDOWS.put(Move.SWEEP, new Window(19, 23));
        WINDOWS.put(Move.BACKSWING, new Window(16, 21));
        WINDOWS.put(Move.SLAM, new Window(33, 37));
        WINDOWS.put(Move.CRUSH, new Window(36, 40));
        WINDOWS.put(Move.GLIDE, new Window(34, 38));
        WINDOWS.put(Move.CLOSE_GLIDE, new Window(27, 31));
        WINDOWS.put(Move.HOOK, new Window(21, 25));
        WINDOWS.put(Move.RELAY, new Window(84, 88));
        WINDOWS.put(Move.CHASE, new Window(39, 40));
        WINDOWS.put(Move.CUTBACK, new Window(44, 45));
        WINDOWS.put(Move.BREAKOUT, new Window(32, 36));
        WINDOWS.put(Move.REENTRY, new Window(44, 46));
        WINDOWS.put(Move.RETURN_CUT, new Window(40, 44));
        WINDOWS.put(Move.FAN, new Window(62, 66));
        WINDOWS.put(Move.WHEEL, new Window(27, 30));
        // Retain the mod's optional return after the mounted throw.
        WINDOWS.put(Move.RUSH_THROW, new Window(52, 56));
    }

    private TrialCombo() {}

    static Window window(Move move) { return WINDOWS.get(move); }

    // Conservative equivalents of protected recovery (5039). Unlisted
    // actions cannot be interrupted by damage, including split and spells.
    static boolean canReact(Move move, int tick) {
        return switch (move) {
            case IDLE, APPROACH -> true;
            case GALLOP -> tick >= 10 && tick <= 36;
            case SWEEP, HOOK -> tick >= 29;
            case BACKSWING -> tick >= 31;
            case SLAM -> tick >= 39;
            case CRUSH -> tick >= 53;
            case COUNTER -> tick >= 26;
            case WIDE_COUNTER, PUNISH, SPIT -> tick >= 37;
            case WHIRL -> tick >= 77;
            case STOMP, REVERSE_SWEEP -> tick >= 40;
            default -> false;
        };
    }

    // Only continuations authored as parts of one attack bypass its group cooldown.
    static boolean continuation(Move current, Move next) {
        return switch (current) {
            case SWEEP -> next == Move.BACKSWING;
            case BACKSWING -> next == Move.CHASE;
            case GLIDE, CLOSE_GLIDE -> next == Move.CUTBACK;
            case SLAM, CRUSH -> next == Move.PUNISH;
            case BREAKOUT -> next == Move.REENTRY;
            default -> false;
        };
    }

    static Intent observe(Move current, Move followUp, Situation s, TrialTactics tactics,
                          int tick, double roll, boolean magic) {
        double d = s.rangeUnits();
        Move choice = switch (current) {
            case SWEEP -> {
                if (d <= 7.5 && s.leftArc()) yield Move.BACKSWING;
                yield d <= 8.5 && !s.front(120) ? Move.BREAKOUT : Move.IDLE;
            }
            case BACKSWING -> {
                if (d >= 10.5 || !s.leftArc()) yield Move.IDLE;
                double chase = (d < 5 ? 0.30 : 0.70) - (s.guarding() ? 0.15 : 0);
                yield roll < chase || !tactics.ready(Move.CRUSH, tick) ? Move.CHASE : Move.CRUSH;
            }
            case SLAM, CRUSH -> d <= 7.5 && s.leftArc() ? Move.PUNISH : Move.IDLE;
            case GLIDE, CLOSE_GLIDE -> d >= 15 ? Move.HOOK : d >= 2.5 ? Move.CUTBACK : Move.IDLE;
            case HOOK, RUSH_THROW -> d >= 4 && d < 17 ? Move.RETURN_CUT : Move.IDLE;
            case BREAKOUT -> d >= 2 && d < 17 ? Move.REENTRY : Move.IDLE;
            case RETURN_CUT -> Move.WHEEL;
            case CHASE, CUTBACK, REENTRY -> !s.front(90) && (!s.ghost() || tactics.waveRecent(tick))
                    ? Move.WHEEL : Move.GALLOP;
            case RELAY -> {
                if (d < 10 || d >= 50 || d < 25 && !s.front(120)) yield Move.IDLE;
                if (magic && tactics.canCast(Move.FAN, tick)) yield Move.FAN;
                yield d < 25 ? Move.HOOK : Move.IDLE;
            }
            case FAN, WHEEL -> followUp;
            default -> Move.IDLE;
        };
        if (current == Move.RELAY && choice == Move.FAN && d < 25) return new Intent(choice, Move.HOOK);
        return new Intent(choice);
    }

    static Intent gallop(Situation s, TrialTactics tactics, int tick, double roll, boolean magic) {
        double d = s.rangeUnits();
        if (d >= 10 && magic && !tactics.waveRecent(tick) && tactics.canCast(Move.PULSE, tick)
                && !s.front(90)) return new Intent(Move.WHEEL, Move.PULSE);
        if (d < 5.5) {
            if (s.angle() >= 0) return new Intent(roll < 0.85 ? Move.SLAM : Move.WHIRL);
            return new Intent(roll < 0.85 ? Move.BREAKOUT : Move.SPIT);
        }
        if (d < 10.5 && s.front(120)) return new Intent(Move.GLIDE);
        if (d < 24.5 && s.front(60)) {
            if (s.splitAllowed() && !tactics.splitRecent(tick) && tactics.ready(Move.SPLIT, tick))
                return new Intent(Move.SPLIT);
            return pursuit(tactics, tick, magic);
        }
        return Intent.NONE;
    }

    static Intent counter(Situation s, TrialTactics tactics, int tick, double roll, boolean magic) {
        double d = s.rangeUnits();
        if (d >= 25.5) return Intent.NONE;
        if (d >= 9.5) {
            if (!s.front(d >= 12.5 ? 135 : 90)) return new Intent(Move.GALLOP);
            if (s.splitAllowed() && !tactics.splitRecent(tick) && tactics.ready(Move.SPLIT, tick))
                return new Intent(Move.SPLIT);
            return d < 12.5 ? new Intent(Move.GLIDE) : pursuit(tactics, tick, magic);
        }
        if (d >= 4.5) {
            if (s.front(120)) return new Intent(s.angle() >= -45 ? Move.SWEEP : Move.SPIT);
            return new Intent(roll < 0.7 ? Move.SWEEP : Move.WHIRL);
        }
        if (s.front(45)) return new Intent(roll < 0.7 ? Move.SLAM : Move.CLOSE_GLIDE);
        if (s.angle() < -45 && s.front(135)) return new Intent(roll < 0.7 ? Move.STOMP : Move.BREAKOUT);
        return new Intent(roll < 0.7 ? Move.STOMP : Move.COUNTER);
    }

    private static Intent pursuit(TrialTactics tactics, int tick, boolean magic) {
        return magic && tactics.canCast(Move.FAN, tick)
                ? new Intent(Move.FAN, Move.HOOK) : new Intent(Move.HOOK);
    }
}
