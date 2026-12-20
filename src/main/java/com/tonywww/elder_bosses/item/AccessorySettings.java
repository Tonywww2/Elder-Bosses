package com.tonywww.elder_bosses.item;

import java.util.List;

/** Server-authoritative values for functional accessories and the winged helm. */
public record AccessorySettings(double bladeAttackSpeed, int comboHits, int comboDurationTicks,
        List<Double> comboDamageBonuses, double helmRotCapacity, double helmRotDamageReduction,
        double greatswordStaggerBonus, double gravityChance, int gravityCooldownTicks,
        double gravityRadius, double gravityDamageRatio, int gravitySlowLevel, int gravitySlowTicks,
        double circletHolyResistanceBonus, double circletHolyDamageRatio) {
    public static final AccessorySettings DEFAULT = new AccessorySettings(.10, 4, 50,
        List.of(.10, .15, .20, .25), 40, .50, .15, .30, 200, 6, 1, 2, 40, 60, .05);

    public AccessorySettings {
        comboDamageBonuses = List.copyOf(comboDamageBonuses);
        if (comboDamageBonuses.size() != 4) throw new IllegalArgumentException("Combo requires four levels");
        range(bladeAttackSpeed, 0, 10); range(comboHits, 1, 1024); range(comboDurationTicks, 1, 12000);
        for (double bonus : comboDamageBonuses) range(bonus, 0, 10);
        range(helmRotCapacity, 0, 1_000_000); range(helmRotDamageReduction, 0, 1);
        range(greatswordStaggerBonus, 0, 10); range(gravityChance, 0, 1);
        range(gravityCooldownTicks, 0, 12000); range(gravityRadius, .1, 64);
        range(gravityDamageRatio, 0, 10); range(gravitySlowLevel, 1, 256); range(gravitySlowTicks, 1, 12000);
        range(circletHolyResistanceBonus, 0, 1_000_000); range(circletHolyDamageRatio, 0, 10);
    }

    public double comboBonus(int amplifier) { return comboDamageBonuses.get(Math.max(0, Math.min(3, amplifier))); }
    private static void range(double value, double min, double max) {
        if (!Double.isFinite(value) || value < min || value > max) throw new IllegalArgumentException("Invalid accessory value: " + value);
    }
}
