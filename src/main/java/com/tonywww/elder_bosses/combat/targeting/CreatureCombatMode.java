package com.tonywww.elder_bosses.combat.targeting;

import java.util.Locale;

/** Independent of player participation and incidental area damage. */
public enum CreatureCombatMode {
    DISABLED, RETALIATE, ALL_LIVING;

    public boolean enabled() {
        return this != DISABLED;
    }

    public static boolean valid(Object value) {
        return "disabled".equals(value) || "retaliate".equals(value) || "all_living".equals(value);
    }

    public static CreatureCombatMode parse(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}
