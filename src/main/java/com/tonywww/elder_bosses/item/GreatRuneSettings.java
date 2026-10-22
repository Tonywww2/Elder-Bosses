package com.tonywww.elder_bosses.item;

public record GreatRuneSettings(int defaultActiveLimit, double radahnHealthBonus,
        double radahnDamageBonus, int rallyWindowTicks, double rallyRatio,
        double tameHealth, boolean tamingEnabled) {
    public static final GreatRuneSettings DEFAULT = new GreatRuneSettings(1, .15, .15, 80, .5, 1, true);
    public GreatRuneSettings {
        if (defaultActiveLimit < 1 || defaultActiveLimit > 128 || rallyWindowTicks < 1 || rallyWindowTicks > 1200
                || !valid(radahnHealthBonus, 10) || !valid(radahnDamageBonus, 10)
                || !valid(rallyRatio, 10) || !Double.isFinite(tameHealth) || tameHealth < 1 || tameHealth > 1024)
            throw new IllegalArgumentException("Invalid great rune settings");
    }
    private static boolean valid(double value, double max) { return Double.isFinite(value) && value >= 0 && value <= max; }
}
