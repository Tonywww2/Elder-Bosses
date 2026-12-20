package com.tonywww.elder_bosses.platforms.registry;

import com.tonywww.elder_bosses.ElderBosses;
import com.tonywww.elder_bosses.platforms.block.ConsortAltarBlock;
import com.tonywww.elder_bosses.platforms.block.DeepPurpleBloomBlock;
import com.tonywww.elder_bosses.platforms.block.PaleSedimentBlock;
import com.tonywww.elder_bosses.platforms.block.RootReliefBlock;
import com.tonywww.elder_bosses.platforms.block.DivineStairBlock;
import com.tonywww.elder_bosses.platforms.block.HaligtreeSurfaceBlock;
import com.tonywww.elder_bosses.platforms.block.HaligtreeSiltSlabBlock;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
//?} else {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
*///?}

public final class ModBlocks {
    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, ElderBosses.MOD_ID);

    public static final Supplier<Block> WEATHERED_DIVINE_STONE = BLOCKS.register(
            "weathered_divine_stone", () -> new Block(stoneProperties()));
    public static final Supplier<RootReliefBlock> ROOT_RELIEF_STONE = BLOCKS.register(
            "root_relief_stone", () -> new RootReliefBlock(stoneProperties()));
    public static final Supplier<PaleSedimentBlock> PALE_SEDIMENT = BLOCKS.register(
            "pale_sediment", () -> new PaleSedimentBlock(stoneProperties()));
    public static final Supplier<ConsortAltarBlock> CONSORT_ALTAR = BLOCKS.register(
            "consort_altar", () -> new ConsortAltarBlock(stoneProperties()));
    public static final Supplier<ConsortAltarBlock> PUTRESCENT_ALTAR = BLOCKS.register(
            "putrescent_altar", () -> new ConsortAltarBlock(stoneProperties().lightLevel(state -> 5)));
    public static final Supplier<DeepPurpleBloomBlock> DEEP_PURPLE_BLOOM = BLOCKS.register(
            "deep_purple_bloom", () -> new DeepPurpleBloomBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.FLOWERING_AZALEA)
                    .strength(.6F).lightLevel(state -> 14)));
    public static final Supplier<Block> FISSURE_SEAL = BLOCKS.register("fissure_seal", () -> new Block(
            stoneProperties().strength(-1, 3600000).lightLevel(state -> 6).noLootTable()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final Supplier<Block> DIVINE_FLAGSTONE = BLOCKS.register(
            "divine_flagstone", () -> new Block(stoneProperties()));
    public static final Supplier<Block> CRACKED_DIVINE_FLAGSTONE = BLOCKS.register(
            "cracked_divine_flagstone", () -> new Block(stoneProperties()));
    public static final Supplier<Block> DIVINE_MASONRY = BLOCKS.register(
            "divine_masonry", () -> new Block(stoneProperties()));
    public static final Supplier<Block> DIVINE_FOUNDATION = BLOCKS.register(
            "divine_foundation", () -> new Block(stoneProperties()));
    public static final Supplier<SlabBlock> DIVINE_STONE_SLAB = BLOCKS.register(
            "divine_stone_slab", () -> new SlabBlock(stoneProperties()));
    public static final Supplier<DivineStairBlock> DIVINE_STONE_STAIRS = BLOCKS.register(
            "divine_stone_stairs", () -> new DivineStairBlock(stoneProperties()));
    public static final Supplier<WallBlock> DIVINE_BALUSTRADE = BLOCKS.register(
            "divine_balustrade", () -> new WallBlock(stoneProperties()));
    public static final Supplier<RotatedPillarBlock> DIVINE_PILLAR = BLOCKS.register(
            "divine_pillar", () -> new RotatedPillarBlock(stoneProperties()));

    private ModBlocks() {
    }

    public static final Supplier<RotatedPillarBlock> HALIGTREE_ROOT = BLOCKS.register(
            "haligtree_root", () -> new RotatedPillarBlock(stoneProperties().strength(3.0F).sound(net.minecraft.world.level.block.SoundType.WOOD)));
    public static final Supplier<Block> HALIGTREE_ALTAR = BLOCKS.register(
            "haligtree_altar", () -> new Block(stoneProperties().strength(4.0F).lightLevel(state -> 4)));
    public static final Supplier<Block> HALIGTREE_SILT = BLOCKS.register(
            "haligtree_silt", () -> new Block(stoneProperties().strength(1.0F)));
    public static final Supplier<SlabBlock> HALIGTREE_SILT_SLAB = BLOCKS.register(
            "haligtree_silt_slab", () -> new HaligtreeSiltSlabBlock(stoneProperties().strength(1.0F)));
    // Registry compatibility for existing worlds; new templates use waterlogged silt slabs.
    public static final Supplier<HaligtreeSurfaceBlock> HALIGTREE_SHALLOW_WATER = BLOCKS.register(
            "haligtree_shallow_water", () -> new HaligtreeSurfaceBlock(stoneProperties().strength(0.2F)));
    public static final Supplier<HaligtreeSurfaceBlock> HALIGTREE_WHITE_PETALS = BLOCKS.register(
            "haligtree_white_petals", () -> new HaligtreeSurfaceBlock(stoneProperties().strength(0.1F)));

    private static BlockBehaviour.Properties stoneProperties() {
        //? if forge {
        return BlockBehaviour.Properties.copy(Blocks.CALCITE);
        //?} else {
        /*return BlockBehaviour.Properties.ofFullCopy(Blocks.CALCITE);
        *///?}
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }
}
