package com.tonywww.elder_bosses.client.indicator;

/** Shared warning clock, in game ticks. All shape and position updates use the original attack clock. */
public record IndicatorProgress(double fill, boolean red) {
    // The translucent brown backing of the artwork needs extra contrast over dark arena blocks.
    public static final int WARM_RGB = 0xCB721C;
    public static final int RED_RGB = 0xED4026;
    public static final IndicatorProgress ACTIVE = new IndicatorProgress(1, false);
    static final IndicatorProgress EMPTY = new IndicatorProgress(0, false);
    static final IndicatorProgress READY = new IndicatorProgress(1, true);

    public boolean active() {
        return fill >= 1 && !red;
    }

    public static IndicatorProgress sample(double now, double start, double impact) {
        if (now >= impact) return ACTIVE;
        if (now < start) return EMPTY;
        // Reserve roughly the final fifth for the solid red warning. A one-tick tell starts red.
        double windup = impact - start;
        double hold = Math.min(5, Math.max(1, Math.round(windup / 5)));
        double advance = windup - hold;
        if (advance <= 0 || now >= impact - hold) return READY;
        return new IndicatorProgress((now - start) / advance, false);
    }
}
