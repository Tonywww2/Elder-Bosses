package com.tonywww.elder_bosses.item;

/** Immutable equipment values, loaded once at startup and synchronized to joining clients. */
public record EquipmentSettings(
        Weapon blade, Weapon greatsword, Putrescence putrescence, double needleRotCapacity, double needleHolyResistance,
        AccessorySettings accessories, GreatRuneSettings greatRunes) {
    public static final EquipmentSettings DEFAULT = new EquipmentSettings(
        new Weapon(9.0, 1.6, 2300, 15), new Weapon(12.0, 1.0, 2400, 15),
        new Putrescence(.75, 3.5, 5, 240, 12.0, 6.0, 60, 200),
        40.0, 30.0, AccessorySettings.DEFAULT, GreatRuneSettings.DEFAULT);

    public EquipmentSettings {
        java.util.Objects.requireNonNull(blade);
        java.util.Objects.requireNonNull(greatsword);
        java.util.Objects.requireNonNull(putrescence);
        java.util.Objects.requireNonNull(greatRunes);
        java.util.Objects.requireNonNull(accessories);
        range(needleRotCapacity, 0, 1_000_000);
        range(needleHolyResistance, 0, 1_000_000);
    }

    public record Weapon(double attackDamage, double attackSpeed, int durability, int enchantability) {
        public Weapon {
            range(attackDamage, 1, 1_000_000);
            range(attackSpeed, 0.01, 20);
            range(durability, 1, 1_000_000);
            range(enchantability, 0, 1000);
        }
    }

    public record Putrescence(double chopDamageRatio, double chopRadius, int chopIntervalTicks, int cleaverCooldownTicks,
                              double vortexDamage, double vortexRadius, int vortexSlowTicks, int vortexCooldownTicks) {
        public Putrescence {
            range(chopDamageRatio, 0, 10);
            range(chopRadius, 1, 12);
            range(chopIntervalTicks, 1, 40);
            range(cleaverCooldownTicks, 1, 12000);
            range(vortexDamage, 0, 1_000_000);
            range(vortexRadius, 2, 12);
            range(vortexSlowTicks, 0, 12000);
            range(vortexCooldownTicks, 1, 12000);
        }
    }

    private static void range(double value, double min, double max) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException("Equipment value outside [" + min + ", " + max + "]: " + value);
        }
    }
}
