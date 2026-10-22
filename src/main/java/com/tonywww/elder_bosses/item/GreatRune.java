package com.tonywww.elder_bosses.item;

import com.tonywww.elder_bosses.platforms.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public enum GreatRune {
    MIQUELLA("miquella", 0xFFE9AD), RADAHN("radahn", 0xEAA858), MALENIA("malenia", 0xF27882);

    private final String id;
    private final int color;
    GreatRune(String id, int color) { this.id = id; this.color = color; }
    public String id() { return id; }
    public int color() { return color; }
    public int bit() { return 1 << ordinal(); }
    public String descriptionKey() { return "tooltip.elder_bosses.great_rune." + id; }
    public Item item() {
        return switch (this) {
            case MIQUELLA -> ModItems.MIQUELLA_GREAT_RUNE.get();
            case RADAHN -> ModItems.RADAHN_GREAT_RUNE.get();
            case MALENIA -> ModItems.MALENIA_GREAT_RUNE.get();
        };
    }
    public static GreatRune from(ItemStack stack) {
        for (var rune : values()) if (stack.is(rune.item())) return rune;
        return null;
    }
}
