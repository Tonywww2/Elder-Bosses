package com.tonywww.elder_bosses.platforms.item;

import com.tonywww.elder_bosses.item.GreatRune;
import com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
//? if neoforge {
/*import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
*///?}

public final class PlatformRuneArcData {
    public static final String KEY = "ElderBossesRuneArc";
    private static final GreatRune[] RUNES = GreatRune.values();
    private PlatformRuneArcData() {}
    public static CompoundTag read(ItemStack arc) {
        //? if forge {
        CompoundTag root = arc.getTag();
        return root == null ? new CompoundTag() : root.getCompound(KEY).copy();
        //?} else {
        /*return arc.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
        *///?}
    }
    public static void write(ItemStack arc, CompoundTag state) {
        //? if forge {
        arc.getOrCreateTag().put(KEY, state.copy());
        //?} else {
        /*CustomData.update(DataComponents.CUSTOM_DATA, arc, root -> root.put(KEY, state.copy()));
        *///?}
    }
    public static UUID identity(ItemStack arc) {
        var state = read(arc);
        if (!state.hasUUID("Id")) { state.putUUID("Id", UUID.randomUUID()); write(arc, state); }
        return state.getUUID("Id");
    }
    public static boolean matches(ItemStack arc, UUID id) {
        var state = read(arc);
        return state.hasUUID("Id") && state.getUUID("Id").equals(id);
    }
    public static int limit(ItemStack arc) {
        return limit(read(arc));
    }
    private static int limit(CompoundTag state) {
        return state.contains("MaxActiveRunes", Tag.TAG_ANY_NUMERIC)
                ? Math.max(1, Math.min(128, state.getInt("MaxActiveRunes")))
                : PlatformEquipmentConfig.current().greatRunes().defaultActiveLimit();
    }
    public static boolean stored(ItemStack arc, GreatRune rune) { return stored(read(arc), rune); }
    private static boolean stored(CompoundTag state, GreatRune rune) { return state.getCompound("StoredRunes").contains(rune.id(), Tag.TAG_COMPOUND); }
    private static GreatRune rune(String id) {
        for (var rune : RUNES) if (rune.id().equals(id)) return rune;
        return null;
    }
    public static List<GreatRune> active(ItemStack arc) {
        return active(read(arc));
    }
    private static List<GreatRune> active(CompoundTag state) {
        var entries = state.getList("ActiveRunes", Tag.TAG_STRING);
        if (entries.isEmpty()) return List.of();
        var result = new ArrayList<GreatRune>(RUNES.length);
        var stored = state.getCompound("StoredRunes");
        int limit = limit(state), mask = 0;
        for (var entry : entries) {
            var rune = rune(entry.getAsString());
            if (rune != null && (mask & rune.bit()) == 0 && stored.contains(rune.id(), Tag.TAG_COMPOUND)) {
                result.add(rune); mask |= rune.bit();
                if (result.size() >= limit) break;
            }
        }
        return List.copyOf(result);
    }
    public static int storedMask(ItemStack arc) {
        var state = read(arc); int mask = 0;
        for (var rune : RUNES) if (stored(state, rune)) mask |= rune.bit();
        return mask;
    }
    public static int activeMask(ItemStack arc) {
        var state = read(arc); var stored = state.getCompound("StoredRunes");
        int limit = limit(state), mask = 0;
        for (var entry : state.getList("ActiveRunes", Tag.TAG_STRING)) {
            var rune = rune(entry.getAsString());
            if (rune != null && (mask & rune.bit()) == 0 && stored.contains(rune.id(), Tag.TAG_COMPOUND)) {
                mask |= rune.bit();
                if (Integer.bitCount(mask) >= limit) break;
            }
        }
        return mask;
    }
    public static boolean store(ItemStack arc, ItemStack runeStack, Player player) {
        var rune = GreatRune.from(runeStack);
        if (rune == null) return false;
        var state = read(arc);
        if (stored(state, rune)) return false;
        var stored = state.getCompound("StoredRunes");
        ItemStack one = runeStack.copy(); one.setCount(1);
        //? if forge {
        stored.put(rune.id(), one.save(new CompoundTag()));
        //?} else {
        /*stored.put(rune.id(), one.saveOptional(player.registryAccess()));
        *///?}
        state.put("StoredRunes", stored); write(arc, state);
        return true;
    }
    public static boolean toggle(ItemStack arc, GreatRune rune) {
        var state = read(arc);
        if (!stored(state, rune)) return false;
        var active = new ArrayList<>(active(state));
        if (!active.remove(rune)) {
            if (active.size() >= limit(state)) active.remove(0);
            active.add(rune);
        }
        var list = new ListTag();
        for (var selected : active) list.add(StringTag.valueOf(selected.id()));
        state.put("ActiveRunes", list); write(arc, state);
        return true;
    }
}
