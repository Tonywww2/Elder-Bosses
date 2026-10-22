package com.tonywww.elder_bosses.platforms.compat;

import com.mojang.logging.LogUtils;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
//?} else {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
*///?}

/** Keep this entry point free of Curios types so the dependency remains optional. */
public final class PlatformCuriosCompat {
    private PlatformCuriosCompat() {
    }

    public static net.minecraft.world.item.ItemStack wornArc(net.minecraft.world.entity.LivingEntity entity) {
        return ModList.get().isLoaded("curios") ? PlatformRuneArcCurio.find(entity) : net.minecraft.world.item.ItemStack.EMPTY;
    }

    public static void runesChanged(net.minecraft.world.entity.player.Player player) {
        if (ModList.get().isLoaded("curios") && player instanceof net.minecraft.server.level.ServerPlayer server)
            PlatformGreatRuneEvents.clearInactiveRally(server);
    }

    public static boolean wearing(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.Item item) {
        if (!ModList.get().isLoaded("curios")) return false;
        return PlatformCurioItem.wearing(entity, item);
    }

    public static double staggerMultiplier(net.minecraft.world.entity.LivingEntity attacker) {
        return wearing(attacker, com.tonywww.elder_bosses.platforms.registry.ModItems.YOUNG_LION_GREATSWORD.get())
            ? 1 + com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig.current().accessories().greatswordStaggerBonus() : 1;
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(PlatformCuriosCompat::commonSetup);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        if (ModList.get().isLoaded("curios")) {
            event.enqueueWork(() -> {
                PlatformCurioItem.registerItems();
                PlatformRuneArcCurio.register();
                PlatformGreatRuneEvents.register();
                LogUtils.getLogger().info("Registered Elder Bosses Curios equipment and great rune arc");
            });
        }
    }
}
