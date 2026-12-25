package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.ENGAGEMENT_HEIGHT;
import static com.tonywww.elder_bosses.arena.MountedScale.ENGAGEMENT_RADIUS;
import static com.tonywww.elder_bosses.arena.MountedScale.distance;

import com.tonywww.elder_bosses.combat.damage.DamageSourceOwnership;
import com.tonywww.elder_bosses.combat.targeting.BossAggro;
import com.tonywww.elder_bosses.combat.targeting.CreatureCombatMode;
import com.tonywww.elder_bosses.combat.targeting.EncounterBoundary;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** Server-side focus and damage participants for one practice encounter. */
final class TrialOpponents {
    private static final int AGGRESSION_TICKS = 160;
    private final MountedTrialEntity rider;
    private EncounterBoundary boundary;
    private final BossAggro aggro = new BossAggro();
    private final List<LivingEntity> roster = new ArrayList<>();
    private CreatureCombatMode mode = CreatureCombatMode.DISABLED;
    private double weight;
    private boolean configured;
    private UUID assignment;
    private long nextAssessment;
    private final Map<UUID, Threat> pressure = new HashMap<>();

    // A sliding, bounded contribution. A burst draws attention but cannot permanently monopolize it.
    private record Threat(long tick, double amount) {
        double at(long now) {
            return amount * Math.max(0, 1 - (now - tick) / (double) AGGRESSION_TICKS);
        }
    }

    TrialOpponents(MountedTrialEntity rider) {
        this.rider = rider;
    }

    void configure(CreatureCombatMode next, double weight) {
        if (configured && mode == next && this.weight == weight) return;
        // A mod may assign a duel before the first server tick has anchored the arena.
        if ((configured && mode != next) || !next.enabled()) reset();
        this.mode = next;
        this.weight = weight;
        configured = true;
    }

    /** External writes only. A forced focus must not narrow area damage to a one-on-one duel. */
    void assign(LivingEntity target) {
        assignment = target != null && !(target instanceof Player) && (!configured || mode.enabled())
                ? target.getUUID() : null;
        if (configured && !mode.enabled() && target != null && !(target instanceof Player)) {
            rider.combatTarget(null);
        }
    }

    EncounterBoundary boundary() {
        Vec3 arena = rider.arena();
        // Presence extends past the playable floor. A pillar may hide a participant, but never ejects one.
        if (boundary == null || !boundary.center().equals(arena)) {
            boundary = new EncounterBoundary(arena, ENGAGEMENT_RADIUS, arena.y - MountedTrialEntity.ARENA_HEIGHT,
                    arena.y + ENGAGEMENT_HEIGHT);
        }
        return boundary;
    }

    private boolean inside(LivingEntity entity) {
        return boundary().contains(entity.position());
    }

    boolean eligiblePlayer(Player player) {
        return player.level() == rider.level() && player.isAlive() && !player.isRemoved()
                && !player.isCreative() && !player.isSpectator() && inside(player)
                && !rider.isAlliedTo(player) && !player.isAlliedTo(rider);
    }

    private boolean eligibleCreature(LivingEntity creature) {
        // The trial mount is a nonliving proxy. BossAggro also rejects armor stand clones.
        return mode.enabled() && inside(creature) && BossAggro.canFight(rider, creature)
                && DamageSourceOwnership.playerOwner(creature).isEmpty();
    }

    boolean canReceive(DamageSource source) {
        Player owner = DamageSourceOwnership.playerOwner(source).orElse(null);
        if (owner != null) {
            return owner.level() == rider.level() && inside(owner)
                    && !rider.isAlliedTo(owner) && !owner.isAlliedTo(rider);
        }
        // The aggro helper intentionally ignores dead shooters. Their arrows still
        // need the creature damage gate rather than becoming environmental damage.
        Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        if (attacker instanceof Projectile projectile) attacker = projectile.getOwner();
        return !(attacker instanceof LivingEntity creature) || eligibleCreature(creature);
    }

    void challenge(LivingEntity creature) {
        if (eligibleCreature(creature)) aggro.recordAggression(creature, rider.level().getGameTime());
    }

    void damaged(LivingEntity owner, double loss) {
        if (owner == null || loss <= 0) return;
        if (owner instanceof Player player) {
            if (!eligiblePlayer(player)) return;
        } else {
            if (!eligibleCreature(owner)) return;
            aggro.recordAggression(owner, rider.level().getGameTime());
        }
        long now = rider.level().getGameTime();
        Threat old = pressure.get(owner.getUUID());
        double fraction = loss / Math.max(1, rider.getMaxHealth());
        pressure.put(owner.getUUID(), new Threat(now, Math.min(0.20, fraction + (old == null ? 0 : old.at(now)))));
    }

    /** Players currently in the fight. Creative, spectating and allied players are never on the roster. */
    int players() {
        int count = 0;
        for (LivingEntity candidate : roster) {
            if (candidate instanceof Player) count++;
        }
        return count;
    }

    int nearby(double radius) {
        int count = 0;
        for (LivingEntity candidate : roster) {
            if (candidate.distanceToSqr(rider) <= radius * radius) count++;
        }
        return count;
    }

    LivingEntity select() {
        roster.clear();
        for (Player player : rider.level().players()) {
            if (!eligiblePlayer(player)) continue;
            if (rider.moveKind() == MountedPattern.Move.DORMANT && !player.onGround()
                    && !pressure.containsKey(player.getUUID())) continue;
            roster.add(player);
        }
        boolean playersPresent = !roster.isEmpty();
        LivingEntity chosen = mode.enabled() && rider.level() instanceof ServerLevel level
                ? collectCreatures(level) : null;
        LivingEntity current = rider.getTarget();
        long now = rider.level().getGameTime();
        if (chosen == null && current != null && roster.contains(current)
                && (now < nextAssessment || MountedPattern.duration(rider.moveKind()) > 0)) {
            // Finish the advertised motion before comparing scores again.
            return current;
        }
        if (chosen == null && !roster.isEmpty()) {
            pressure.values().removeIf(entry -> now - entry.tick() >= AGGRESSION_TICKS);
            double best = 0;
            for (LivingEntity candidate : roster) {
                double bias = candidate instanceof Player || !playersPresent ? 1 : weight;
                if (bias <= 0) continue;
                Threat threat = pressure.get(candidate.getUUID());
                double bonus = threat == null ? 0 : 12 * threat.at(now);
                double score = bias * (1 + bonus) / (distance(4) + rider.distanceTo(candidate));
                if (candidate == current) score *= 1.2;
                if (score <= best) continue;
                if (!rider.hasLineOfSight(candidate)) score *= 0.2;
                if (score > best) {
                    chosen = candidate;
                    best = score;
                }
            }
            nextAssessment = now + 20;
        }
        if (current != chosen) rider.combatTarget(chosen);
        LivingEntity actual = rider.getTarget();
        if (actual == null || (actual != chosen && !roster.contains(actual))) return null;
        if (!(actual instanceof Player)) aggro.engage(rider);
        return actual;
    }

    /** External duel assignments are absolute. Other opponents still participate in area damage. */
    private LivingEntity collectCreatures(ServerLevel level) {
        LivingEntity locked = null;
        if (assignment != null) {
            if (level.getEntity(assignment) instanceof LivingEntity target && eligibleCreature(target)) {
                locked = target;
            } else {
                assignment = null;
            }
        }

        // Keep explicit targeting separate from BossAggro.candidates' single-target lock.
        // Retain other real attackers, but don't recruit an unrelated mob during a forced duel.
        aggro.prune(level.getGameTime(), AGGRESSION_TICKS);
        double range = Math.min(rider.getAttributeValue(Attributes.FOLLOW_RANGE),
                MountedTrialEntity.ARENA_RADIUS + ENGAGEMENT_RADIUS + MountedTrialEntity.ARENA_HEIGHT);
        LivingEntity focus = aggro.opponent(rider, locked == null ? mode : CreatureCombatMode.RETALIATE,
                range, this::eligibleCreature, this::inside);
        if (focus != null) {
            for (LivingEntity candidate : aggro.candidates(level, List.of(), focus, weight,
                    AGGRESSION_TICKS, this::eligibleCreature)) {
                roster.add(candidate);
            }
        }
        if (locked != null && !roster.contains(locked)) roster.add(locked);
        return locked;
    }

    Iterable<? extends LivingEntity> participants() {
        return roster;
    }

    void reset() {
        assignment = null;
        roster.clear();
        pressure.clear();
        nextAssessment = 0;
        aggro.clear();
        if (rider.getTarget() != null) rider.combatTarget(null);
    }
}
