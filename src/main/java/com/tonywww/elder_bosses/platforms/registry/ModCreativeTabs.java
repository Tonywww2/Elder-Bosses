package com.tonywww.elder_bosses.platforms.registry;

import com.tonywww.elder_bosses.ElderBosses;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
//?} else {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
*///?}

public final class ModCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ElderBosses.MOD_ID);

    public static final Supplier<CreativeModeTab> MAIN = TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.elder_bosses.main"))
                    .icon(() -> new ItemStack(ModItems.GOD_AND_LORD_REMEMBRANCE.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.GREAT_RUNE_ARC.get());
                        output.accept(ModItems.MIQUELLA_GREAT_RUNE.get());
                        output.accept(ModItems.RADAHN_GREAT_RUNE.get());
                        output.accept(ModItems.MALENIA_GREAT_RUNE.get());
                        output.accept(ModItems.GOLDEN_NEEDLE.get());
                        output.accept(ModItems.ROT_GODDESS_REMEMBRANCE.get());
                        output.accept(ModItems.CONSECRATED_PROSTHETIC_BLADE.get());
                        output.accept(ModItems.UNALLOYED_WINGED_HELM.get());
                        output.accept(ModItems.SCARLET_AEONIA_CORE.get());
                        output.accept(ModItems.HALIGTREE_ROOT_FRAGMENT.get());
                        output.accept(ModItems.GOD_AND_LORD_REMEMBRANCE.get());
                        output.accept(ModItems.YOUNG_LION_GREATSWORD.get());
                        output.accept(ModItems.CIRCLET_OF_FADING_LIGHT.get());
                        output.accept(ModItems.GATE_FRAGMENT.get());
                        output.accept(ModItems.PUTRESCENCE_REMEMBRANCE.get());
                        output.accept(ModItems.CONGEALED_PUTRESCENCE.get());
                        output.accept(ModItems.PUTRESCENCE_CLEAVER.get());
                        output.accept(ModItems.VORTEX_OF_PUTRESCENCE.get());
                        output.accept(ModItems.RUNE_FRAGMENT.get());
                        output.accept(ModItems.HALIGTREE_ROOT.get());
                        output.accept(ModItems.HALIGTREE_ALTAR.get());
                        output.accept(ModItems.HALIGTREE_SILT.get());
                        output.accept(ModItems.HALIGTREE_SILT_SLAB.get());
                        output.accept(ModItems.HALIGTREE_WHITE_PETALS.get());
                        output.accept(ModItems.WEATHERED_DIVINE_STONE.get());
                        output.accept(ModItems.ROOT_RELIEF_STONE.get());
                        output.accept(ModItems.PALE_SEDIMENT.get());
                        output.accept(ModItems.CONSORT_ALTAR.get());
                        output.accept(ModItems.PUTRESCENT_ALTAR.get());
                        output.accept(ModItems.DEEP_PURPLE_BLOOM.get());
                        output.accept(ModItems.DIVINE_FLAGSTONE.get());
                        output.accept(ModItems.CRACKED_DIVINE_FLAGSTONE.get());
                        output.accept(ModItems.DIVINE_MASONRY.get());
                        output.accept(ModItems.DIVINE_FOUNDATION.get());
                        output.accept(ModItems.DIVINE_STONE_SLAB.get());
                        output.accept(ModItems.DIVINE_STONE_STAIRS.get());
                        output.accept(ModItems.DIVINE_BALUSTRADE.get());
                        output.accept(ModItems.DIVINE_PILLAR.get());
                        com.tonywww.elder_bosses.platforms.region.RegionBlocks.display(output);
                    })
                    .build()
    );

    private ModCreativeTabs() {
    }

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
