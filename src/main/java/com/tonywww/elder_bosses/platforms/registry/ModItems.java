package com.tonywww.elder_bosses.platforms.registry;

import com.tonywww.elder_bosses.ElderBosses;
import com.tonywww.elder_bosses.item.ConsecratedProstheticBladeItem;
import com.tonywww.elder_bosses.item.VortexOfPutrescenceItem;
import com.tonywww.elder_bosses.item.UnalloyedWingedHelmItem;
import com.tonywww.elder_bosses.item.YoungLionGreatswordItem;
import com.tonywww.elder_bosses.player.GoldenNeedleItem;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig.MaleniaUnalloyedWingedHelmValues;
import com.tonywww.elder_bosses.platforms.item.PlatformArmorMaterials;
import java.util.function.Supplier;
//? if neoforge {
/*import net.minecraft.core.Holder;
*///?}
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
//?} else {
/*import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
*///?}

public final class ModItems {
    private static final MaleniaUnalloyedWingedHelmValues DEFAULT_HELM_VALUES =
        new MaleniaUnalloyedWingedHelmValues(3.0, 3.5, 0.11, 450, 0.85);

    //? if forge {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElderBosses.MOD_ID);
    //?} else {
    /*private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ElderBosses.MOD_ID);
    *///?}

    //? if forge {
    private static final ArmorMaterial UNALLOYED_GOLD =
            PlatformArmorMaterials.createUnalloyedGold(DEFAULT_HELM_VALUES);
    //?} else {
    /*private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, ElderBosses.MOD_ID);
    private static final DeferredHolder<ArmorMaterial, ArmorMaterial> UNALLOYED_GOLD =
            ARMOR_MATERIALS.register(
                "unalloyed_gold",
                                () -> PlatformArmorMaterials.createUnalloyedGold(DEFAULT_HELM_VALUES)
            );
    *///?}

    //? if forge {
    public static final Supplier<GoldenNeedleItem> GOLDEN_NEEDLE = ITEMS.register(
            "golden_needle",
            () -> new GoldenNeedleItem(new Item.Properties())
    );
    //?} else {
    /*public static final Supplier<GoldenNeedleItem> GOLDEN_NEEDLE = ITEMS.registerItem(
            "golden_needle",
            GoldenNeedleItem::new
    );
    *///?}
    public static final Supplier<Item> ROT_GODDESS_REMEMBRANCE = register("rot_goddess_remembrance");
    public static final Supplier<ConsecratedProstheticBladeItem> CONSECRATED_PROSTHETIC_BLADE = ITEMS.register(
            "consecrated_prosthetic_blade",
            ConsecratedProstheticBladeItem::new
    );
    public static final Supplier<UnalloyedWingedHelmItem> UNALLOYED_WINGED_HELM = ITEMS.register(
            "unalloyed_winged_helm",
            () -> new UnalloyedWingedHelmItem(DEFAULT_HELM_VALUES)
    );
    public static final Supplier<Item> SCARLET_AEONIA_CORE = register("scarlet_aeonia_core");
    public static final Supplier<Item> HALIGTREE_ROOT_FRAGMENT = register("haligtree_root_fragment");
    public static final Supplier<Item> GOD_AND_LORD_REMEMBRANCE =
            register("god_and_lord_remembrance");
    public static final Supplier<YoungLionGreatswordItem> YOUNG_LION_GREATSWORD =
            ITEMS.register("young_lion_greatsword", YoungLionGreatswordItem::new);
    public static final Supplier<Item> CIRCLET_OF_FADING_LIGHT =
            register("circlet_of_fading_light");
    public static final Supplier<Item> GATE_FRAGMENT = register("gate_fragment");
    public static final Supplier<Item> PUTRESCENCE_REMEMBRANCE = register("putrescence_remembrance");
    public static final Supplier<Item> CONGEALED_PUTRESCENCE = register("congealed_putrescence");
    public static final Supplier<Item> PUTRESCENCE_CLEAVER =
            ITEMS.register("putrescence_cleaver", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final Supplier<VortexOfPutrescenceItem> VORTEX_OF_PUTRESCENCE =
            ITEMS.register("vortex_of_putrescence", VortexOfPutrescenceItem::new);
    public static final Supplier<Item> RUNE_FRAGMENT = register("rune_fragment");
    public static final Supplier<Item> GREAT_RUNE_ARC = ITEMS.register("great_rune_arc",
            com.tonywww.elder_bosses.platforms.item.PlatformRuneArcItem::new);
    public static final Supplier<Item> MIQUELLA_GREAT_RUNE = ITEMS.register("miquella_great_rune",
            () -> new com.tonywww.elder_bosses.platforms.item.PlatformGreatRuneItem("miquella"));
    public static final Supplier<Item> RADAHN_GREAT_RUNE = ITEMS.register("radahn_great_rune",
            () -> new com.tonywww.elder_bosses.platforms.item.PlatformGreatRuneItem("radahn"));
    public static final Supplier<Item> MALENIA_GREAT_RUNE = ITEMS.register("malenia_great_rune",
            () -> new com.tonywww.elder_bosses.platforms.item.PlatformGreatRuneItem("malenia"));
    public static final Supplier<BlockItem> HALIGTREE_ROOT = registerBlock("haligtree_root", ModBlocks.HALIGTREE_ROOT);
    public static final Supplier<BlockItem> HALIGTREE_ALTAR = registerBlock("haligtree_altar", ModBlocks.HALIGTREE_ALTAR);
    public static final Supplier<BlockItem> HALIGTREE_SILT = registerBlock("haligtree_silt", ModBlocks.HALIGTREE_SILT);
    public static final Supplier<BlockItem> HALIGTREE_SILT_SLAB = registerBlock("haligtree_silt_slab", ModBlocks.HALIGTREE_SILT_SLAB);
    public static final Supplier<BlockItem> HALIGTREE_SHALLOW_WATER = registerBlock("haligtree_shallow_water", ModBlocks.HALIGTREE_SHALLOW_WATER);
    public static final Supplier<BlockItem> HALIGTREE_WHITE_PETALS = registerBlock("haligtree_white_petals", ModBlocks.HALIGTREE_WHITE_PETALS);
        public static final Supplier<BlockItem> WEATHERED_DIVINE_STONE = registerBlock("weathered_divine_stone", ModBlocks.WEATHERED_DIVINE_STONE);
        public static final Supplier<BlockItem> ROOT_RELIEF_STONE = registerBlock("root_relief_stone", ModBlocks.ROOT_RELIEF_STONE);
        public static final Supplier<BlockItem> PALE_SEDIMENT = registerBlock("pale_sediment", ModBlocks.PALE_SEDIMENT);
        public static final Supplier<BlockItem> CONSORT_ALTAR = registerBlock("consort_altar", ModBlocks.CONSORT_ALTAR);
        public static final Supplier<BlockItem> PUTRESCENT_ALTAR = registerBlock("putrescent_altar", ModBlocks.PUTRESCENT_ALTAR);
        public static final Supplier<BlockItem> DEEP_PURPLE_BLOOM = registerBlock("deep_purple_bloom", ModBlocks.DEEP_PURPLE_BLOOM);
        public static final Supplier<BlockItem> DIVINE_FLAGSTONE = registerBlock("divine_flagstone", ModBlocks.DIVINE_FLAGSTONE);
        public static final Supplier<BlockItem> CRACKED_DIVINE_FLAGSTONE = registerBlock("cracked_divine_flagstone", ModBlocks.CRACKED_DIVINE_FLAGSTONE);
        public static final Supplier<BlockItem> DIVINE_MASONRY = registerBlock("divine_masonry", ModBlocks.DIVINE_MASONRY);
        public static final Supplier<BlockItem> DIVINE_FOUNDATION = registerBlock("divine_foundation", ModBlocks.DIVINE_FOUNDATION);
        public static final Supplier<BlockItem> DIVINE_STONE_SLAB = registerBlock("divine_stone_slab", ModBlocks.DIVINE_STONE_SLAB);
        public static final Supplier<BlockItem> DIVINE_STONE_STAIRS = registerBlock("divine_stone_stairs", ModBlocks.DIVINE_STONE_STAIRS);
        public static final Supplier<BlockItem> DIVINE_BALUSTRADE = registerBlock("divine_balustrade", ModBlocks.DIVINE_BALUSTRADE);
        public static final Supplier<BlockItem> DIVINE_PILLAR = registerBlock("divine_pillar", ModBlocks.DIVINE_PILLAR);

    private ModItems() {
    }

        //? if forge {
        public static ArmorMaterial unalloyedGoldMaterial() {
                return UNALLOYED_GOLD;
        }
        //?} else {
        /*public static Holder<ArmorMaterial> unalloyedGoldMaterial() {
                return UNALLOYED_GOLD;
        }
        *///?}

        private static Supplier<BlockItem> registerBlock(String name, Supplier<? extends Block> block) {
                return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        }

        private static Supplier<Item> register(String name) {
        //? if forge {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
        //?} else {
        /*return ITEMS.registerItem(name, Item::new);
        *///?}
    }

    public static void register(IEventBus modBus) {
        //? if neoforge {
        /*ARMOR_MATERIALS.register(modBus);
        *///?}
        ITEMS.register(modBus);
    }
}
