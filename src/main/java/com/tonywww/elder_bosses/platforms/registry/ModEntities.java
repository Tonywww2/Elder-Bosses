package com.tonywww.elder_bosses.platforms.registry;

import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSpatial;
import com.tonywww.elder_bosses.ElderBosses;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.combat.mounted.TrialMountEntity;
import com.tonywww.elder_bosses.boss.malenia.MaleniaEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortCloneEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortGravityRockEntity;
import com.tonywww.elder_bosses.region.guard.GuardKind;
import com.tonywww.elder_bosses.region.guard.RegionGuardEntity;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
//?} else {
/*import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
*///?}

public final class ModEntities {
    //? if forge {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ElderBosses.MOD_ID);
    //?} else {
    /*private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ElderBosses.MOD_ID);
    *///?}

    public static final Supplier<EntityType<MaleniaEntity>> MALENIA = ENTITIES.register(
            "malenia",
            () -> EntityType.Builder.of(MaleniaEntity::new, MobCategory.MONSTER)
                    .fireImmune()
                    .sized(0.9F * MaleniaSpatial.SCALE,
                            2.9F * MaleniaSpatial.SCALE)
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .build(ElderBosses.MOD_ID + ":malenia")
    );

    public static final Supplier<EntityType<PromisedConsortEntity>> PROMISED_CONSORT =
            ENTITIES.register(
                    "promised_consort",
                    () -> EntityType.Builder.of(PromisedConsortEntity::new, MobCategory.MONSTER)
                            .fireImmune()
                            .sized(1.9F, 4.6F)
                            .clientTrackingRange(8)
                            .updateInterval(2)
                            .build(ElderBosses.MOD_ID + ":promised_consort")
            );

    public static final Supplier<EntityType<PromisedConsortGravityRockEntity>>
            PROMISED_CONSORT_GRAVITY_ROCK = ENTITIES.register(
                    "promised_consort_gravity_rock",
                    () -> EntityType.Builder.<PromisedConsortGravityRockEntity>of(
                                    PromisedConsortGravityRockEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(PromisedConsortGravityRockEntity.COLLISION_SIZE, PromisedConsortGravityRockEntity.COLLISION_SIZE)
                            .clientTrackingRange(8)
                            .updateInterval(1)
                            .build(ElderBosses.MOD_ID + ":promised_consort_gravity_rock")
            );

    public static final Supplier<EntityType<PromisedConsortCloneEntity>> PROMISED_CONSORT_CLONE =
            ENTITIES.register(
                    "promised_consort_clone",
                    () -> EntityType.Builder.<PromisedConsortCloneEntity>of(
                                    PromisedConsortCloneEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(1.9F, 4.6F)
                            .clientTrackingRange(8)
                            .updateInterval(2)
                            .build(ElderBosses.MOD_ID + ":promised_consort_clone")
            );

    // Only a rider bound to the fissure opts into persistence. The separated steed is always transient.
    public static final Supplier<EntityType<MountedTrialEntity>> MOUNTED_TRIAL = ENTITIES.register(
            "mounted_trial", () -> EntityType.Builder.of(MountedTrialEntity::new, MobCategory.MONSTER)
                    .sized(MountedTrialEntity.FOOTPRINT, MountedTrialEntity.HEIGHT).clientTrackingRange(16).updateInterval(1)
                    .build(ElderBosses.MOD_ID + ":mounted_trial"));

    public static final Supplier<EntityType<TrialMountEntity>> TRIAL_MOUNT = ENTITIES.register(
            "trial_mount", () -> EntityType.Builder.<TrialMountEntity>of(TrialMountEntity::new, MobCategory.MISC)
                    .noSave().noSummon().sized(TrialMountEntity.FOOTPRINT, TrialMountEntity.HEIGHT)
                    .clientTrackingRange(16).updateInterval(1)
                    .build(ElderBosses.MOD_ID + ":trial_mount"));

    public static final Map<GuardKind, Supplier<EntityType<RegionGuardEntity>>> GUARDS = registerGuards();

    private static Map<GuardKind, Supplier<EntityType<RegionGuardEntity>>> registerGuards() {
        var guards = new EnumMap<GuardKind, Supplier<EntityType<RegionGuardEntity>>>(GuardKind.class);
        for (GuardKind kind : GuardKind.values()) {
            guards.put(kind, ENTITIES.register(kind.id(), () ->
                    EntityType.Builder.<RegionGuardEntity>of(
                                    (type, level) -> new RegionGuardEntity(type, level, kind), MobCategory.MONSTER)
                            .sized(kind.width(), kind.height())
                            .clientTrackingRange(5).updateInterval(2)
                            .build(ElderBosses.MOD_ID + ":" + kind.id())));
        }
        return Map.copyOf(guards);
    }

    private ModEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
    }
}
