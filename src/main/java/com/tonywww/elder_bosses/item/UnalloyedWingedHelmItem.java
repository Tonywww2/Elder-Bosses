package com.tonywww.elder_bosses.item;

import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig.MaleniaUnalloyedWingedHelmValues;
import com.tonywww.elder_bosses.platforms.registry.ModItems;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;

public final class UnalloyedWingedHelmItem extends ArmorItem {

    public UnalloyedWingedHelmItem(MaleniaUnalloyedWingedHelmValues values) {
        super(
                ModItems.unalloyedGoldMaterial(),
                ArmorItem.Type.HELMET,
                new Item.Properties().durability(values.durability())
        );
    }

}
