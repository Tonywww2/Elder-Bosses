package com.tonywww.elder_bosses.platforms.compat;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.tonywww.elder_bosses.item.GreatRune;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig;
import com.tonywww.elder_bosses.platforms.item.PlatformRuneArcData;
import com.tonywww.elder_bosses.platforms.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;
//? if forge {
import java.util.UUID;
//?} else {
/*import net.minecraft.core.Holder;
*///?}

public final class PlatformRuneArcCurio implements ICurioItem {
    public static final String SLOT = "great_rune";
    static void register() { CuriosApi.registerCurio(ModItems.GREAT_RUNE_ARC.get(), new PlatformRuneArcCurio()); }
    public static ItemStack find(LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity).map(inventory -> {
            var slot = inventory.getCurios().get(SLOT);
            if (slot == null || slot.getStacks().getSlots() == 0) return ItemStack.EMPTY;
            var arc = slot.getStacks().getStackInSlot(0);
            return arc.is(ModItems.GREAT_RUNE_ARC.get()) ? arc : ItemStack.EMPTY;
        }).orElse(ItemStack.EMPTY);
    }
    public static boolean active(LivingEntity entity, GreatRune rune) {
        var arc = find(entity);
        return !arc.isEmpty() && (PlatformRuneArcData.activeMask(arc) & rune.bit()) != 0;
    }
    @Override public boolean canEquip(SlotContext context, ItemStack stack) {
        return !context.cosmetic() && context.identifier().equals(SLOT) && context.index() == 0;
    }
    @Override public boolean canEquipFromUse(SlotContext context, ItemStack stack) { return false; }
    //? if forge {
    @Override public Multimap<Attribute, AttributeModifier> getAttributeModifiers(SlotContext context, UUID slotId, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> result = HashMultimap.create();
    //?} else {
    /*@Override public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(SlotContext context, ResourceLocation slotId, ItemStack stack) {
        Multimap<Holder<Attribute>, AttributeModifier> result = HashMultimap.create();
    *///?}
        if (!canEquip(context, stack) || !PlatformRuneArcData.active(stack).contains(GreatRune.RADAHN)) return result;
        double bonus = PlatformEquipmentConfig.current().greatRunes().radahnHealthBonus();
        if (bonus <= 0) return result;
        ResourceLocation id = PlatformResourceLocation.id("great_rune/radahn_health");
        //? if forge {
        result.put(Attributes.MAX_HEALTH, new AttributeModifier(UUID.nameUUIDFromBytes(id.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                id.toString(), bonus, AttributeModifier.Operation.MULTIPLY_TOTAL));
        //?} else {
        /*result.put(Attributes.MAX_HEALTH, new AttributeModifier(id, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        *///?}
        return result;
    }
}
