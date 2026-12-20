import com.tonywww.elder_bosses.combat.status.ScarletRotEntityData;
import com.tonywww.elder_bosses.combat.status.ScarletRotService;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;

public final class ScarletRotCadenceCheck {
    static int checks;
    static void check(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }
    static void buildup(ScarletRotEntityData data, long tick, double expected) {
        data.tick(tick, 1000);
        check(data.snapshot(tick, 1000).buildup() == expected, "Unexpected buildup at " + tick + ": " + data.snapshot(tick, 1000));
    }
    public static void main(String[] args) {
        // Invalid heals must be ignored before accessing any entity or rot state.
        for (float amount : new float[] {0.0F, -0.0F, -1.0F, -Float.MAX_VALUE,
                Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            check(ScarletRotService.adjustHealing(null, amount, 100) == 0.0F,
                    "Invalid healing must be safely ignored: " + amount);
        }
        var config = com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        ElderBossesCommonConfig.SPEC.correct(config); ElderBossesCommonConfig.SPEC.setConfig(config);
        var combat = ElderBossesCommonConfig.VALUES.maleniaCombatSnapshot();
        var rot = combat.scarletRot();
        check(rot.decayDelayTicks() == 200 && rot.decayIntervalTicks() == 60 && rot.decayPerInterval() == 3,
                "Rot should lose three points after 200 ticks, then every 60 ticks");
        var data = new ScarletRotEntityData();
        data.addBuildup(20, 10, 1000, 1000, rot);
        buildup(data, 1199, 20); buildup(data, 1200, 17);
        buildup(data, 1259, 17); buildup(data, 1260, 14);
        data.addBuildup(6, 10, 1000, 1270, rot);
        buildup(data, 1320, 20); buildup(data, 1469, 20); buildup(data, 1470, 17);
        // A zero amount is not new accumulation and must not postpone decay.
        data.addBuildup(0, 10, 1000, 1480, rot);
        buildup(data, 1529, 17); buildup(data, 1530, 14);
        buildup(data, 1710, 5); // Three missed intervals are accounted for once.
        buildup(data, 1710, 5); // Multiple observations in one tick cannot double decay.
        buildup(data, 1770, 2); buildup(data, 1830, 0);
        var custom = com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        ElderBossesCommonConfig.SPEC.correct(custom);
        custom.set("malenia.scarlet_rot.decay_delay_ticks", 7);
        custom.set("malenia.scarlet_rot.decay_interval_ticks", 11);
        custom.set("malenia.scarlet_rot.decay_per_interval", 2.5);
        ElderBossesCommonConfig.SPEC.setConfig(custom);
        var changed = ElderBossesCommonConfig.VALUES.maleniaCombatSnapshot().scarletRot();
        check(changed.decayDelayTicks() == 7 && changed.decayIntervalTicks() == 11 && changed.decayPerInterval() == 2.5,
                "Custom timing and fractional rot decay are configurable");
        var configured = new ScarletRotEntityData();
        configured.addBuildup(32, 10, 1000, 0, changed);
        buildup(configured, 6, 32); buildup(configured, 7, 29.5);
        buildup(configured, 17, 29.5); buildup(configured, 18, 27);
        rotPersistence(rot);
        observedStateChanges(rot);
        System.out.println("ScarletRotCadenceCheck passed: " + checks + " checks (healing inputs, cadence, clone persistence, damage timing, cleanse, observation sync)");
    }

    static void rotPersistence(com.tonywww.elder_bosses.boss.malenia.config.MaleniaCombatConfigSnapshot.ScarletRot rot) {
        var original = new ScarletRotEntityData();
        check(original.addBuildup(100, 10, 100, 1000, rot), "Rot triggers at capacity");
        var before = original.snapshot(1005, 100);
        var respawned = new ScarletRotEntityData();
        respawned.copyFrom(original);
        var restored = respawned.snapshot(5000, 100);
        check(restored.active() && restored.remainingActiveTicks() == before.remainingActiveTicks(), "Clone rebases remaining duration");
        check(restored.healingMultiplier() == before.healingMultiplier()
                && restored.movementSpeedMultiplier() == before.movementSpeedMultiplier(), "Clone retains debuffs");
        long firstPulse = 5000 + rot.damageIntervalTicks() - 5;
        check(respawned.tick(firstPulse - 1, 100).damagePulses() == 0, "Clone does not apply a premature pulse");
        check(respawned.tick(firstPulse, 100).damagePulses() == 1, "Clone keeps pulse timing");
        check(respawned.tick(firstPulse, 100).damagePulses() == 0, "Same tick cannot duplicate damage");
        check(respawned.cleanse(firstPulse), "Cleanse removes active rot");
        check(!respawned.snapshot(firstPulse, 100).active()
                && respawned.tick(firstPulse + rot.damageIntervalTicks(), 100).damagePulses() == 0, "Cleanse leaves no queued damage");
    }

    static void observedStateChanges(com.tonywww.elder_bosses.boss.malenia.config.MaleniaCombatConfigSnapshot.ScarletRot rot) {
        var decaying = new ScarletRotEntityData();
        decaying.addBuildup(2 * rot.decayPerInterval(), 10, 100, 0, rot);
        decaying.snapshot(rot.decayDelayTicks(), 100);
        check(decaying.tick(rot.decayDelayTicks(), 100).stateChanged(), "Snapshot decay must still update HUD on tick");
        check(!decaying.tick(rot.decayDelayTicks(), 100).stateChanged(), "Observation change is acknowledged once");
        long zeroTick = rot.decayDelayTicks() + rot.decayIntervalTicks();
        decaying.snapshot(zeroTick, 100);
        check(decaying.tick(zeroTick, 100).stateChanged(), "Snapshot clearing buildup must update HUD");
        check(!decaying.tick(zeroTick, 100).stateChanged(), "Empty rot does not continually sync");

        var expired = new ScarletRotEntityData();
        expired.addBuildup(100, 10, 100, 0, rot);
        expired.tick(rot.durationTicks() - 1L, 100);
        check(!expired.snapshot(rot.durationTicks() + 1L, 100).active(), "Healing read sees expired rot");
        var cleared = expired.tick(rot.durationTicks() + 1L, 100);
        check(cleared.stateChanged() && cleared.damagePulses() == 0, "Healing read cannot lose debuff removal sync");
    }

}
