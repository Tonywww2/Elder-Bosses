package com.tonywww.elder_bosses.combat.targeting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

/** Server-only creature opponents. UUIDs never keep an unloaded entity or its level alive. */
public final class BossAggro {
    private static final int SEARCH_INTERVAL = 10;
    private UUID assigned;
    private UUID opponent;
    private UUID lastChallenged;
    private long nextSearch;
    private final Map<UUID, Long> lastAggression = new HashMap<>();

    /** Only external Mob#setTarget calls create a hard lock. */
    public void assign(LivingEntity target) {
        assigned = target instanceof Player || target == null ? null : target.getUUID();
        opponent = null;
    }

    public boolean hasAssignment() {
        return assigned != null;
    }

    public void recordAggression(LivingEntity creature, long gameTime) {
        lastAggression.put(creature.getUUID(), gameTime);
        if (opponent == null) opponent = creature.getUUID();
    }

    /**
     * Give an idle combat mob a chance to engage through the normal, cancellable target hook.
     * Never replace its own target, add goals, or keep retrying after another mod declines.
     */
    public void engage(Mob boss) {
        LivingEntity target = boss.getTarget();
        if (!(target instanceof Mob mob) || mob.getUUID().equals(lastChallenged)) return;
        lastChallenged = mob.getUUID();
        if (!mob.isNoAi() && mob.getTarget() == null && mob.getAttribute(Attributes.ATTACK_DAMAGE) != null
                && canFight(boss, mob) && mob.canAttack(boss)) {
            mob.setTarget(boss);
        }
    }

    private static LivingEntity resolve(ServerLevel level, UUID id, Predicate<LivingEntity> eligible) {
        return id != null && level.getEntity(id) instanceof LivingEntity living && eligible.test(living)
                ? living : null;
    }

    /**
     * A duel outlives the damage scoring window, including intros and phase changes.
     * Only proactive mode searches the world, and only when no opponent remains.
     */
    public LivingEntity opponent(Mob boss, CreatureCombatMode mode, double range,
                                 Predicate<LivingEntity> eligible, Predicate<LivingEntity> insideArena) {
        if (!mode.enabled()) {
            if (assigned != null || opponent != null) clear();
            return null;
        }
        if (!(boss.level() instanceof ServerLevel level)) return null;
        LivingEntity locked = resolve(level, assigned, eligible);
        if (locked != null) return locked;
        assigned = null;
        LivingEntity current = resolve(level, opponent, eligible);
        if (current != null) return current;
        opponent = null;
        for (UUID id : lastAggression.keySet()) {
            LivingEntity attacker = resolve(level, id, eligible);
            if (attacker != null) {
                opponent = id;
                return attacker;
            }
        }
        if (mode != CreatureCombatMode.ALL_LIVING || level.getGameTime() < nextSearch) return null;
        nextSearch = level.getGameTime() + SEARCH_INTERVAL;
        LivingEntity nearest = null;
        double best = range * range;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox().inflate(range))) {
            double distance = boss.distanceToSqr(candidate);
            if (distance <= best && eligible.test(candidate) && insideArena.test(candidate)
                    && boss.hasLineOfSight(candidate)) {
                nearest = candidate;
                best = distance;
            }
        }
        if (nearest != null) opponent = nearest.getUUID();
        return nearest;
    }

    /** Keep player scaling separate. Zero weight gives players priority without disabling a duel. */
    public List<LivingEntity> candidates(ServerLevel level, List<? extends Player> players, LivingEntity focus,
                                         double weight, int windowTicks, Predicate<LivingEntity> eligible) {
        if (focus == null) return List.copyOf(players);
        if (assigned != null) return List.of(focus);
        if (!players.isEmpty() && weight == 0.0) return List.copyOf(players);
        List<LivingEntity> result = new ArrayList<>(players);
        result.add(focus);
        prune(level.getGameTime(), windowTicks);
        for (UUID id : lastAggression.keySet()) {
            if (id.equals(focus.getUUID())) continue;
            LivingEntity attacker = resolve(level, id, eligible);
            if (attacker != null) result.add(attacker);
        }
        return result;
    }

    /** Distant shooters can keep an encounter awake without making the boss leave its arena. */
    public boolean recentlyAttacked(ServerLevel level, int graceTicks, Predicate<LivingEntity> eligible) {
        for (var entry : lastAggression.entrySet()) {
            if (level.getGameTime() - entry.getValue() <= graceTicks
                    && resolve(level, entry.getKey(), eligible) != null) return true;
        }
        return false;
    }

    public void prune(long gameTime, int windowTicks) {
        lastAggression.values().removeIf(tick -> gameTime - tick >= Math.max(1, windowTicks));
    }

    public void clear() {
        assigned = opponent = lastChallenged = null;
        nextSearch = 0;
        lastAggression.clear();
    }

    public static boolean canFight(Mob boss, LivingEntity target) {
        return target != boss && !(target instanceof Player) && !(target instanceof ArmorStand)
                && target.level() == boss.level() && target.isAlive() && !target.isRemoved()
                && !target.isSpectator() && !target.isInvulnerable() && target.isAttackable()
                && !boss.isAlliedTo(target) && !target.isAlliedTo(boss);
    }

    /** Mod projectiles may supply their shooter only on the direct entity. */
    public static Optional<LivingEntity> creatureAttacker(DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null) attacker = source.getDirectEntity();
        if (attacker instanceof Projectile projectile) attacker = projectile.getOwner();
        return attacker instanceof LivingEntity living && !(living instanceof Player) && living.isAlive()
                ? Optional.of(living) : Optional.empty();
    }
}
