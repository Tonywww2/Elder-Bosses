package com.tonywww.elder_bosses.platforms.item;

import com.tonywww.elder_bosses.platforms.compat.PlatformCuriosCompat;
import com.tonywww.elder_bosses.platforms.menu.GodGrantedMenu;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
//? if forge {
import net.minecraftforge.network.NetworkHooks;
//?}

public final class PlatformRuneArcItem extends Item {
    public PlatformRuneArcItem() { super(new Properties().stacksTo(1)); }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack arc = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) open(server, arc, hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : 40);
        return InteractionResultHolder.sidedSuccess(arc, level.isClientSide());
    }
    @Override public boolean overrideOtherStackedOnMe(ItemStack arc, ItemStack other, Slot slot,
            ClickAction action, Player player, SlotAccess carried) {
        if (action != ClickAction.SECONDARY || !other.isEmpty() || !slot.mayPickup(player)) return false;
        int location;
        if (slot.container == player.getInventory()) location = slot.getContainerSlot();
        else if (PlatformCuriosCompat.wornArc(player) == arc) location = -1;
        else return false;
        if (player instanceof ServerPlayer server) open(server, arc, location);
        return true;
    }
    private static void open(ServerPlayer player, ItemStack arc, int location) {
        var id = PlatformRuneArcData.identity(arc);
        var provider = new SimpleMenuProvider((containerId, inventory, owner) ->
                new GodGrantedMenu(containerId, inventory, location, id), Component.translatable("screen.elder_bosses.god_granted"));
        //? if forge {
        NetworkHooks.openScreen(player, provider, buffer -> { buffer.writeInt(location); buffer.writeUUID(id); });
        //?} else {
        /*player.openMenu(provider, buffer -> { buffer.writeInt(location); buffer.writeUUID(id); });
        *///?}
    }
    @Override
    //? if forge {
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
    //?} else {
    /*public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
    *///?}
        lines.add(Component.translatable("tooltip.elder_bosses.rune_arc.open").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.elder_bosses.rune_arc.capacity", PlatformRuneArcData.active(stack).size(), PlatformRuneArcData.limit(stack)).withStyle(ChatFormatting.GRAY));
        for (var rune : PlatformRuneArcData.active(stack)) lines.add(Component.translatable("tooltip.elder_bosses.rune_arc.active", new ItemStack(rune.item()).getHoverName()).withStyle(ChatFormatting.YELLOW));
    }
}
