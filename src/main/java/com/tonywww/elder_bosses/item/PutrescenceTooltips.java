package com.tonywww.elder_bosses.item;

import com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig;
import com.tonywww.elder_bosses.platforms.registry.ModItems;
import com.tonywww.elder_bosses.player.PutrescenceCombat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class PutrescenceTooltips {
    private PutrescenceTooltips() {}

    public static void add(ItemStack stack, List<Component> lines) {
        var settings = PlatformEquipmentConfig.current().putrescence();
        int cooldown;
        if (stack.is(ModItems.PUTRESCENCE_CLEAVER.get())) {
            lines.add(Component.translatable("tooltip.elder_bosses.putrescence.skill").withStyle(ChatFormatting.GOLD));
            line(lines, "chop", PutrescenceCombat.CHOPS, number(settings.chopDamageRatio() * 100));
            line(lines, "reach", number(settings.chopRadius()), number(settings.chopIntervalTicks() / 20.0));
            cooldown = settings.cleaverCooldownTicks();
        } else if (stack.getItem() instanceof VortexOfPutrescenceItem) {
            line(lines, "cast", number(VortexOfPutrescenceItem.CHANNEL_TICKS / 20.0), number(settings.vortexRadius()));
            line(lines, "damage", number(settings.vortexDamage()));
            if (settings.vortexSlowTicks() > 0 && settings.vortexDamage() > 0) {
                line(lines, "slow", number(settings.vortexSlowTicks() / 20.0));
            }
            cooldown = settings.vortexCooldownTicks();
        } else return;
        lines.add(Component.translatable("tooltip.elder_bosses.putrescence.cooldown", number(cooldown / 20.0))
                .withStyle(ChatFormatting.GRAY));
    }

    private static void line(List<Component> lines, String key, Object... values) {
        lines.add(Component.translatable("tooltip.elder_bosses.putrescence." + key, values).withStyle(ChatFormatting.AQUA));
    }

    private static String number(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
