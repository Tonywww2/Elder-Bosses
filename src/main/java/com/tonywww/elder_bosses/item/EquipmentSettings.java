package com.tonywww.elder_bosses.item;

/** Immutable equipment values, loaded once at startup and synchronized to joining clients. */
public record EquipmentSettings(
        Weapon blade, Weapon greatsword, double needleRotCapacity,
        AccessorySettings accessories, GreatRuneSettings greatRunes) {
    public static final EquipmentSettings DEFAULT = new EquipmentSettings(
        new Weapon(9.0, 1.6, 2300, 15), new Weapon(12.0, 1.0, 2400, 15),
        40.0, AccessorySettings.DEFAULT, GreatRuneSettings.DEFAULT);

    public EquipmentSettings {
        java.util.Objects.requireNonNull(blade);
        java.util.Objects.requireNonNull(greatsword);
        java.util.Objects.requireNonNull(greatRunes);
        java.util.Objects.requireNonNull(accessories);
        range(needleRotCapacity, 0, 1_000_000);
    }

    public record Weapon(double attackDamage, double attackSpeed, int durability, int enchantability) {
        public Weapon {
            range(attackDamage, 1, 1_000_000);
            range(attackSpeed, 0.01, 20);
            range(durability, 1, 1_000_000);
            range(enchantability, 0, 1000);
        }
    }

    private static void range(double value, double min, double max) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException("Equipment value outside [" + min + ", " + max + "]: " + value);
        }
    }
}
