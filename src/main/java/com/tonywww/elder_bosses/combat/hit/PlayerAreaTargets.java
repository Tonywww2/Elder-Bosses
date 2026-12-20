package com.tonywww.elder_bosses.combat.hit;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Untargeted attacks have no primary victim. Only a direct hit may opt a player into an area attack. */
public final class PlayerAreaTargets {
    private PlayerAreaTargets() {}

    public static boolean enemy(ServerPlayer player, LivingEntity target, LivingEntity primary) {
        if (target == player || !target.isAlive() || target.isAlliedTo(player)) return false;
        if (target instanceof TamableAnimal pet && pet.isOwnedBy(player)) return false;
        if (target instanceof AbstractHorse horse && player.getUUID().equals(horse.getOwnerUUID())) return false;
        if (target instanceof Player other) return target == primary && !other.isSpectator() && player.canHarmPlayer(other);
        return target == primary || target instanceof Enemy || target instanceof Mob mob && mob.getTarget() == player;
    }
}
