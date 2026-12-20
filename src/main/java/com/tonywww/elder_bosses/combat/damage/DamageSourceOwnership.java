package com.tonywww.elder_bosses.combat.damage;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

public final class DamageSourceOwnership {
    private DamageSourceOwnership() {
    }

    /** Check the actual attacker before crediting an owner. A tame animal still deals creature damage. */
    public static boolean fromCreature(DamageSource source) {
        Entity causing = source.getEntity();
        Entity direct = source.getDirectEntity();
        return fromCreature(causing) || direct != causing && fromCreature(direct);
    }

    public static boolean fromCreature(Entity entity) {
        // Projectiles, lingering clouds and primed explosives can have indirect or dead shooters.
        for (int i = 0; i < 8 && entity != null; i++) {
            if (entity instanceof LivingEntity) return !(entity instanceof Player);
            if (!(entity instanceof TraceableEntity traceable)) break;
            entity = traceable.getOwner();
        }
        return false;
    }

    public static Optional<ServerPlayer> playerOwner(DamageSource source) {
        Entity causing = source.getEntity();
        if (causing instanceof ServerPlayer player) {
            return Optional.of(player);
        }
        Optional<ServerPlayer> causingOwner = playerOwner(causing);
        if (causingOwner.isPresent()) {
            return causingOwner;
        }
        return playerOwner(source.getDirectEntity());
    }

    public static Optional<ServerPlayer> playerOwner(Entity entity) {
        // Follow the same bounded chain for projectiles, clouds and other indirect damage.
        for (int i = 0; i < 8 && entity != null; i++) {
            if (entity instanceof ServerPlayer player) return Optional.of(player);
            if (entity instanceof TamableAnimal pet) entity = pet.getOwner();
            else if (entity instanceof TraceableEntity traceable) entity = traceable.getOwner();
            else break;
        }
        return Optional.empty();
    }
}
