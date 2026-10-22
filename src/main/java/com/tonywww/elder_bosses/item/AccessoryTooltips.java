package com.tonywww.elder_bosses.item;

import com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig;
import com.tonywww.elder_bosses.platforms.registry.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class AccessoryTooltips {
    private AccessoryTooltips() {}
    private static String number(double value) {
        return java.math.BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    private static void line(List<Component> lines, String key, Object... values) {
        lines.add(Component.translatable("tooltip.elder_bosses.accessory." + key, values).withStyle(ChatFormatting.GOLD));
    }
    public static void add(ItemStack stack, List<Component> lines) {
        var settings = PlatformEquipmentConfig.current().accessories();
        if (stack.is(ModItems.CONSECRATED_PROSTHETIC_BLADE.get())) {
            line(lines, "blade_speed", number(settings.bladeAttackSpeed() * 100));
            line(lines, "combo", settings.comboHits(), number(settings.comboDurationTicks() / 20.0));
            line(lines, "combo_damage", number(settings.comboDamageBonuses().get(0) * 100), number(settings.comboDamageBonuses().get(1) * 100),
                number(settings.comboDamageBonuses().get(2) * 100), number(settings.comboDamageBonuses().get(3) * 100));
        } else if (stack.is(ModItems.UNALLOYED_WINGED_HELM.get())) {
            line(lines, "helm_capacity", number(settings.helmRotCapacity()));
            line(lines, "helm_resistance", number(settings.helmRotDamageReduction() * 100));
            return;
        } else if (stack.is(ModItems.YOUNG_LION_GREATSWORD.get())) {
            line(lines, "stagger", number(settings.greatswordStaggerBonus() * 100));
            line(lines, "gravity", number(settings.gravityChance() * 100), number(settings.gravityCooldownTicks() / 20.0));
            line(lines, "gravity_damage", number(settings.gravityRadius()), number(settings.gravityDamageRatio() * 100));
            line(lines, "gravity_slow", settings.gravitySlowLevel(), number(settings.gravitySlowTicks() / 20.0));
        } else if (stack.is(ModItems.CIRCLET_OF_FADING_LIGHT.get())) {
            line(lines, "holy_resistance", number(settings.circletHolyResistance() * 100));
            line(lines, "holy_damage", number(settings.circletHolyDamageRatio() * 100));
        } else return;
    }
}
