package com.tonywww.elder_bosses.platforms.registry;

import com.tonywww.elder_bosses.ElderBosses;
import com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortActionSoundPlan;
import com.tonywww.elder_bosses.combat.mounted.MountedSound;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
//?} else {
/*import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
*///?}

public final class ModSoundEvents {
    //? if forge {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ElderBosses.MOD_ID);
    //?} else {
    /*private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ElderBosses.MOD_ID);
    *///?}

    public static final Supplier<SoundEvent> CONSORT_MUSIC_PHASE_ONE = register("music.promised_consort.phase_one");
    public static final Supplier<SoundEvent> CONSORT_MUSIC_PHASE_TWO = register("music.promised_consort.phase_two");
    public static final Supplier<SoundEvent> MALENIA_MUSIC_PHASE_ONE = register("music.malenia.phase_one");
    public static final Supplier<SoundEvent> MALENIA_MUSIC_PHASE_TWO = register("music.malenia.phase_two");
    public static final Supplier<SoundEvent> KNIGHT_MUSIC_PHASE_ONE = register("music.putrescent_knight.phase_one");
    public static final Supplier<SoundEvent> KNIGHT_MUSIC_PHASE_TWO = register("music.putrescent_knight.phase_two");
    private static final java.util.Map<MountedSound, Supplier<SoundEvent>> MOUNTED_ACTIONS = mountedActions();
    public static final Supplier<SoundEvent> MALENIA_PARRY_SUCCESS = register("entity.malenia.parry_success");
    public static final Supplier<SoundEvent> BOSS_VICTORY_BANNER = register("ui.boss_victory_banner");
        public static final Supplier<SoundEvent> PROMISED_CONSORT_INSTANT_GUARD_CUE = SOUNDS.register(
            "promised_consort.instant_guard_cue",
            () -> SoundEvent.createVariableRangeEvent(
                PlatformResourceLocation.id("promised_consort.instant_guard_cue"))
        );
        public static final Supplier<SoundEvent> MALENIA_HURT = register("entity.malenia.hurt");
        public static final Supplier<SoundEvent> MALENIA_STAGGER = register("entity.malenia.stagger");
        public static final Supplier<SoundEvent> MALENIA_GRUNT = register("entity.malenia.grunt");
        private static final java.util.Map<PromisedConsortActionSoundPlan.Sound, Supplier<SoundEvent>> CONSORT_ACTIONS = consortActions();
        private static final java.util.Map<com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.Sound, Supplier<SoundEvent>> MALENIA_ACTIONS = maleniaActions();

    private static java.util.Map<com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.Sound, Supplier<SoundEvent>> maleniaActions() {
        var sounds = new java.util.EnumMap<com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.Sound, Supplier<SoundEvent>>(
                com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.Sound.class);
        for (var sound : com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.Sound.values())
            sounds.put(sound,SOUNDS.register(sound.eventId(),()->SoundEvent.createFixedRangeEvent(
                    PlatformResourceLocation.id(sound.eventId()),sound.distance())));
        return java.util.Map.copyOf(sounds);
    }

    public static SoundEvent maleniaAction(com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.Sound sound) {
        return MALENIA_ACTIONS.get(sound).get();
    }

    private static java.util.Map<PromisedConsortActionSoundPlan.Sound, Supplier<SoundEvent>> consortActions() {
        var sounds = new java.util.EnumMap<PromisedConsortActionSoundPlan.Sound, Supplier<SoundEvent>>(PromisedConsortActionSoundPlan.Sound.class);
        for (var sound : PromisedConsortActionSoundPlan.Sound.values()) {
            sounds.put(sound, SOUNDS.register(sound.eventId(), () -> SoundEvent.createFixedRangeEvent(
                    PlatformResourceLocation.id(sound.eventId()), sound.distance())));
        }
        return java.util.Map.copyOf(sounds);
    }

    public static SoundEvent promisedConsortAction(PromisedConsortActionSoundPlan.Sound sound) {
        return CONSORT_ACTIONS.get(sound).get();
    }

    private static java.util.Map<MountedSound, Supplier<SoundEvent>> mountedActions() {
        var sounds = new java.util.EnumMap<MountedSound, Supplier<SoundEvent>>(MountedSound.class);
        for (var sound : MountedSound.values()) {
            sounds.put(sound, SOUNDS.register(sound.eventId(), () -> SoundEvent.createFixedRangeEvent(
                    PlatformResourceLocation.id(sound.eventId()), sound.distance())));
        }
        return java.util.Map.copyOf(sounds);
    }

    public static SoundEvent mountedAction(MountedSound sound) {
        return MOUNTED_ACTIONS.get(sound).get();
    }

    private ModSoundEvents() {
    }

        private static Supplier<SoundEvent> register(String path) {
                return SOUNDS.register(
                                path,
                                () -> SoundEvent.createVariableRangeEvent(PlatformResourceLocation.id(path))
                );
        }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
