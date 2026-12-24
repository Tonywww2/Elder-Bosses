package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.combat.damage.ModDamageTypeTags;
import java.util.Locale;
import net.minecraft.world.damagesource.DamageSource;

/** Share of each damage family the knight takes, applied before armour. Defaults follow the original negation:
 * standard 20, pierce 40, magic 20, fire 0, lightning 0, holy -20, immune to hemorrhage and frostbite. */
public enum MountedResistance {
    // Vanilla melee has a single damage type, so slash (40) and strike (0) both use the standard value.
    PHYSICAL(0.8),
    PIERCE(0.6),
    MAGIC(0.8),
    FIRE(1.0),
    LIGHTNING(1.0),
    HOLY(1.2),
    BLEED_TRIGGER(0.0),
    FROST_TRIGGER(0.0);

    private final double defaultMultiplier;
    private final String key;

    MountedResistance(double multiplier) {
        defaultMultiplier = multiplier;
        key = name().toLowerCase(Locale.ROOT);
    }

    public double defaultMultiplier() { return defaultMultiplier; }
    public String key() { return key; }

    public static MountedResistance of(DamageSource source) {
        // Holy sources also carry the magic tag, so the narrower families are tested first.
        if (source.is(ModDamageTypeTags.HOLY)) return HOLY;
        if (source.is(ModDamageTypeTags.PIERCE)) return PIERCE;
        if (source.is(ModDamageTypeTags.BLEED_TRIGGER)) return BLEED_TRIGGER;
        if (source.is(ModDamageTypeTags.FROST_TRIGGER)) return FROST_TRIGGER;
        if (source.is(ModDamageTypeTags.FIRE)) return FIRE;
        if (source.is(ModDamageTypeTags.LIGHTNING)) return LIGHTNING;
        if (source.is(ModDamageTypeTags.MAGIC)) return MAGIC;
        return PHYSICAL;
    }
}
