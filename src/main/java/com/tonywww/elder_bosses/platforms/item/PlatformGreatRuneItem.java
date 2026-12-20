package com.tonywww.elder_bosses.platforms.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
//? if forge {
import net.minecraft.world.level.Level;
//?}

public final class PlatformGreatRuneItem extends Item {
    private final String rune;
    public PlatformGreatRuneItem(String rune) { super(new Properties().stacksTo(1)); this.rune = rune; }
    public static net.minecraft.network.chat.MutableComponent description(String rune) {
        var settings = com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig.current().greatRunes();
        return switch (rune) {
            case "miquella" -> settings.tamingEnabled()
                    ? Component.translatable("tooltip.elder_bosses.great_rune.miquella", number(settings.tameHealth()))
                    : Component.translatable("tooltip.elder_bosses.great_rune.miquella.disabled");
            case "radahn" -> Component.translatable("tooltip.elder_bosses.great_rune.radahn", number(settings.radahnHealthBonus() * 100), number(settings.radahnDamageBonus() * 100));
            default -> Component.translatable("tooltip.elder_bosses.great_rune.malenia", number(settings.rallyWindowTicks() / 20.0),
                    number(settings.rallyRatio() * 100), number(settings.rallyIntervalTicks() / 20.0),
                    number(settings.rallyPerSecondFlat()), number(settings.rallyPerSecondHealthRatio() * 100));
        };
    }
    private static String number(double value) { return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString(); }
    @Override
    //? if forge {
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
    //?} else {
    /*public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
    *///?}
        lines.add(description(rune).withStyle(ChatFormatting.GOLD));
    }
}
