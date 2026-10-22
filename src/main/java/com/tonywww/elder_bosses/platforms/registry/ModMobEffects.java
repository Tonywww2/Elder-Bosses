package com.tonywww.elder_bosses.platforms.registry;

import com.tonywww.elder_bosses.ElderBosses;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
//?} else {
/*import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
*///?}

public final class ModMobEffects {
    private static final class ComboEffect extends MobEffect {
        private ComboEffect() { super(MobEffectCategory.BENEFICIAL, 0xE9C675); }
    }
    //? if forge {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ElderBosses.MOD_ID);
    public static final RegistryObject<MobEffect> COMBO = EFFECTS.register("combo", ComboEffect::new);
    //?} else {
    /*private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ElderBosses.MOD_ID);
    public static final DeferredHolder<MobEffect, MobEffect> COMBO = EFFECTS.register("combo", ComboEffect::new);
    *///?}
    private ModMobEffects() {}
    public static void register(IEventBus bus) { EFFECTS.register(bus); }
    public static MobEffectInstance combo(LivingEntity entity) {
        //? if forge {
        return entity.getEffect(COMBO.get());
        //?} else {
        /*return entity.getEffect(COMBO);
        *///?}
    }
    public static void removeCombo(LivingEntity entity) {
        //? if forge {
        entity.removeEffect(COMBO.get());
        //?} else {
        /*entity.removeEffect(COMBO);
        *///?}
    }
    public static void applyCombo(LivingEntity entity, int ticks, int amplifier) {
        removeCombo(entity); // Refresh only when another stack is earned; no hidden, older effect remains.
        //? if forge {
        entity.addEffect(new MobEffectInstance(COMBO.get(), ticks, amplifier, false, true, true));
        //?} else {
        /*entity.addEffect(new MobEffectInstance(COMBO, ticks, amplifier, false, true, true));
        *///?}
    }
}
