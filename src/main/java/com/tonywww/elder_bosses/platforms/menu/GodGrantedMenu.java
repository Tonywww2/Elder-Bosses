package com.tonywww.elder_bosses.platforms.menu;

import com.tonywww.elder_bosses.item.GreatRune;
import com.tonywww.elder_bosses.platforms.compat.PlatformCuriosCompat;
import com.tonywww.elder_bosses.platforms.item.PlatformRuneArcData;
import com.tonywww.elder_bosses.platforms.registry.ModItems;
import com.tonywww.elder_bosses.platforms.registry.ModMenus;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The server owns item storage and activation; the client only sends vanilla menu button IDs. */
public final class GodGrantedMenu extends AbstractContainerMenu {
    private final Player owner;
    private final int location;
    private final UUID arcId;
    private final ContainerData state;
    private boolean depositing;
    private final SimpleContainer input = new SimpleContainer(1) {
        @Override public void setChanged() {
            super.setChanged();
            if (depositing || !(owner instanceof ServerPlayer) || !stillValid(owner)) return;
            ItemStack incoming = getItem(0);
            if (incoming.isEmpty()) return;
            depositing = true;
            try {
                if (PlatformRuneArcData.store(arc(), incoming, owner)) {
                    incoming.shrink(1); setItem(0, incoming);
                    owner.level().playSound(null, owner.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, .5F, .8F);
                    owner.getInventory().setChanged(); broadcastChanges();
                }
            } finally { depositing = false; }
        }
    };
    public static GodGrantedMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buffer) {
        return new GodGrantedMenu(id, inventory, buffer.readInt(), buffer.readUUID());
    }
    public GodGrantedMenu(int id, Inventory inventory, int location, UUID arcId) {
        super(ModMenus.GOD_GRANTED.get(), id);
        this.owner = inventory.player; this.location = location; this.arcId = arcId;
        state = owner instanceof ServerPlayer ? new ContainerData() {
            @Override public int get(int index) {
                return switch (index) { case 0 -> PlatformRuneArcData.storedMask(arc()); case 1 -> PlatformRuneArcData.activeMask(arc()); default -> PlatformRuneArcData.limit(arc()); };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return 3; }
        } : new SimpleContainerData(3);
        addDataSlots(state);
        addSlot(new Slot(input, 0, 162, 74) {
            @Override public int getMaxStackSize() { return 1; }
            @Override public boolean mayPlace(ItemStack stack) {
                var rune = GreatRune.from(stack);
                return rune != null && !stored(rune);
            }
        });
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addPlayerSlot(inventory, 9 + row * 9 + col, 90 + col * 18, 142 + row * 18);
        for (int col = 0; col < 9; col++) addPlayerSlot(inventory, col, 90 + col * 18, 200);
    }
    private void addPlayerSlot(Inventory inventory, int index, int x, int y) {
        addSlot(new Slot(inventory, index, x, y) {
            @Override public boolean mayPickup(Player player) { return index != location; }
            @Override public boolean mayPlace(ItemStack stack) { return index != location; }
        });
    }
    public ItemStack arc() {
        return location == -1 ? PlatformCuriosCompat.wornArc(owner)
                : location >= 0 && location < owner.getInventory().getContainerSize() ? owner.getInventory().getItem(location) : ItemStack.EMPTY;
    }
    public boolean stored(GreatRune rune) { return (state.get(0) & rune.bit()) != 0; }
    public java.util.List<GreatRune> storedRunes() {
        return java.util.Arrays.stream(GreatRune.values()).filter(this::stored).toList();
    }
    public boolean active(GreatRune rune) { return (state.get(1) & rune.bit()) != 0; }
    public int activeCount() { return Integer.bitCount(state.get(1)); }
    public int activeLimit() { return Math.max(1, state.get(2)); }
    @Override public boolean stillValid(Player player) { return player == owner && player.isAlive() && arc().is(ModItems.GREAT_RUNE_ARC.get()) && PlatformRuneArcData.matches(arc(), arcId); }
    @Override public void clicked(int slotId, int button, ClickType type, Player player) {
        if (type == ClickType.SWAP && button == location) return;
        super.clicked(slotId, button, type, player);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var stack = slot.getItem(); var original = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, slots.size(), false)) return ItemStack.EMPTY;
        } else if (!slots.get(0).mayPlace(stack) || !moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack); return original;
    }
    @Override public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer) || !stillValid(player)) return false;
        if (button < 0 || button >= GreatRune.values().length) return false;
        if (!PlatformRuneArcData.toggle(arc(), GreatRune.values()[button])) return false;
        PlatformCuriosCompat.runesChanged(player);
        player.getInventory().setChanged(); broadcastChanges();
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, .4F, 1.2F);
        return true;
    }
    @Override public void removed(Player player) { super.removed(player); if (player instanceof ServerPlayer) clearContainer(player, input); }
}
