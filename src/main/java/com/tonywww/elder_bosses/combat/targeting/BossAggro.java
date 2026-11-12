package com.tonywww.elder_bosses.combat.targeting;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

/**
 * Server-side boss aggro from non-player creatures.
 *
 * <p>An assigned target is one written to the boss by code outside its own AI, such as another mod or
 * a command. The boss holds it until it becomes ineligible. Creatures that recently damaged the boss
 * compete with players for focus at a configured weight. Both are transient, like vanilla mob targets.
 */
public final class BossAggro {
    private UUID assigned;
    private final Map<UUID, Long> lastAggression = new HashMap<>();

    /** Players keep their normal selection rules; clearing the target also releases the lock. */
    public void assign(LivingEntity boss, LivingEntity target) {
        assigned = target == null || target == boss || target instanceof Player ? null : target.getUUID();
    }

    public Optional<UUID> assigned() {
        return Optional.ofNullable(assigned);
    }

    public void releaseAssigned() {
        assigned = null;
    }

    public void recordAggression(LivingEntity creature, long gameTime) {
        if (creature != null && !(creature instanceof Player)) lastAggression.put(creature.getUUID(), gameTime);
    }

    public boolean aggressive(LivingEntity target, long gameTime, int windowTicks) {
        Long last = lastAggression.get(target.getUUID());
        return last != null && gameTime - last < Math.max(1, windowTicks);
    }

    public Set<UUID> aggressors(long gameTime, int windowTicks) {
        prune(gameTime, windowTicks);
        return Set.copyOf(lastAggression.keySet());
    }

    public void prune(long gameTime, int windowTicks) {
        lastAggression.values().removeIf(tick -> gameTime - tick >= Math.max(1, windowTicks));
    }

    public void clear() {
        assigned = null;
        lastAggression.clear();
    }

    /** The non-player creature that caused this damage; damage caused by a player is excluded. */
    public static Optional<LivingEntity> creatureAttacker(DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null && source.getDirectEntity() instanceof Projectile projectile) attacker = projectile.getOwner();
        return attacker instanceof LivingEntity living && !(living instanceof Player) && living.isAlive()
                ? Optional.of(living)
                : Optional.empty();
    }
}
