package com.tonywww.elder_bosses.region.guard;

import com.tonywww.elder_bosses.combat.damage.DamageSourceOwnership;
import com.tonywww.elder_bosses.platforms.region.guard.PlatformRegionGuard;
import com.tonywww.elder_bosses.platforms.registry.ModEntities;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A persistent, bounded sentry. No natural spawning, boss participation or global AI scans. */
public final class RegionGuardEntity extends PlatformRegionGuard {
    public interface Hooks {
        default void onDeath(ServerLevel level, RegionGuardEntity guard) {}
        default boolean shouldRemain(ServerLevel level, RegionGuardEntity guard) { return true; }
        default boolean isSafe(ServerLevel level, Vec3 point) { return false; }
        default boolean ballistaDisabled(ServerLevel level, RegionGuardEntity guard) { return false; }
    }

    private static volatile Hooks hooks = new Hooks() {};
    private final GuardKind kind;
    final GuardCombat combat = new GuardCombat(this);
    private GuardPost post;
    private boolean checked, notified, returning, engaged, tethered, ballista, opening;
    private long vacantSince = -1, nextBlock, pauseUntil;
    private int retreatTicks;

    public RegionGuardEntity(EntityType<? extends RegionGuardEntity> type, Level level, GuardKind kind) {
        super(type, level);
        this.kind = kind;
        xpReward = kind.elite() ? 9 : 3;
    }

    public static void installHooks(Hooks value) { hooks = Objects.requireNonNull(value); }

    /** Home is the feet block. The encounter ledger supplies the UUID, also on chunk re-entry. */
    public static RegionGuardEntity spawn(ServerLevel level, BlockPos home, String kind, String encounterId,
                                          String postId, AABB bounds, float yaw, BlockPos patrolEnd, UUID id) {
        if (level.getEntity(id) instanceof RegionGuardEntity guard) {
            return guard.isAlive() && guard.home().equals(home) && guard.postId().equals(postId) ? guard : null;
        }
        if (!level.hasChunkAt(home)) return null;
        var unit = ModEntities.GUARDS.get(GuardKind.resolve(kind)).get().create(level);
        if (unit == null) return null;
        unit.setUUID(id);
        unit.setPersistenceRequired();
        unit.post = new GuardPost(home, kind, encounterId, postId, bounds, yaw, patrolEnd);
        unit.tethered = kind.equals("tether_guard");
        unit.ballista = kind.equals("ballista_archer") && !hooks.ballistaDisabled(level, unit);
        unit.prepareOpening();
        if (!unit.placeAtHome(level)) return null;
        return level.addFreshEntity(unit) ? unit : null;
    }

    public GuardKind kind() { return kind; }
    public String postId() { return post == null ? "" : post.id(); }
    public String encounterId() { return post == null ? "" : post.encounter(); }
    public BlockPos home() { return post == null ? blockPosition() : post.home(); }
    public boolean operatingBallista() { return ballista; }
    public boolean tethered() { return tethered; }
    AABB bounds() { return post.bounds(); }

    private void prepareOpening() {
        opening = post.kind().equals("beam_captain") || post.kind().equals("alarm_guard");
    }

    private boolean placeAtHome(ServerLevel level) {
        // A player may have built over the original feet block. Search only loaded ground nearby.
        for (BlockPos candidate : BlockPos.withinManhattan(home(), 2, 1, 2)) {
            Vec3 pos = Vec3.atBottomCenterOf(candidate);
            if (!inside(level, pos) || !level.hasChunkAt(candidate) || !supported(level, pos)) continue;
            if (!level.noCollision(this, getBoundingBox().move(pos.subtract(position())))) continue;
            moveTo(pos.x, pos.y, pos.z, post.yaw(), 0);
            face(post.yaw());
            setDeltaMovement(Vec3.ZERO);
            fallDistance = 0;
            return true;
        }
        return false;
    }

    public void resetPost() {
        if (!(level() instanceof ServerLevel server) || !isAlive() || post == null || retreatTicks > 0) return;
        combat.reset();
        halt();
        if (!placeAtHome(server)) return;
        clearFire();
        removeAllEffects();
        setHealth(getMaxHealth());
        setAbsorptionAmount(0);
        setLastHurtByMob(null);
        engaged = returning = false;
        vacantSince = -1;
        pauseUntil = server.getGameTime() + 30;
        prepareOpening();
    }

    /** Squad defeat is not a kill and never pays loot or records an extra casualty. */
    public void retreat() {
        if (retreatTicks > 0 || isRemoved()) return;
        combat.reset();
        halt();
        retreatTicks = 40;
    }

    public void tetherTo(BlockPos pos) {
        if (tethered) anchor(pos.immutable());
    }

    public void cutTether() {
        if (!tethered) return;
        tethered = false;
        anchor(null);
        combat.interrupt(30);
        playSound(SoundEvents.LEASH_KNOT_BREAK, .9F, .75F);
    }

    public void disableBallista() {
        if (!ballista) return;
        ballista = false;
        combat.interrupt(40);
        playSound(SoundEvents.CHAIN_BREAK, 1, .55F);
    }

    boolean inside(ServerLevel level, Vec3 point) {
        return bounds().contains(point) && !hooks.isSafe(level, point);
    }

    boolean eligible(ServerLevel level, ServerPlayer player) {
        return player.level() == level && player.isAlive() && !player.isRemoved()
                && !player.isSpectator() && !player.isCreative() && inside(level, player.position());
    }

    static boolean supported(Level level, Vec3 point) {
        if (!level.hasChunkAt(BlockPos.containing(point))) return false;
        return !level.noCollision(new AABB(point.x - .14, point.y - 1.15, point.z - .14,
                point.x + .14, point.y + .04, point.z + .14));
    }

    @Override public void move(MoverType cause, Vec3 velocity) {
        if (post != null && level() instanceof ServerLevel server && velocity.horizontalDistanceSqr() > .000001) {
            Vec3 next = position().add(velocity.x, 0, velocity.z);
            if (!inside(server, next) || !supported(server, next) || ballista || kind == GuardKind.CHIME_BLOOM) {
                velocity = new Vec3(0, velocity.y, 0);
                halt();
            }
        }
        super.move(cause, velocity);
    }

    @Override public int getMaxFallDistance() { return 1; }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean shouldDespawnInPeaceful() { return post == null || !post.managed(); }

    void halt() {
        getNavigation().stop();
        setZza(0);
        setXxa(0);
        setSpeed(0);
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    private void face(float yaw) {
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    void face(Vec3 point) {
        Vec3 direction = point.subtract(position());
        if (direction.horizontalDistanceSqr() > .0001) {
            face((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
        }
    }

    Vec3 postFacing() { return Vec3.directionFromRotation(0, post.yaw()); }

    @Override protected void customServerAiStep() {
        if (!(level() instanceof ServerLevel server) || !isAlive()) return;
        if (post == null) { // Allow /summon for builders without registering a campaign post.
            post = new GuardPost(blockPosition(), kind.id(), "", "", getBoundingBox().inflate(16, 6, 16),
                    getYRot(), null);
        }
        if (post.managed() && (!checked || (tickCount + getId()) % 20 == 0)) {
            checked = true;
            if (!hooks.shouldRemain(server, this)) retreat();
        }
        if (retreatTicks > 0) {
            if (--retreatTicks == 0 || distanceToSqr(Vec3.atBottomCenterOf(home())) < 1) discard();
            else if (retreatTicks % 10 == 9) walkTo(Vec3.atBottomCenterOf(home()), 1);
            return;
        }
        if (!inside(server, position()) || getY() < home().getY() - 5) {
            combat.reset();
            halt();
            placeAtHome(server);
            return;
        }
        if (server.getDifficulty() == Difficulty.PEACEFUL) {
            if (engaged) resetPost();
            return;
        }
        if (ballista && hooks.ballistaDisabled(server, this)) disableBallista();
        if (engaged && server.getGameTime() % 5 == 0) {
            boolean occupied = false;
            for (ServerPlayer player : server.players()) {
                if (eligible(server, player)) {
                    occupied = true;
                    break;
                }
            }
            if (occupied) vacantSince = -1;
            else if (vacantSince < 0) vacantSince = server.getGameTime();
            else if (server.getGameTime() - vacantSince >= 100) {
                resetPost();
                return;
            }
        }
        if (ballista) {
            // A flanker reaching the crank pulls the operator off the bridge firing lane.
            for (var player : server.players()) {
                if (distanceToSqr(player) > 25 || !eligible(server, player) || !hasLineOfSight(player)
                        || GuardCombat.horizontal(player.position().subtract(position())).dot(postFacing()) >= .25) continue;
                if (moveInProgress() == GuardMove.BALLISTA && elapsed() < GuardMove.BALLISTA.impact) combat.interrupt(15);
                face(player.position());
                combat.tick(server);
                return;
            }
        }
        if (combat.tick(server)) return;
        // Stagger path construction and line-of-sight checks across nearby guards.
        if ((tickCount + getId()) % 5 != 0) return;
        var move = opening ? (kind == GuardKind.BEAM_GUARD ? GuardMove.SALUTE : GuardMove.ALARM)
                : combat.nextMove();
        ServerPlayer target = null;
        double closest = Double.MAX_VALUE;
        boolean occupied = false;
        for (ServerPlayer player : server.players()) {
            if (!eligible(server, player)) continue;
            occupied = true;
            double distance = distanceToSqr(player);
            if (distance >= closest || !combat.detect(player, move)) continue;
            closest = distance;
            target = player;
        }
        if (target == null) {
            if (engaged) {
                halt();
            } else if (occupied || server.hasNearbyAlivePlayer(getX(), getY(), getZ(), 40)) {
                patrol(server);
            }
            return;
        }
        engaged = true;
        vacantSince = -1;
        if (!combat.available(server, move, target)) {
            halt();
            return;
        }
        if (move == GuardMove.BOLT && closest < 9) {
            Vec3 away = GuardCombat.horizontal(position().subtract(target.position()));
            Vec3 retreat = position().add(away.scale(2));
            if (inside(server, retreat) && supported(server, retreat)) walkTo(retreat, .9);
            else halt();
            return;
        }
        if (move.ranged() || move.form == GuardMove.Form.CALL
                || closest <= move.reach * move.reach && Math.abs(getY() - target.getY()) < 1.8) {
            if (combat.start(server, target, move)) opening = false;
        } else if (getNavigation().isDone() || (tickCount + getId()) % 10 == 0) {
            walkTo(target.position(), 1);
        }
    }

    private void patrol(ServerLevel level) {
        if (post.patrol() == null || level.getGameTime() < pauseUntil || !getNavigation().isDone()) return;
        Vec3 endpoint = Vec3.atBottomCenterOf(returning ? home() : post.patrol());
        if (distanceToSqr(endpoint) < 1.1) {
            returning = !returning;
            pauseUntil = level.getGameTime() + 30;
        } else if (!walkTo(endpoint, .62)) {
            pauseUntil = level.getGameTime() + 30;
            returning = !returning;
        }
    }

    void recall() {
        if (!engaged && post.patrol() != null) {
            returning = true;
            walkTo(Vec3.atBottomCenterOf(home()), 1);
        }
    }

    private boolean walkTo(Vec3 point, double speed) {
        if (kind == GuardKind.CHIME_BLOOM || ballista || !level().hasChunkAt(BlockPos.containing(point))) return false;
        return getNavigation().moveTo(point.x, point.y, point.z, speed);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || post == null || source.is(DamageTypes.GENERIC_KILL))
            return super.hurt(source, amount);
        if (retreatTicks > 0 || server.getDifficulty() == Difficulty.PEACEFUL) return false;
        var owner = DamageSourceOwnership.playerOwner(source).orElse(null);
        if (owner != null && (owner.level() != server || !inside(server, owner.position()))) return false;
        Vec3 origin = source.getSourcePosition();
        double front = origin == null ? 0 : GuardCombat.horizontal(origin.subtract(position()))
                .dot(Vec3.directionFromRotation(0, getYRot()));
        if (tethered && owner != null) {
            flashTether();
            if (front > .25 && server.getGameTime() >= nextBlock) {
                nextBlock = server.getGameTime() + 60;
                playSound(SoundEvents.SHIELD_BLOCK, .85F, 1.2F);
                return false;
            }
        }
        float before = getHealth();
        boolean hit = super.hurt(source, combat.overturned() ? amount * 1.25F : amount);
        if (hit && getHealth() < before && isAlive()) {
            engaged = true;
            vacantSince = -1;
            combat.onHurt(front);
        }
        return hit;
    }

    @Override public void die(DamageSource source) {
        super.die(source);
        if (!notified && dead && post != null && post.managed() && level() instanceof ServerLevel server) {
            notified = true;
            hooks.onDeath(server, this);
            // A leader's death may retire the squad. Cancel their pending impacts in this tick,
            // without waiting for the next periodic ledger check on each survivor.
            if (kind.elite()) {
                for (var ally : server.getEntitiesOfClass(RegionGuardEntity.class, bounds())) {
                    if (ally != this && ally.isAlive() && encounterId().equals(ally.encounterId())
                            && !hooks.shouldRemain(server, ally)) ally.retreat();
                }
            }
        }
    }

    @Override protected String guardLoot() {
        return switch (kind) {
            case WELL_BEETLE, TILE_CROW, BOG_MOTH, WOOD_BEETLE, LEAF_STITCHER, CHIME_BLOOM, HOLLOW_CLAW ->
                    "entities/region_foragers";
            default -> "entities/region_sentries";
        };
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) {
        return kind.elite() ? SoundEvents.IRON_GOLEM_HURT : SoundEvents.ARMOR_STAND_HIT;
    }

    @Override protected SoundEvent getDeathSound() {
        return kind.elite() ? SoundEvents.IRON_GOLEM_DEATH : SoundEvents.ARMOR_STAND_BREAK;
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (post == null) return;
        CompoundTag data = post.save();
        data.putBoolean("Opening", opening);
        data.putBoolean("Tethered", tethered);
        anchor().ifPresent(pos -> data.putLong("Tether", pos.asLong()));
        data.putLong("BlockAfter", nextBlock);
        data.putBoolean("Ballista", ballista);
        data.putBoolean("Engaged", engaged);
        data.putBoolean("Returning", returning);
        data.putLong("VacantSince", vacantSince);
        data.putLong("PauseUntil", pauseUntil);
        data.putInt("Retreat", retreatTicks);
        combat.save(data);
        tag.put("GuardPost", data);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.contains("GuardPost")) return;
        CompoundTag data = tag.getCompound("GuardPost");
        post = GuardPost.read(data);
        opening = data.getBoolean("Opening");
        tethered = data.getBoolean("Tethered");
        anchor(tethered && data.contains("Tether") ? BlockPos.of(data.getLong("Tether")) : null);
        nextBlock = data.getLong("BlockAfter");
        ballista = data.getBoolean("Ballista");
        engaged = data.getBoolean("Engaged");
        returning = data.getBoolean("Returning");
        vacantSince = data.getLong("VacantSince");
        pauseUntil = data.getLong("PauseUntil");
        retreatTicks = data.getInt("Retreat");
        checked = false;
        combat.load(data);
    }
}
