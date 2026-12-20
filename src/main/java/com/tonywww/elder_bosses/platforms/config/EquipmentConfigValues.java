package com.tonywww.elder_bosses.platforms.config;

import com.tonywww.elder_bosses.item.EquipmentSettings;
import java.util.function.Supplier;
//? if forge {
import net.minecraftforge.common.ForgeConfigSpec;
//?} else {
/*import net.neoforged.neoforge.common.ModConfigSpec;
*///?}

/** The equipment subtree of the existing common config; no additional config file. */
public final class EquipmentConfigValues {
    private final WeaponValues blade;
    private final WeaponValues greatsword;
    private final Supplier<Double> chopDamageRatio, chopRadius, vortexDamage, vortexRadius;
    private final Supplier<Integer> chopIntervalTicks, cleaverCooldownTicks, vortexSlowTicks, vortexCooldownTicks;
    private final Supplier<Double> needleRotCapacity, needleHolyResistance;
    private final Supplier<Double> bladeAttackSpeed;
    private final Supplier<Integer> comboHits, comboDuration, gravityCooldown, gravitySlowLevel, gravitySlowDuration;
    private final java.util.List<Supplier<Double>> comboBonuses;
    private final Supplier<Double> helmCapacity, helmRotReduction, greatswordStagger, gravityChance, gravityRadius,
        gravityDamage, circletHolyResistanceBonus, circletHolyDamage;
    private final Supplier<Integer> runeActiveLimit;
    private final Supplier<Double> runeHealthBonus, runeDamageBonus, runeRallyRatio, runeTameHealth;
    private final Supplier<Double> runeRallyPerSecondFlat, runeRallyPerSecondHealthRatio;
    private final Supplier<Integer> runeRallyWindow, runeRallyInterval;
    private final Supplier<Boolean> runeTaming;

    EquipmentConfigValues(
            LocalizedConfigBuilder builder
    ) {
        EquipmentSettings defaults = EquipmentSettings.DEFAULT;
        builder.comment("Equipment balance. Restart the game/server after editing; server values are sent to clients.")
            .push("equipment");
        builder.push("weapons");
        builder.push("consecrated_prosthetic_blade");
        blade = new WeaponValues(builder, defaults.blade());
        builder.pop();
        builder.push("young_lion_greatsword");
        greatsword = new WeaponValues(builder, defaults.greatsword());
        builder.pop();
        var skills = defaults.putrescence();
        builder.push("vortex_of_putrescence");
        vortexDamage = builder.worldRestart().defineInRange("vortex_damage", skills.vortexDamage(), 0, 1_000_000);
        vortexRadius = builder.worldRestart().defineInRange("vortex_radius", skills.vortexRadius(), 2, 12);
        vortexSlowTicks = builder.worldRestart().defineInRange("vortex_slow_ticks", skills.vortexSlowTicks(), 0, 12000);
        vortexCooldownTicks = builder.worldRestart().defineInRange("vortex_cooldown_ticks", skills.vortexCooldownTicks(), 1, 12000);
        builder.pop(2);
        builder.comment("Bonuses apply only in functional Curios slots. Set a bonus to 0 to disable it.")
            .push("curios");
        builder.push("putrescence_cleaver");
        chopDamageRatio = builder.worldRestart().defineInRange("chop_damage_ratio", skills.chopDamageRatio(), 0, 10);
        chopRadius = builder.worldRestart().defineInRange("chop_radius", skills.chopRadius(), 1, 12);
        chopIntervalTicks = builder.worldRestart().defineInRange("chop_interval_ticks", skills.chopIntervalTicks(), 1, 40);
        cleaverCooldownTicks = builder.worldRestart().defineInRange("cleaver_cooldown_ticks", skills.cleaverCooldownTicks(), 1, 12000);
        builder.pop();
        builder.push("golden_needle");
        needleRotCapacity = builder.comment("Flat addition to scarlet rot capacity (base player capacity: 100).")
            .worldRestart().defineInRange("rot_capacity_bonus", defaults.needleRotCapacity(), 0.0, 1_000_000.0);
        needleHolyResistance = builder.worldRestart().defineInRange("holy_resistance_bonus",
            defaults.needleHolyResistance(), 0.0, 1_000_000.0);
        builder.pop();
        builder.push("consecrated_prosthetic_blade");
        bladeAttackSpeed = builder.comment("Attack speed ratio: 0.10 means +10%.")
            .worldRestart().defineInRange("attack_speed_bonus", defaults.accessories().bladeAttackSpeed(), 0.0, 10.0);
        comboHits = builder.worldRestart().defineInRange("combo_hits_per_stack", 4, 1, 1024);
        comboDuration = builder.worldRestart().defineInRange("combo_duration_ticks", 50, 1, 12000);
        var bonuses = new java.util.ArrayList<Supplier<Double>>();
        for (int i = 0; i < 4; i++) bonuses.add(builder.worldRestart().defineInRange("combo_damage_bonus_level_" + (i + 1),
            defaults.accessories().comboDamageBonuses().get(i), 0.0, 10.0));
        comboBonuses = java.util.List.copyOf(bonuses);
        builder.pop();
        builder.push("unalloyed_winged_helm");
        helmCapacity = builder.worldRestart().defineInRange("rot_capacity_bonus", 40.0, 0.0, 1_000_000.0);
        helmRotReduction = builder.worldRestart().defineInRange("rot_damage_reduction", .5, 0, 1);
        builder.pop();
        builder.push("young_lion_greatsword");
        greatswordStagger = builder.worldRestart().defineInRange("stagger_damage_bonus", .15, 0, 10);
        gravityChance = builder.worldRestart().defineInRange("gravity_wave_chance", .3, 0, 1);
        gravityCooldown = builder.worldRestart().defineInRange("gravity_wave_cooldown_ticks", 200, 0, 12000);
        gravityRadius = builder.worldRestart().defineInRange("gravity_wave_radius", 6.0, .1, 64);
        gravityDamage = builder.worldRestart().defineInRange("gravity_wave_damage_ratio", 1.0, 0, 10);
        gravitySlowLevel = builder.worldRestart().defineInRange("gravity_wave_slow_level", 2, 1, 256);
        gravitySlowDuration = builder.worldRestart().defineInRange("gravity_wave_slow_ticks", 40, 1, 12000);
        builder.pop();
        builder.push("circlet_of_fading_light");
        circletHolyResistanceBonus = builder.worldRestart().defineInRange("holy_resistance_bonus",
            defaults.accessories().circletHolyResistanceBonus(), 0.0, 1_000_000.0);
        circletHolyDamage = builder.worldRestart().defineInRange("holy_damage_ratio", .05, 0, 10);
        builder.pop(2);
        builder.push("great_runes");
        runeActiveLimit = builder.worldRestart().defineInRange("default_active_limit", 1, 1, 128);
        runeHealthBonus = builder.worldRestart().defineInRange("radahn_health_bonus", .15, 0, 10);
        runeDamageBonus = builder.worldRestart().defineInRange("radahn_damage_bonus", .15, 0, 10);
        runeRallyWindow = builder.worldRestart().defineInRange("rally_window_ticks", 80, 1, 1200);
        runeRallyRatio = builder.worldRestart().defineInRange("rally_heal_ratio", .5, 0, 10);
        runeRallyInterval = builder.worldRestart().defineInRange("rally_interval_ticks", 5, 0, 1200);
        runeRallyPerSecondFlat = builder.worldRestart().defineInRange("rally_per_second_flat", 5.0, 0, 1_000_000);
        runeRallyPerSecondHealthRatio = builder.worldRestart().defineInRange("rally_per_second_max_health_ratio", .25, 0, 10);
        runeTameHealth = builder.worldRestart().defineInRange("tame_health", 1.0, 1, 1024);
        runeTaming = builder.worldRestart().define("taming_enabled", true);
        builder.pop(2);
    }

    public EquipmentSettings snapshot() {
        return new EquipmentSettings(blade.snapshot(), greatsword.snapshot(),
            new EquipmentSettings.Putrescence(chopDamageRatio.get(), chopRadius.get(), chopIntervalTicks.get(), cleaverCooldownTicks.get(),
                vortexDamage.get(), vortexRadius.get(), vortexSlowTicks.get(), vortexCooldownTicks.get()),
            needleRotCapacity.get(), needleHolyResistance.get(),
            new com.tonywww.elder_bosses.item.AccessorySettings(bladeAttackSpeed.get(), comboHits.get(), comboDuration.get(),
                comboBonuses.stream().map(Supplier::get).toList(), helmCapacity.get(), helmRotReduction.get(),
                greatswordStagger.get(), gravityChance.get(), gravityCooldown.get(), gravityRadius.get(), gravityDamage.get(),
                gravitySlowLevel.get(), gravitySlowDuration.get(), circletHolyResistanceBonus.get(), circletHolyDamage.get()),
            new com.tonywww.elder_bosses.item.GreatRuneSettings(
                runeActiveLimit.get(), runeHealthBonus.get(), runeDamageBonus.get(), runeRallyWindow.get(),
                runeRallyRatio.get(), runeRallyInterval.get(), runeRallyPerSecondFlat.get(),
                runeRallyPerSecondHealthRatio.get(), runeTameHealth.get(), runeTaming.get()));
    }

    private static final class WeaponValues {
        private final Supplier<Double> attackDamage;
        private final Supplier<Double> attackSpeed;
        private final Supplier<Integer> durability;
        private final Supplier<Integer> enchantability;

        private WeaponValues(LocalizedConfigBuilder builder, EquipmentSettings.Weapon defaults) {
            attackDamage = builder.comment("Total main-hand attack damage, including the player's base 1 damage. Decimals supported.")
                .worldRestart().defineInRange("attack_damage", defaults.attackDamage(), 1.0, 1_000_000.0);
            attackSpeed = builder.comment("Total main-hand attack speed, including the player's base 4 speed.")
                .worldRestart().defineInRange("attack_speed", defaults.attackSpeed(), 0.01, 20.0);
            durability = builder.comment("Maximum durability; applies to existing and newly crafted weapons.")
                .worldRestart().defineInRange("durability", defaults.durability(), 1, 1_000_000);
            enchantability = builder.comment("Enchanting-table quality. 0 disables enchanting-table offers.")
                .worldRestart().defineInRange("enchantability", defaults.enchantability(), 0, 1000);
        }

        private EquipmentSettings.Weapon snapshot() {
            return new EquipmentSettings.Weapon(attackDamage.get(), attackSpeed.get(), durability.get(), enchantability.get());
        }
    }
}
