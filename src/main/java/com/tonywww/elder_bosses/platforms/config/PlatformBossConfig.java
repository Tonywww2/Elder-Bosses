package com.tonywww.elder_bosses.platforms.config;

import com.tonywww.elder_bosses.boss.malenia.config.*;
import com.tonywww.elder_bosses.boss.promisedconsort.config.*;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.config.ModConfigEvent;
//?} else {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
*///?}

/** Current COMMON values, shared until the loader reports a configuration change. */
public final class PlatformBossConfig {
    private static volatile Values current;
    private static volatile MountedTrialSettings mounted;
    private PlatformBossConfig() {}

    public static void register(IEventBus bus) {
        bus.addListener(PlatformBossConfig::changed);
    }
    private static synchronized void changed(ModConfigEvent event) {
        if (event.getConfig().getSpec() == ElderBossesCommonConfig.SPEC) invalidate();
    }
    public static synchronized void invalidate() {
        current = null;
        mounted = null;
    }

    /** Build the mounted damage table once per config load, independent of the other bosses. */
    public static MountedTrialSettings mountedTrial() {
        MountedTrialSettings result = mounted;
        if (result == null) synchronized (PlatformBossConfig.class) {
            result = mounted;
            if (result == null) mounted = result = ElderBossesCommonConfig.VALUES.mountedTrial();
        }
        return result;
    }
    private static Values values() {
        Values result = current;
        if (result == null) synchronized (PlatformBossConfig.class) {
            result = current;
            if (result == null) {
                var config = ElderBossesCommonConfig.VALUES;
                current = result = new Values(config.maleniaCombatSnapshot(), config.maleniaSkillSnapshot(),
                        config.promisedConsortCombatSnapshot(), config.promisedConsortSkillSnapshot(),
                        config.promisedConsortSourceSnapshot());
            }
        }
        return result;
    }
    public static MaleniaCombatConfigSnapshot maleniaCombat() { return values().maleniaCombat(); }
    public static MaleniaSkillConfigSnapshot maleniaSkills() { return values().maleniaSkills(); }
    public static PromisedConsortCombatConfigSnapshot consortCombat() { return values().consortCombat(); }
    public static PromisedConsortSkillConfigSnapshot consortSkills() { return values().consortSkills(); }
    public static PromisedConsortSourceConfigSnapshot consortSource() { return values().consortSource(); }
    private record Values(MaleniaCombatConfigSnapshot maleniaCombat, MaleniaSkillConfigSnapshot maleniaSkills,
                          PromisedConsortCombatConfigSnapshot consortCombat, PromisedConsortSkillConfigSnapshot consortSkills,
                          PromisedConsortSourceConfigSnapshot consortSource) {}
}
