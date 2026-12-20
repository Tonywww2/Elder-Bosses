package com.tonywww.elder_bosses.network;

import com.tonywww.elder_bosses.item.EquipmentSettings;
import net.minecraft.network.FriendlyByteBuf;

/** Server-to-client only; independent of whether Curios is installed. */
public record EquipmentSettingsPacket(EquipmentSettings settings) {
    public EquipmentSettingsPacket {
        java.util.Objects.requireNonNull(settings);
    }

    public void write(FriendlyByteBuf buffer) {
        writeWeapon(buffer, settings.blade());
        writeWeapon(buffer, settings.greatsword());
        var skills = settings.putrescence();
        buffer.writeDouble(skills.chopDamageRatio());
        buffer.writeDouble(skills.chopRadius());
        buffer.writeVarInt(skills.chopIntervalTicks());
        buffer.writeVarInt(skills.cleaverCooldownTicks());
        buffer.writeDouble(skills.vortexDamage());
        buffer.writeDouble(skills.vortexRadius());
        buffer.writeVarInt(skills.vortexSlowTicks());
        buffer.writeVarInt(skills.vortexCooldownTicks());
        buffer.writeDouble(settings.needleRotCapacity());
        buffer.writeDouble(settings.needleHolyResistance());
        var accessories = settings.accessories();
        buffer.writeDouble(accessories.bladeAttackSpeed());
        buffer.writeVarInt(accessories.comboHits());
        buffer.writeVarInt(accessories.comboDurationTicks());
        for (double bonus : accessories.comboDamageBonuses()) buffer.writeDouble(bonus);
        buffer.writeDouble(accessories.helmRotCapacity());
        buffer.writeDouble(accessories.helmRotDamageReduction());
        buffer.writeDouble(accessories.greatswordStaggerBonus());
        buffer.writeDouble(accessories.gravityChance());
        buffer.writeVarInt(accessories.gravityCooldownTicks());
        buffer.writeDouble(accessories.gravityRadius());
        buffer.writeDouble(accessories.gravityDamageRatio());
        buffer.writeVarInt(accessories.gravitySlowLevel());
        buffer.writeVarInt(accessories.gravitySlowTicks());
        buffer.writeDouble(accessories.circletHolyResistanceBonus());
        buffer.writeDouble(accessories.circletHolyDamageRatio());
        var runes = settings.greatRunes();
        buffer.writeVarInt(runes.defaultActiveLimit());
        buffer.writeDouble(runes.radahnHealthBonus());
        buffer.writeDouble(runes.radahnDamageBonus());
        buffer.writeVarInt(runes.rallyWindowTicks());
        buffer.writeDouble(runes.rallyRatio());
        buffer.writeVarInt(runes.rallyIntervalTicks());
        buffer.writeDouble(runes.rallyPerSecondFlat());
        buffer.writeDouble(runes.rallyPerSecondHealthRatio());
        buffer.writeDouble(runes.tameHealth());
        buffer.writeBoolean(runes.tamingEnabled());
    }

    public static EquipmentSettingsPacket read(FriendlyByteBuf buffer) {
        return new EquipmentSettingsPacket(new EquipmentSettings(readWeapon(buffer), readWeapon(buffer),
            new EquipmentSettings.Putrescence(buffer.readDouble(), buffer.readDouble(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readDouble(), buffer.readDouble(), buffer.readVarInt(), buffer.readVarInt()),
            buffer.readDouble(), buffer.readDouble(), new com.tonywww.elder_bosses.item.AccessorySettings(
                buffer.readDouble(), buffer.readVarInt(), buffer.readVarInt(),
                java.util.List.of(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
                buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readVarInt(),
                buffer.readDouble(), buffer.readDouble(), buffer.readVarInt(), buffer.readVarInt(), buffer.readDouble(), buffer.readDouble()),
            new com.tonywww.elder_bosses.item.GreatRuneSettings(
                buffer.readVarInt(), buffer.readDouble(), buffer.readDouble(), buffer.readVarInt(),
                buffer.readDouble(), buffer.readVarInt(), buffer.readDouble(), buffer.readDouble(),
                buffer.readDouble(), buffer.readBoolean())));
    }

    private static void writeWeapon(FriendlyByteBuf buffer, EquipmentSettings.Weapon values) {
        buffer.writeDouble(values.attackDamage());
        buffer.writeDouble(values.attackSpeed());
        buffer.writeVarInt(values.durability());
        buffer.writeVarInt(values.enchantability());
    }

    private static EquipmentSettings.Weapon readWeapon(FriendlyByteBuf buffer) {
        return new EquipmentSettings.Weapon(buffer.readDouble(), buffer.readDouble(), buffer.readVarInt(), buffer.readVarInt());
    }
}
