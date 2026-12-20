package com.tonywww.elder_bosses.item;

public record GreatRuneSettings(int defaultActiveLimit, double radahnHealthBonus,
        double radahnDamageBonus, int rallyWindowTicks, double rallyRatio,
        int rallyIntervalTicks, double rallyPerSecondFlat, double rallyPerSecondHealthRatio,
        double tameHealth, boolean tamingEnabled) {
    public static final GreatRuneSettings DEFAULT = new GreatRuneSettings(1, .15, .15, 80, .5, 5, 5, .25, 1, true);
    public GreatRuneSettings {
        if (defaultActiveLimit < 1 || defaultActiveLimit > 128 || rallyWindowTicks < 1 || rallyWindowTicks > 1200
                || rallyIntervalTicks < 0 || rallyIntervalTicks > 1200
                || !valid(radahnHealthBonus, 10) || !valid(radahnDamageBonus, 10) || !valid(rallyRatio, 10)
                || !valid(rallyPerSecondFlat, 1_000_000) || !valid(rallyPerSecondHealthRatio, 10)
                || !Double.isFinite(tameHealth) || tameHealth < 1 || tameHealth > 1024)
            throw new IllegalArgumentException("Invalid great rune settings");
    }
    /** Most rally health converted into healing within any one second (20 ticks). */
    public double rallyPerSecondLimit(double maxHealth) {
        return rallyPerSecondFlat + rallyPerSecondHealthRatio * Math.max(0, maxHealth);
    }
    private static boolean valid(double value, double max) { return Double.isFinite(value) && value >= 0 && value <= max; }
}
