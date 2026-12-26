package com.tonywww.elder_bosses.platforms.region;

import com.tonywww.elder_bosses.ElderBosses;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
//?} else {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
*///?}

public final class RegionBlocks {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ElderBosses.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ElderBosses.MOD_ID);
    private static final Map<String, Supplier<? extends Block>> MATERIALS = new LinkedHashMap<>();

    private RegionBlocks() {}

    public static void register(IEventBus bus) {
        material("belurat_sandstone", () -> new Block(stone()));
        material("belurat_bricks", () -> new Block(stone()));
        material("belurat_tiles", () -> new Block(stone()));
        material("belurat_rosette", () -> new Block(stone()));
        material("belurat_cornice", () -> new Block(stone()));
        material("belurat_roof", () -> new Block(stone()));
        material("enir_marble", () -> new Block(stone()));
        material("enir_fluted_pillar", () -> new RotatedPillarBlock(stone()));
        material("enir_inlay", () -> new Block(stone()));
        material("haligtree_ashwood", () -> new RotatedPillarBlock(timber()));
        material("elphael_bricks", () -> new Block(stone()));
        material("elphael_marble", () -> new Block(stone()));
        material("elphael_inlay", () -> new Block(stone()));
        material("verdigris_tiles", () -> new Block(stone()));
        material("thorn_lattice", () -> new Block(sealed()));
        material("belurat_brick_stairs", () -> new RegionStair(block("belurat_bricks"), stone()));
        material("belurat_brick_slab", () -> new SlabBlock(stone()));
        material("belurat_brick_wall", () -> new WallBlock(stone()));
        material("belurat_roof_stairs", () -> new RegionStair(block("belurat_roof"), stone()));
        material("belurat_roof_slab", () -> new SlabBlock(stone()));
        material("enir_marble_stairs", () -> new RegionStair(block("enir_marble"), stone()));
        material("enir_marble_slab", () -> new SlabBlock(stone()));
        material("enir_marble_wall", () -> new WallBlock(stone()));
        material("elphael_brick_stairs", () -> new RegionStair(block("elphael_bricks"), stone()));
        material("elphael_brick_slab", () -> new SlabBlock(stone()));
        material("elphael_brick_wall", () -> new WallBlock(stone()));
        material("elphael_marble_stairs", () -> new RegionStair(block("elphael_marble"), stone()));
        material("elphael_marble_slab", () -> new SlabBlock(stone()));
        material("elphael_marble_wall", () -> new WallBlock(stone()));
        material("verdigris_tile_stairs", () -> new RegionStair(block("verdigris_tiles"), stone()));
        material("verdigris_tile_slab", () -> new SlabBlock(stone()));
        mechanism("belurat_gateway", 1, 0, 2, 15, 16, 14);
        mechanism("ordina_gateway", 1, 0, 2, 15, 16, 14);
        mechanism("legacy_return", 1, 0, 1, 15, 11, 15);
        mechanism("legacy_rest", 2, 0, 2, 14, 14, 14);
        mechanism("sluice_winch", 0, 0, 2, 16, 14, 14);
        mechanism("chain_winch", 0, 0, 2, 16, 14, 14);
        mechanism("legacy_lift", 2, 0, 2, 14, 15, 14);
        mechanism("ordina_candle", 3, 0, 3, 13, 16, 13);
        mechanism("thorn_seal", 1, 0, 1, 15, 16, 15);
        mechanism("legacy_cache", 1, 0, 3, 15, 11, 13);
        mechanism("legacy_latch", 1, 0, 2, 15, 14, 14);
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    public static Block block(String id) { return MATERIALS.get(id).get(); }

    public static void display(CreativeModeTab.Output output) {
        MATERIALS.forEach((id, supplier) -> {
            // Interior controls are authored at fixed locations. Only the two gateways are portable.
            Block block = supplier.get();
            if (!id.equals("thorn_lattice") && (!(block instanceof RegionControl) || id.endsWith("_gateway"))) {
                output.accept(block);
            }
        });
    }

    private static void material(String id, Supplier<Block> factory) {
        var result = BLOCKS.register(id, factory);
        MATERIALS.put(id, result);
        ITEMS.register(id, () -> new BlockItem(result.get(), new Item.Properties()));
    }

    private static void mechanism(String id, int x0, int y0, int z0, int x1, int y1, int z1) {
        material(id, () -> new RegionControl(id, Block.box(x0, y0, z0, x1, y1, z1),
                sealed().noOcclusion().lightLevel(state -> state.getValue(RegionControl.LIT) ? 13 : 6)));
    }

    private static Properties stone() {
        return Properties.of().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY).sound(SoundType.STONE)
                .strength(1.8F, 6.0F).requiresCorrectToolForDrops();
    }

    private static Properties timber() {
        return Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(2F,3F);
    }

    private static Properties sealed() {
        return Properties.of().mapColor(MapColor.COLOR_BROWN).sound(SoundType.DEEPSLATE)
                .strength(-1.0F, 3600000.0F).pushReaction(PushReaction.BLOCK).noLootTable();
    }

    private static final class RegionStair extends StairBlock {
        RegionStair(Block base, Properties properties) { super(base.defaultBlockState(), properties); }
    }
}
