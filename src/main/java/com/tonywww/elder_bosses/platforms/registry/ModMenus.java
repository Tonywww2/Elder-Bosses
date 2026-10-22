package com.tonywww.elder_bosses.platforms.registry;

import com.tonywww.elder_bosses.ElderBosses;
import com.tonywww.elder_bosses.platforms.menu.GodGrantedMenu;
import java.util.function.Supplier;
import net.minecraft.world.inventory.MenuType;
//? if forge {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.common.extensions.IForgeMenuType;
//?} else {
/*import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
*///?}

public final class ModMenus {
    //? if forge {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ElderBosses.MOD_ID);
    public static final Supplier<MenuType<GodGrantedMenu>> GOD_GRANTED = MENUS.register("god_granted", () -> IForgeMenuType.create(GodGrantedMenu::fromNetwork));
    //?} else {
    /*private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ElderBosses.MOD_ID);
    public static final Supplier<MenuType<GodGrantedMenu>> GOD_GRANTED = MENUS.register("god_granted", () -> IMenuTypeExtension.create(GodGrantedMenu::fromNetwork));
    *///?}
    public static void register(IEventBus bus) { MENUS.register(bus); }
}
