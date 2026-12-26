package com.tonywww.elder_bosses.region.guard;

/** Server ticks from the beginning of the visible animation. Interrupt ends are exclusive. */
public enum GuardMove {
    POUNCE(Form.DASH, 10, 16, 18, 10, 3, .70),
    YOKE(Form.SWEEP, 12, 18, 20, 12, 2.5, 1),
    DIVE(Form.DASH, 12, 22, 24, 12, 5, .85),
    SKIM(Form.DASH, 10, 16, 16, 10, 3, .60),
    SHUTTLE(Form.SHOT, 16, 26, 32, 26, 16, .90),
    THRUST(Form.LINE, 14, 22, 26, 14, 4, 1.25),
    STORM(Form.STORM, 12, 32, 30, 20, 16, 1.15),
    LIGHTNING(Form.STORM, 12, 32, 30, 32, 16, .90),
    RIME(Form.LINE, 16, 28, 30, 16, 5, 1.10),
    GALE(Form.SWEEP, 18, 30, 32, 18, 4, 1.05),

    SCISSORS(Form.DASH, 10, 16, 22, 10, 3, .85),
    BOLT(Form.SHOT, 14, 26, 38, 20, 16, .80),
    WEDGE(Form.DASH, 12, 18, 24, 12, 4, .90),
    SEED(Form.SHOT, 18, 30, 44, 24, 16, .70),
    RULER(Form.LINE, 9, 16, 20, 9, 3, 1),
    STITCH(Form.LINE, 12, 18, 26, 14, 2, .65),
    CHAIN(Form.LINE, 16, 28, 34, 16, 5, 1.35),
    ROOTS(Form.SWEEP, 18, 32, 40, 18, 4, 1.20),
    BALLISTA(Form.SHOT, 20, 36, 60, 30, 24, 1.25),
    ALARM(Form.CALL, 0, 24, 12, 24, 8, 0),
    SALUTE(Form.CALL, 0, 20, 0, 0, 8, 0);

    public enum Form { DASH, SWEEP, SHOT, LINE, STORM, CALL }

    public final Form form;
    public final int lock, impact, recovery, interruptEnd;
    public final double reach, multiplier;

    GuardMove(Form form, int lock, int impact, int recovery, int interruptEnd, double reach, double multiplier) {
        this.form = form;
        this.lock = lock;
        this.impact = impact;
        this.recovery = recovery;
        this.interruptEnd = interruptEnd;
        this.reach = reach;
        this.multiplier = multiplier;
    }

    public boolean ranged() {
        return form == Form.SHOT || form == Form.STORM;
    }

    public boolean special() {
        return this == BALLISTA || this == RIME || this == GALE || this == STORM
                || this == ALARM || this == SALUTE;
    }

    public double velocity() {
        return switch (this) {
            case SEED -> .48;
            case SHUTTLE -> 1.05;
            case BALLISTA -> 2.1;
            default -> 1.4;
        };
    }
}
