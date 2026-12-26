package com.tonywww.elder_bosses.platforms;

import com.tonywww.elder_bosses.boss.malenia.MaleniaEntity;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortCombatConfigSnapshot;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import com.tonywww.elder_bosses.platforms.config.MountedBaseAttributes;
import com.tonywww.elder_bosses.platforms.registry.ModAttributes;
import com.tonywww.elder_bosses.platforms.registry.ModEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
//? if forge {
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
//?} else {
/*import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
*///?}

public final class ModEntityEvents {
    private ModEntityEvents() {
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        ModEntities.GUARDS.forEach((kind, type) -> event.put(type.get(), kind.attributes()));
        event.put(ModEntities.MOUNTED_TRIAL.get(),
                MountedTrialEntity.createAttributes(MountedBaseAttributes.forRegistration()).build());
        // COMMON config is not loaded yet. Malenia and the consort apply their loaded values
        // at construction, encounter capture and NBT restoration.
        event.put(ModEntities.MALENIA.get(), MaleniaEntity.createAttributes(
                ElderBossesCommonConfig.MaleniaGeneralValues.defaults()).build());
        event.put(
                ModEntities.PROMISED_CONSORT.get(),
                PromisedConsortEntity.createAttributes(
                        PromisedConsortCombatConfigSnapshot.General.defaults()).build()
        );
        event.put(
            ModEntities.PROMISED_CONSORT_CLONE.get(),
                LivingEntity.createLivingAttributes().build()
        );
    }

    public static void addLivingEntityAttributes(EntityAttributeModificationEvent event) {
        for (EntityType<? extends LivingEntity> entityType : event.getTypes()) {
            //? if forge {
            if (!event.has(entityType, ModAttributes.SCARLET_ROT_CAPACITY.get())) {
                event.add(entityType, ModAttributes.SCARLET_ROT_CAPACITY.get());
            }
            if (!event.has(entityType, ModAttributes.HOLY_RESISTANCE.get())) {
                event.add(entityType, ModAttributes.HOLY_RESISTANCE.get());
            }
            //?} else {
            /*if (!event.has(entityType, ModAttributes.SCARLET_ROT_CAPACITY)) {
                event.add(entityType, ModAttributes.SCARLET_ROT_CAPACITY);
            }
            if (!event.has(entityType, ModAttributes.HOLY_RESISTANCE)) {
                event.add(entityType, ModAttributes.HOLY_RESISTANCE);
            }
            *///?}
        }
    }
}
