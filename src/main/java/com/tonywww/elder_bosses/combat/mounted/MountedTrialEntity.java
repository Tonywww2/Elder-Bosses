package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.arena.MountedScale;
import com.tonywww.elder_bosses.combat.damage.DamageSourceOwnership;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedRanges.Key;
import com.tonywww.elder_bosses.combat.mounted.TrialCombo.Intent;
import com.tonywww.elder_bosses.combat.targeting.BossAggro;
import com.tonywww.elder_bosses.combat.targeting.EncounterBoundary;
import com.tonywww.elder_bosses.platforms.arena.FissureProgress;
import com.tonywww.elder_bosses.platforms.compat.PlatformCuriosCompat;
import com.tonywww.elder_bosses.platforms.config.MountedBaseAttributes;
import com.tonywww.elder_bosses.platforms.config.PlatformBossConfig;
import com.tonywww.elder_bosses.platforms.config.MountedTrialSettings;
import com.tonywww.elder_bosses.platforms.entity.PlatformBossAttributes;
import com.tonywww.elder_bosses.platforms.entity.PlatformMonster;
import com.tonywww.elder_bosses.platforms.registry.ModEntities;
import com.tonywww.elder_bosses.platforms.registry.ModItems;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/** Mounted encounter shared by the fissure, the practice court and unbound summons. */
public final class MountedTrialEntity extends PlatformMonster {
    public static final double ARENA_RADIUS = MountedArenaSite.RADIUS;
    public static final double ARENA_HEIGHT = MountedScale.ARENA_HEIGHT;
    public static final float FOOTPRINT = 1.7F * SCALE;
    public static final float HEIGHT = 3.3F * SCALE;
    private static final double SPLIT_REACH = MountedScale.distance(21);
    private static final EntityDataAccessor<CompoundTag> FRAME =
            SynchedEntityData.defineId(MountedTrialEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final EntityDataAccessor<CompoundTag> FROST =
            SynchedEntityData.defineId(MountedTrialEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Byte> METER =
            SynchedEntityData.defineId(MountedTrialEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> STAGGER_DURATION =
            SynchedEntityData.defineId(MountedTrialEntity.class, EntityDataSerializers.INT);
    private static final byte INACTIVE = 0, ENGAGED = 1, ARENA_ENGAGED = 2;
    private static final EntityDataAccessor<Byte> ENGAGEMENT =
            SynchedEntityData.defineId(MountedTrialEntity.class, EntityDataSerializers.BYTE);

    private static final EntityDataAccessor<Boolean> GHOST =
            SynchedEntityData.defineId(MountedTrialEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> HITBOXES =
            SynchedEntityData.defineId(MountedTrialEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Optional<UUID>> HEALTH_BAR_ID =
            SynchedEntityData.defineId(MountedTrialEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private final ServerBossEvent healthBar = new ServerBossEvent(getDisplayName(),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private final TrialTactics tactics = new TrialTactics();
    private final TrialFloor floor = new TrialFloor(this);
    private final TrialHits hits = new TrialHits(this);
    private final TrialOpponents opponents = new TrialOpponents(this);
    private final TrialStagger stagger = new TrialStagger();
    private final TrialFrost frost = new TrialFrost();
    private MountedRanges hitboxes = MountedRanges.DEFAULTS;
    private MountedTrialSettings settings;
    private long settingsTick = Long.MIN_VALUE;
    private TrialFrame frame = TrialFrame.EMPTY;
    private TrialMountEntity mount;
    private MountedArenaSite site;
    private Rotation fissureRotation;
    private boolean resumeOnGround;
    private boolean invalidArena;
    private boolean fissureVictory;
    private final List<ItemStack> rewards = new ArrayList<>();
    private float previousVeil;
    private float veil;
    private float previousGhostLight;
    private float ghostLight;
    private Vec3 safePoint;
    private boolean seenOpening;
    private boolean pulsePending;
    private boolean pivoted;
    private boolean opening = true;
    private Vec3 heading = new Vec3(0, 0, 1);
    private int actionTarget = -1;
    private Intent pendingMove = Intent.NONE;
    private Intent ridingGoal = Intent.NONE;
    private boolean ridingMagic;
    private Move followUp = Move.IDLE;
    private int chainLength;
    private int reactionTarget = -1;
    private int peakPlayers;
    private int ready;
    private int nextDecision;
    private int lastAttackTick;

    public MountedTrialEntity(EntityType<? extends MountedTrialEntity> type, Level level) {
        super(type, level);
        // Boss event IDs are generated independently of entity UUIDs and vary on reload.
        if (!level.isClientSide) entityData.set(HEALTH_BAR_ID, Optional.of(healthBar.getId()));
        setPersistenceRequired();
        PlatformBossAttributes.enableBossHealthRange(this);
        setHealth(getMaxHealth());
    }

    public static AttributeSupplier.Builder createAttributes(MountedBaseAttributes attributes) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, attributes.baseHealth())
                .add(Attributes.ATTACK_DAMAGE, attributes.attackDamage())
                .add(Attributes.MOVEMENT_SPEED, attributes.movementSpeed())
                .add(Attributes.FOLLOW_RANGE, attributes.followRange())
                .add(Attributes.KNOCKBACK_RESISTANCE, attributes.knockbackResistance())
                .add(Attributes.ARMOR, attributes.armor())
                .add(Attributes.ARMOR_TOUGHNESS, attributes.armorToughness());
    }

    @Override
    protected void definePlatformSynchedData(SynchedDataRegistrar registrar) {
        registrar.define(FRAME, new CompoundTag());
        registrar.define(FROST, new CompoundTag());
        registrar.define(METER, (byte) 0);
        registrar.define(STAGGER_DURATION, 0);
        registrar.define(ENGAGEMENT, INACTIVE);
        registrar.define(GHOST, false);
        registrar.define(HITBOXES, new CompoundTag());
        registrar.define(HEALTH_BAR_ID, Optional.empty());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (HITBOXES.equals(accessor) && level().isClientSide) {
            hitboxes = MountedRanges.decode(entityData.get(HITBOXES));
        }
        if (FRAME.equals(accessor)) {
            var tag = entityData.get(FRAME);
            frame = TrialFrame.decode(tag);
            fissureRotation = tag.contains("FissureRotation") ? Rotation.valueOf(tag.getString("FissureRotation")) : null;
        }
    }

    public Move moveKind() { return frame.move(); }
    public Vec3 arena() { return frame == TrialFrame.EMPTY ? position() : frame.arena(); }
    public Vec3 center() { return frame.center(); }
    public Vec3 aim() { return frame.aim(); }
    public Vec3 forward() { return frame.forward(); }
    public Vec3 initialFacing() { return frame.initialFacing(); }
    public boolean ghostPhase() { return entityData.get(GHOST); }
    public Rotation fissureRotation() { return fissureRotation; }
    public float ghostLight(float partial) {
        return previousGhostLight + partial * (ghostLight - previousGhostLight);
    }
    public boolean engaged() { return entityData.get(ENGAGEMENT) != INACTIVE; }

    @Override
    public Component getName() {
        if (!hasCustomName() && (fissureRotation != null || site != null && site.fissure())) {
            return Component.translatable("entity.elder_bosses.putrescent_knight");
        }
        return super.getName();
    }

    public void bindArena(MountedArenaSite arenaSite) {
        if (level().isClientSide || site != null || safePoint != null) throw new IllegalStateException("Already placed");
        site = arenaSite;
        healthBar.setName(getDisplayName());
        setArenaStart(site.home());
    }

    /** Use the same local footing as ordinary movement, without starting a new encounter. */
    public boolean trySpawnAt(Vec3 target) {
        Vec3 point = floor.walk(null, target);
        if (point == null || Math.abs(point.y - site.home().y) > Math.ceil(getBbWidth() * .5)) return false;
        var box = getBoundingBox().move(point.subtract(position()));
        if (!level().noCollision(this, box)
                || !level().getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isSpectator()).isEmpty()) {
            return false;
        }
        if (!point.equals(position())) setArenaStart(point);
        return true;
    }

    private void setArenaStart(Vec3 point) {
        safePoint = point;
        moveTo(safePoint.x, safePoint.y, safePoint.z, 0, 0);
        face(site.facing());
        setNoGravity(true);
        broadcast(new TrialFrame(Move.DORMANT, level().getGameTime(), site.center(), safePoint, safePoint, site.facing()));
    }

    public boolean belongsTo(MountedArenaSite arenaSite) {
        return arenaSite.equals(site);
    }

    boolean eligibleViewer(Player player) { return opponents.eligiblePlayer(player); }

    @Override
    public boolean shouldBeSaved() {
        return site != null && site.fissure() && !invalidArena && super.shouldBeSaved();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (site == null || !site.fissure()) return;
        CompoundTag data = new CompoundTag();
        data.putLong("Origin", site.origin().asLong());
        data.putInt("ArenaRadius", MountedArenaSite.RADIUS);
        data.putString("Rotation", site.rotation().name());
        data.putBoolean("Ghost", ghostPhase());
        data.putBoolean("PulsePending", pulsePending);
        data.putBoolean("Opening", opening);
        data.putBoolean("SeenOpening", seenOpening);
        data.putBoolean("Pivoted", pivoted);
        data.putInt("PeakPlayers", peakPlayers);
        data.put("Tactics", tactics.save(tickCount));
        if (fissureVictory && moveKind() == Move.DEFEATED) {
            ListTag drops = new ListTag();
            for (ItemStack stack : rewards) {
                //? if forge {
                drops.add(stack.save(new CompoundTag()));
                //?} else {
                /*drops.add(stack.saveOptional(registryAccess()));
                *///?}
            }
            data.put("VictoryDrops", drops);
        }
        tag.put("Fissure", data);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.contains("Fissure", Tag.TAG_COMPOUND)) return;
        var data = tag.getCompound("Fissure");
        site = new MountedArenaSite(net.minecraft.core.BlockPos.of(data.getLong("Origin")),
                Rotation.valueOf(data.getString("Rotation")), true);
        // A differently sized arena cannot contain the current paths. Release its claim
        // once the entity has joined the level, before running any encounter logic.
        invalidArena = data.getInt("ArenaRadius") != MountedArenaSite.RADIUS;
        if (invalidArena) return;
        healthBar.setName(getDisplayName());
        entityData.set(GHOST, data.getBoolean("Ghost"));
        healthBar.setColor(ghostPhase() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.BLUE);
        pulsePending = data.getBoolean("PulsePending");
        opening = data.getBoolean("Opening");
        seenOpening = data.getBoolean("SeenOpening");
        pivoted = data.getBoolean("Pivoted");
        peakPlayers = data.getInt("PeakPlayers");
        tactics.restore(data.getCompound("Tactics"), tickCount);
        setNoGravity(true);
        face(site.facing());
        // Loading can happen before adjacent chunks are available. Resolve the floor on the first server tick.
        safePoint = position();
        resumeOnGround = getHealth() > 0;
        rewards.clear();
        fissureVictory = !resumeOnGround && data.contains("VictoryDrops", Tag.TAG_LIST);
        if (fissureVictory) {
            for (var saved : data.getList("VictoryDrops", Tag.TAG_COMPOUND)) {
                //? if forge {
                var stack = ItemStack.of((CompoundTag) saved);
                //?} else {
                /*var stack = ItemStack.parseOptional(registryAccess(), (CompoundTag) saved);
                *///?}
                if (!stack.isEmpty()) rewards.add(stack);
            }
        }
        Move move = resumeOnGround ? Move.DORMANT : Move.DEFEATED;
        long start = level().getGameTime() - (resumeOnGround ? 0 : deathTime);
        broadcast(new TrialFrame(move, start, site.center(), position(), safePoint, heading));
    }

    public float arenaVeil(float partialTick) {
        return previousVeil + partialTick * (veil - previousVeil);
    }

    public float frostProgress(int playerEntityId) {
        return entityData.get(FROST).getFloat(Integer.toString(playerEntityId));
    }

    void applyFrost(LivingEntity target) {
        frost.hit(this, target, moveKind(), settings);
    }

    private void syncFrost() {
        CompoundTag changes = frost.changes(settings.frostThreshold());
        if (changes != null) entityData.set(FROST, changes);
    }

    public int staggerDuration() { return entityData.get(STAGGER_DURATION); }
    public float strain() { return Math.max(0, entityData.get(METER)) * 0.01F; }
    public boolean ownsHealthBar(UUID id) { return id.equals(entityData.get(HEALTH_BAR_ID).orElse(null)); }
    public boolean staggerProtected() { return entityData.get(METER) < 0; }

    public float moveTick(float partialTick) {
        return frame.tick(level().getGameTime(), partialTick);
    }

    public Vec3 visualPosition(float partialTick) {
        if (moveKind() == Move.LANDING || moveKind() == Move.DEFEATED) return frame.landing(moveTick(partialTick));
        if (moveKind() == Move.STAGGER) return center();
        if (MountedPattern.split(moveKind())) {
            float phase = frame.phase(level().getGameTime(), partialTick);
            Vec3 at = frame.rider(phase);
            if (phase < 28) return at;
            Vec3 standing = TrialSurface.visualStand(level(), at, arena().y, FOOTPRINT, getY());
            return standing != null ? standing : position();
        }
        if (moveKind() == Move.GALLOP) return new Vec3(xOld, yOld, zOld).lerp(position(), partialTick);
        if (moveKind() == Move.RELAY || moveKind() == Move.WHEEL || MountedTechnique.travels(moveKind())) {
            float tick = moveTick(partialTick);
            Vec3 at = switch (moveKind()) {
                case RELAY -> frame.relayRider(tick);
                case WHEEL -> MountedTechnique.wheelPosition(frame.origin(), frame.initialFacing(), forward(), tick);
                default -> MountedTechnique.position(moveKind(), center(), aim(), tick);
            };
            Vec3 standing = TrialSurface.visualStand(level(), at, arena().y, FOOTPRINT, getY());
            return standing != null ? standing : position();
        }
        if (MountedPattern.duration(moveKind()) > 0) return center();
        return new Vec3(xOld, yOld, zOld).lerp(position(), partialTick);
    }

    @Override protected boolean canUseDimensionTravel() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldDespawnInPeaceful() { return site == null && super.shouldDespawnInPeaceful(); }

    @Override
    public void travel(Vec3 input) {
        if (safePoint != null && !level().isClientSide) {
            setDeltaMovement(Vec3.ZERO);
        } else {
            super.travel(input);
        }
    }

    public MountedRanges hitboxes() { return hitboxes; }

    private void refreshSettings() {
        long now = level().getGameTime();
        if (settingsTick == now) return;
        settingsTick = now;
        settings = PlatformBossConfig.mountedTrial();
        if (hitboxes != settings.hitboxes()) {
            hitboxes = settings.hitboxes();
            entityData.set(HITBOXES, hitboxes.encode());
        }
        opponents.configure(settings.creatureCombatMode(), settings.creatureTargetWeight());
        stagger.configure(settings, getMaxHealth(), now);
    }

    @Override
    public void setTarget(LivingEntity target) {
        super.setTarget(target);
        if (!level().isClientSide && opponents != null) {
            refreshSettings();
            opponents.assign(getTarget());
        }
    }

    // Internal selection must not masquerade as an external hard lock.
    void combatTarget(LivingEntity target) {
        if (target != getTarget()) super.setTarget(target);
    }

    Iterable<? extends LivingEntity> participants() {
        return opponents.participants();
    }

    double attackDamage(MountedDamage key) {
        return settings.damage(key).evaluate(getAttributeValue(Attributes.ATTACK_DAMAGE)) * settings.damageMultiplier();
    }

    boolean canContinueAttack() {
        return isAlive() && !stagger.pending(level().getGameTime());
    }

    @Override
    public void tick() {
        if (invalidArena) {
            discard();
            return;
        }
        super.tick();
        if (level().isClientSide) {
            previousVeil = veil;
            veil = isAlive() && entityData.get(ENGAGEMENT) == ARENA_ENGAGED ? Math.min(1, veil + 0.025F) : Math.max(0, veil - 0.05F);
            previousGhostLight = ghostLight;
            ghostLight = ghostPhase() && isAlive() ? Math.min(1, ghostLight + 1F / 60) : Math.max(0, ghostLight - .025F);
            return;
        }
        if (!isAlive()) return;
        refreshSettings();
        long now = level().getGameTime();
        if (resumeOnGround) {
            // Chunks are serialized before removal. Apply the unload policy on the first live tick,
            // when terrain queries are safe. A saved death sequence never enters this branch.
            resumeOnGround = false;
            if (settings.unloadResetsFight()) {
                resetTrial();
                return;
            }
            stopAction(Move.DORMANT);
            if (isRemoved()) return;
        }
        if (moveKind() == Move.DEFEATED) {
            // A revival hook may have restored health after vanilla death processing.
            fissureVictory = false;
            rewards.clear();
            deathTime = 0;
            stopAction(Move.DORMANT);
            if (isRemoved()) return;
        }
        if (safePoint == null) {
            if (participation.size() > 0) {
                participation.tick((ServerLevel) level(), level().players().stream()
                        .filter(opponents::eligiblePlayer).toList(), settings.disengageGraceTicks());
                if (participation.shouldReset(false)) {
                    resetTrial();
                    return;
                }
            }
            if (site != null) {
                // No accessible tread on the last reset. Keep the fixed arena instead of
                // binding a new fight to the bottom of a hole or an unloaded edge.
                if (tickCount % 10 == 0) returnToStart();
                return;
            }
            if (!onGround()) return;
            safePoint = position();
            setNoGravity(true);
            double yaw = Math.toRadians(getYRot());
            heading = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            broadcast(new TrialFrame(Move.DORMANT, level().getGameTime(), position(), position(), position(), heading));
        }

        if (site != null && level().getDifficulty() == Difficulty.PEACEFUL) {
            if (moveKind() != Move.DORMANT || getHealth() < getMaxHealth() || ghostPhase()) resetTrial();
            return;
        }
        // Gravity is suspended during the encounter. Re-seat idle actors after terrain edits.
        if (MountedPattern.duration(moveKind()) == 0 && tickCount % 8 == 0) {
            Vec3 ground = floor.walk(position(), position());
            if (ground == null || Math.abs(ground.y - getY()) > .001) {
                stopAction(moveKind());
                if (safePoint == null) return;
            }
        }
        boolean inFlight = moveKind() == Move.LANDING
                || MountedPattern.split(moveKind()) && lastAttackTick > 12 && lastAttackTick < 28;
        // A push out of the playable area should correct the stance, not heal a live encounter.
        if (site != null && (position().subtract(arena()).horizontalDistanceSqr() > ARENA_RADIUS * ARENA_RADIUS
                || !inFlight && Math.abs(getY() - arena().y) > ARENA_HEIGHT)) {
            stopAction(moveKind() == Move.DORMANT ? Move.DORMANT : Move.IDLE);
            if (isRemoved() || safePoint == null) return;
            ready = nextDecision = tickCount + 8;
        }
        entityData.set(METER, stagger.meter(now));
        LivingEntity target = isNoAi() ? null : opponents.select();
        if (target == null && moveKind() == Move.DORMANT && participation.size() == 0
                && !ghostPhase() && !pulsePending && opening && getHealth() >= getMaxHealth()) return;
        participation.tick((ServerLevel) level(), isNoAi() ? List.of() : participants(),
                settings.disengageGraceTicks());
        if (participation.shouldReset(target != null && !(target instanceof Player))) {
            resetTrial();
            return;
        }
        entityData.set(ENGAGEMENT, site == null ? ENGAGED : ARENA_ENGAGED);
        frost.tick(participants(), now, settings);
        syncFrost();
        if (target == null) {
            if (moveKind() != Move.LEASH) {
                if (moveKind() != Move.STAGGER || !stagger.stunned(now)) stopAction(Move.LEASH);
                combatTarget(null);
                healthBar.removeAllPlayers();
            }
            return;
        }
        scaleHealth();
        checkPhase();
        healthBar.setProgress(Math.min(1, getHealth() / getMaxHealth()));
        for (Player player : level().players()) {
            if (player instanceof ServerPlayer viewer) {
                if (opponents.eligiblePlayer(viewer)) healthBar.addPlayer(viewer);
                else healthBar.removePlayer(viewer);
            }
        }

        if (advanceStagger(now)) return;
        if (moveKind() == Move.DORMANT) {
            Vec3 facing = toward(target);
            begin(new TrialFrame(Move.INTRO, now, arena(), position(), position(), facing, position(), heading));
            face(facing);
            MountedSound.EMERGE.play(level(), position(), 0.88F);
            return;
        }
        if (moveKind() == Move.LEASH) {
            begin(Move.IDLE, position(), heading);
            ready = tickCount + 16;
            nextDecision = ready;
        }
        int duration = MountedPattern.duration(moveKind());
        if (duration == 0) {
            if (tryReaction(target)) return;
            chooseAction(target);
            return;
        }
        int tick = (int) moveTick(0);
        // A suspended ticking chunk must never skip straight through telegraphs into damage.
        if (tick != lastAttackTick + 1 || tick > duration) {
            stopAction();
            ready = tickCount + 8;
            return;
        }
        lastAttackTick = tick;
        if (tryReaction(target)) return;
        if (moveKind() == Move.WHEEL && !advanceWheel(tick)) return;
        if (tick == duration) {
            if (TrialTactics.maneuver(moveKind()) && MountedTechnique.travels(moveKind())
                    && !advanceFootwork(tick)) return;
            if (advanceBranch(target, tick)) return;
            completeAction(target);
            return;
        }
        if (moveKind() == Move.GALLOP) {
            advanceGallop(target, tick);
            return;
        }
        if (moveKind() == Move.INTRO) {
            if (tick == 15) hoof(position(), 0, 0.84F);
        } else if (MountedTechnique.handles(moveKind())) {
            advanceTechnique(target, tick);
        } else if (MountedPattern.split(moveKind())) {
            advanceSplit(target, tick);
        } else if (moveKind() == Move.RELAY) {
            advanceRelay(tick);
        } else if (moveKind() == Move.PULSE) {
            if (tick == 24) MountedSound.EMERGE.play(level(), center(), 0.78F);
            for (int wave = 0; wave < 3; wave++) {
                if (tick == MountedPattern.waveStart(wave)) {
                    if (wave == 0) tactics.rememberWave(tickCount);
                    MountedSound.WAVE.play(level(), center(), 0.92F + wave * 0.08F);
                }
            }
            hits.wave(tick);
            syncFrost();
        } else if (FrostWave.special(moveKind())) {
            if (moveKind() == Move.UNDERTOW && tick == FrostWave.VORTEX_RELEASE) {
                MountedSound.SPIT.play(level(), center(), 0.72F);
            }
            if (tick == FrostWave.launch(moveKind())) {
                if (moveKind() == Move.UNDERTOW) tactics.rememberWave(tickCount);
                MountedSound.WAVE.play(level(), center(), moveKind() == Move.FAN ? 1.22F : 0.8F);
            }
            hits.wave(tick);
            syncFrost();
        }
        if (lastAttackTick == tick) advanceBranch(target, tick);
    }

    /** Health follows the most players present at once and never drops mid-fight. A late arrival raises current and
     * maximum health by the same amount, so the damage dealt so far and a triggered phase both stand. */
    private void scaleHealth() {
        peakPlayers = Math.max(peakPlayers, opponents.players());
        int counted = Math.max(1, Math.min(peakPlayers, settings.maxScaledPlayers()));
        float previous = getMaxHealth();
        PlatformBossAttributes.setHealthScaling(this, settings.healthPerExtraPlayer() * (counted - 1));
        float gained = getMaxHealth() - previous;
        // Lowering the configured bonus only lowers the ceiling.
        if (gained != 0) setHealth(getHealth() + Math.max(0, gained));
    }

    private void checkPhase() {
        if (!ghostPhase() && getHealth() <= getMaxHealth() * settings.phaseHealthRatio()) pulsePending = true;
    }

    private boolean advanceStagger(long now) {
        if (stagger.pending(now)) {
            if (moveKind() == Move.LANDING) {
                int elapsed = (int) moveTick(0);
                Vec3 ground = floor.landing(position());
                if (ground != null && ground.distanceToSqr(center()) < 1.0e-6) {
                    place(frame.landing(elapsed));
                    if (elapsed < MountedPattern.duration(Move.LANDING)) return true;
                    safePoint = center();
                }
                // A newly blocked landing falls back to the last verified stance in stopAction().
            } else if (MountedPattern.split(moveKind()) && !position().equals(safePoint)) {
                Vec3 ground = floor.landing(position());
                if (ground != null && position().y - ground.y > 0.01) {
                    removeMount();
                    begin(Move.LANDING, ground, forward());
                    return true;
                }
            }
            stopAction();
            if (safePoint == null) return true;
            stagger.land(now);
            entityData.set(STAGGER_DURATION, settings.staggerDurationTicks());
            entityData.set(METER, (byte) 0);
            begin(Move.STAGGER, position(), forward());
            MountedSound.STAGGER.play(level(), position(), 1.0F);
            return true;
        }
        if (stagger.stunned(now)) {
            if (moveKind() == Move.STAGGER && moveTick(0) == staggerDuration() - 10) {
                hoof(position(), 1, 0.88F);
            }
            return true;
        }
        if (moveKind() == Move.STAGGER || moveKind() == Move.LANDING) {
            stopAction();
            ready = Math.max(ready, tickCount + 8);
            return true;
        }
        return false;
    }

    private Vec3 toward(LivingEntity target) {
        Vec3 offset = target.position().subtract(position()).multiply(1, 0, 1);
        return offset.lengthSqr() > 0.0001 ? offset.normalize() : heading;
    }

    private TrialTactics.Situation situation(LivingEntity target, Vec3 facing, double distance) {
        return new TrialTactics.Situation(distance, Math.toDegrees(MountedTechnique.turn(heading, facing)),
                opponents.nearby(MountedScale.distance(7)), target.isBlocking() && target.getTicksUsingItem() >= 10,
                ghostPhase(), getHealth() < getMaxHealth() * 0.95F);
    }

    private void chooseAction(LivingEntity target) {
        if (tickCount < ready) return;
        double distance = target.position().subtract(position()).horizontalDistance();
        Vec3 facing = toward(target);
        if (tickCount >= nextDecision) {
            nextDecision = tickCount + 8;
            if (hasLineOfSight(target)) {
                if (decide(target, facing, distance)) return;
            } else if (distance < MountedScale.distance(7) && tactics.ready(Move.ORBIT, tickCount)) {
                // A close wall otherwise leaves no distance for the ordinary pursuit step.
                Move sidestep = distance < MountedScale.distance(3) ? Move.RETREAT : Move.ORBIT;
                if (startTechnique(sidestep, target, facing, distance)) return;
            }
        }
        approach(facing, distance);
    }

    private boolean decide(LivingEntity target, Vec3 facing, double distance) {
        if (pulsePending) {
            if (distance >= MountedScale.distance(28)) return false;
            if (!pivoted && distance < MountedScale.distance(10)) {
                pivoted = true;
                if (tactics.ready(Move.RELAY, tickCount) && tryRelay(target, true)) return true;
            }
            pulse(facing);
            return true;
        }
        if (opening) {
            if (distance > MountedScale.distance(27)) return false;
            opening = false;
            boolean remember = site != null && target instanceof Player;
            Move first = TrialTactics.opening(remember && seenOpening, getRandom().nextDouble());
            if (remember) seenOpening = true;
            if (startIntent(new Intent(first), target, true, 0)) return true;
        }
        var context = situation(target, facing, distance);
        tactics.prepare(context, tickCount, getRandom().nextDouble(), settings.magicChance());
        boolean spell = false;
        // Check terrain only for chosen attacks, falling back without re-rolling spell probability.
        for (int attempts = 0; attempts < 4; attempts++) {
            Move candidate = tactics.draw(getRandom().nextDouble());
            if (candidate == Move.IDLE && spell) {
                tactics.physical(context);
                candidate = tactics.draw(getRandom().nextDouble());
            }
            if (candidate == Move.IDLE) break;
            spell = TrialTactics.wave(candidate);
            if (startIntent(new Intent(candidate), target, true, 0)) return true;
            tactics.defer(candidate, tickCount + 16);
        }
        return false;
    }

    /** Range for locking a warning, in blocks. A distant choice can lead to
     * pursuit, but must never stretch a hitbox or the duration of its warning. */
    private double reach(Move move) {
        return switch (move) {
            case SWEEP -> hitboxes.get(Key.SWEEP_RADIUS);
            case BACKSWING -> hitboxes.get(Key.BACKSWING_RADIUS);
            case COUNTER -> hitboxes.get(Key.COUNTER_RADIUS);
            case WIDE_COUNTER -> hitboxes.get(Key.WIDE_COUNTER_RADIUS);
            case WHIRL -> hitboxes.get(Key.WHIRL_FIRST_RADIUS);
            case SLAM -> hitboxes.get(Key.SLAM_REACH) + hitboxes.get(Key.SLAM_RADIUS);
            case CRUSH -> hitboxes.get(Key.CRUSH_REACH) + hitboxes.get(Key.CRUSH_RADIUS);
            case PUNISH -> hitboxes.get(Key.PUNISH_REACH) + hitboxes.get(Key.PUNISH_RADIUS);
            case SPIT -> hitboxes.get(Key.SPIT_REACH);
            case STOMP, REVERSE_SWEEP, HOOK -> MountedScale.distance(9);
            case CHASE -> MountedScale.distance(10.5);
            case GLIDE, CUTBACK, CLOSE_GLIDE -> MountedScale.distance(13);
            case BREAKOUT, REENTRY, RETURN_CUT -> MountedScale.distance(17);
            case RUSH_THROW -> MountedScale.distance(30);
            case FAN -> FrostWave.radius(move, FrostWave.finish(move)) - MountedScale.distance(1);
            case UNDERTOW -> FrostWave.radius(move, FrostWave.launch(move));
            case PULSE -> MountedScale.distance(28);
            case SPLIT -> SPLIT_REACH;
            default -> Double.POSITIVE_INFINITY;
        };
    }

    private boolean rollMagic() {
        return ghostPhase() && getRandom().nextDouble() < settings.magicChance();
    }

    private boolean startIntent(Intent intent, LivingEntity target, boolean pursue, int depth) {
        Move move = intent.move();
        if (move == Move.IDLE || !target.isAlive() || !canContinueAttack() || pulsePending) return false;
        if (!tactics.ready(move, tickCount) && !TrialCombo.continuation(moveKind(), move)) return false;
        if (TrialTactics.wave(move) && (!ghostPhase() || !tactics.canCast(move, tickCount))) return false;
        Vec3 facing = toward(target);
        double distance = target.position().subtract(position()).horizontalDistance();
        if ((move == Move.RETURN_CUT && distance < MountedScale.distance(4))
                || (move == Move.CUTBACK && distance < MountedScale.distance(2.5))) return false;
        // A stationary attack can lose its support during the observation
        // window. Don't chain into another windup above a newly opened hole.
        if (MountedPattern.duration(moveKind()) > 0) {
            Vec3 ground = floor.walk(position(), position());
            if (ground == null || Math.abs(ground.y - getY()) > .001) return false;
        }
        if (distance > reach(move)) {
            if (!pursue || moveKind() == Move.GALLOP || !tactics.ready(Move.GALLOP, tickCount)) return false;
            startGallop(target, intent);
        } else {
            boolean started = switch (move) {
                case GALLOP -> { startGallop(target, Intent.NONE); yield true; }
                case WHEEL -> startWheel(target, facing);
                case PULSE -> { pulse(facing); yield true; }
                case FAN, UNDERTOW -> tryFrostWave(move, target, facing, distance);
                case SPLIT -> startSplit(target, facing);
                case RELAY -> tryRelay(target, false);
                default -> startTechnique(move, target, facing, distance);
            };
            if (!started) return false;
            followUp = intent.then();
        }
        chainLength = depth;
        return true;
    }

    private boolean advanceBranch(LivingEntity target, int tick) {
        TrialCombo.Window window = TrialCombo.window(moveKind());
        if (window == null || chainLength >= TrialCombo.MAX_CHAIN) return false;
        if (pulsePending || actionTarget != target.getId() || !target.isAlive() || !canContinueAttack()) {
            pendingMove = Intent.NONE;
            actionTarget = -1;
            return false;
        }
        if (tick == window.observe() && hasLineOfSight(target)) {
            double distance = target.position().subtract(position()).horizontalDistance();
            pendingMove = TrialCombo.observe(moveKind(), followUp, situation(target, toward(target), distance),
                    tactics, tickCount, getRandom().nextDouble(), moveKind() == Move.RELAY && rollMagic());
        }
        if (tick != window.handoff() || pendingMove.move() == Move.IDLE) return false;
        Intent next = pendingMove;
        pendingMove = Intent.NONE;
        // Only planned pursuits can add a riding clip. A melee follow-up that
        // has fallen out of reach leaves the original recovery intact.
        boolean pursue = next.move() == Move.HOOK || next.move() == Move.FAN;
        return hasLineOfSight(target) && startIntent(next, target, pursue, chainLength + 1);
    }

    private boolean tryReaction(LivingEntity target) {
        if (reactionTarget < 0) return false;
        int id = reactionTarget;
        reactionTarget = -1;
        if (target.getId() != id || pulsePending || !target.isAlive() || !hasLineOfSight(target)
                || !TrialCombo.canReact(moveKind(), lastAttackTick)) return false;
        double distance = target.position().subtract(position()).horizontalDistance();
        Intent intent = TrialCombo.counter(situation(target, toward(target), distance), tactics,
                tickCount, getRandom().nextDouble(), rollMagic());
        if (moveKind() == Move.GALLOP && intent.move() == Move.GALLOP) return false;
        return startIntent(intent, target, true, 0);
    }

    private void pulse(Vec3 facing) {
        opening = false;
        pulsePending = false;
        entityData.set(GHOST, true);
        healthBar.setColor(BossEvent.BossBarColor.PURPLE);
        face(facing);
        begin(Move.PULSE, position(), facing);
        MountedSound.RISE.play(level(), position(), 0.9F);
    }

    private boolean startSplit(LivingEntity target, Vec3 facing) {
        Vec3 landing = splitTarget(target);
        if (landing == null) return false;
        face(facing);
        begin(Move.SPLIT, landing, facing);
        actionTarget = target.getId();
        MountedSound.EMERGE.play(level(), position(), 1.1F);
        return true;
    }

    private boolean startTechnique(Move move, LivingEntity target, Vec3 facing, double distance) {
        Vec3 from = position(), end = from;
        Vec3 direction = facing;
        if (MountedTechnique.travels(move)) {
            int side = switch (move) {
                case GLIDE, CLOSE_GLIDE -> -1;
                case CUTBACK, RETURN_CUT -> 1;
                default -> getRandom().nextBoolean() ? 1 : -1;
            };
            end = floor.plan(move, facing, distance, side);
            if (end == null) return false;
            if (move == Move.ORBIT || move == Move.RETREAT) {
                direction = target.position().subtract(end).multiply(1, 0, 1).normalize();
            } else if (end.subtract(from).horizontalDistanceSqr() > 1e-8) {
                direction = end.subtract(from).multiply(1, 0, 1).normalize();
            }
        }
        if (move == Move.SPIT) {
            end = targetGround(target, target.position());
            if (end == null || MountedTechnique.lineEnd(move, from, facing, this, end)
                    .subtract(from).horizontalDistance() < distance - hitboxes.strike(move, 0).radius()) return false;
        }
        Vec3 initial = switch (move) {
            case ORBIT, RETREAT, WHIRL -> facing;
            default -> heading;
        };
        begin(new TrialFrame(move, level().getGameTime(), arena(), from, from, direction, end, initial));
        actionTarget = target.getId();
        face(direction);
        if (move == Move.SPIT) MountedSound.EMERGE.play(level(), from, 1.24F);
        else if (move == Move.SLAM || move == Move.CRUSH || move == Move.STOMP || move == Move.PUNISH) hoof(from, 1, 0.77F);
        else if (move == Move.COUNTER || move == Move.WIDE_COUNTER || move == Move.WHIRL) {
            MountedSound.CATCH.play(level(), from, 0.82F);
        }
        return true;
    }

    private void completeAction(LivingEntity target) {
        Move finished = moveKind();
        stopAction();
        if (!isAlive() || safePoint == null) return;
        boolean immediate = finished == Move.INTRO || pulsePending;
        ready = tickCount + (immediate ? 0 : TrialTactics.maneuver(finished) ? 3 : 8);
        nextDecision = ready;
        if (immediate) chooseAction(target);
    }

    private boolean advanceFootwork(int tick) {
        Vec3 at = MountedTechnique.position(moveKind(), center(), aim(), tick);
        return stepTo(at, tick);
    }

    private boolean stepTo(Vec3 at, int tick) {
        if (at.subtract(position()).horizontalDistanceSqr() < 1.0e-10) return true;
        Vec3 next = floor.walk(position(), at);
        if (next == null) {
            // A player may have altered the floor after the windup. Cancel before testing the hit.
            stopAction();
            ready = tickCount + 16;
            return false;
        }
        place(next);
        safePoint = next;
        if (tick % 5 == 0) hoof(next, tick / 5, 1.06F);
        return true;
    }

    private void advanceTechnique(LivingEntity target, int tick) {
        Move move = moveKind();
        Vec3 previous = position();
        if (MountedTechnique.travels(move) && !advanceFootwork(tick)) return;
        if (move == Move.WHIRL && tick == MountedTechnique.strike(move, 0).end()
                && actionTarget == target.getId() && hasLineOfSight(target)) {
            // Only re-aim before the second warning, by at most 24 degrees.
            Vec3 desired = toward(target), facing = forward();
            double turn = Math.atan2(facing.z * desired.x - facing.x * desired.z, facing.dot(desired));
            double limit = Math.toRadians(24);
            Vec3 adjusted = facing.yRot((float) Math.max(-limit, Math.min(limit, turn))).normalize();
            face(adjusted);
            broadcast(new TrialFrame(move, frame.start(), arena(), frame.origin(), center(), adjusted, aim(), facing));
        }
        var strike = MountedTechnique.strike(move, tick);
        if (strike == null || tick < strike.start()) return;
        if (tick == strike.start()) {
            tactics.physicalReleased();
            if (strike.hoof()) {
                Vec3 hoof = MountedTechnique.hoofCenter(position(), forward());
                MountedSound.HOOF.play(level(), hoof, 0.68F);
                MountedSound.EMERGE.play(level(), hoof, 0.82F);
            } else switch (move) {
                case CRUSH -> {
                    if (strike.segment() == 0) MountedSound.SWING.play(level(), position(), 1.14F);
                    else MountedSound.CLEAVE.play(level(), position(), 0.82F);
                }
                case SLAM, PUNISH -> MountedSound.CLEAVE.play(level(), position(), 1.0F);
                case SPIT -> MountedSound.SPIT.play(level(), position(), 1.0F);
                case RUSH_THROW -> MountedSound.THROW.play(level(), position(), 1.14F);
                default -> MountedSound.SWING.play(level(), position(),
                        move == Move.BACKSWING ? 1.2F : 1.06F - strike.segment() * 0.12F);
            }
        }
        hits.technique(tick, previous);
    }

    private boolean tryFrostWave(Move move, LivingEntity target, Vec3 facing, double distance) {
        // Aim just off the target. Try the side towards the arena center first, then the other side.
        // Verify a walkable route into the opening before locking the direction.
        double offset, turn;
        if (move == Move.UNDERTOW) {
            double gap = hitboxes.angle(MountedRanges.Key.UNDERTOW_GAP_HALF_ANGLE);
            offset = gap + Math.toRadians(9.5);
            turn = offset - Math.min(gap * 0.8, Math.toRadians(18));
        } else {
            double channel = hitboxes.get(MountedRanges.Key.FAN_CHANNEL_HALF_WIDTH);
            double wing = hitboxes.angle(MountedRanges.Key.FAN_HALF_ANGLE);
            double outer = distance * Math.sin(wing);
            if (outer <= channel) return false;
            offset = Math.asin(Math.min(channel + MountedScale.distance(1.5), (outer + channel) * 0.5) / distance);
            turn = offset;
        }
        Vec3 inwardDirection = arena().subtract(target.position());
        int preferred = inwardDirection.x * facing.z - inwardDirection.z * facing.x >= 0 ? 1 : -1;
        for (int attempt = 0; attempt < 2; attempt++) {
            int side = attempt == 0 ? preferred : -preferred;
            Vec3 escape = position().add(facing.yRot((float) (side * turn)).scale(distance));
            if (!floor.canEscape(target, escape)) continue;
            Vec3 direction = facing.yRot((float) (side * offset)).normalize();
            face(direction);
            begin(move, position(), direction);
            actionTarget = target.getId();
            MountedSound.RISE.play(level(), position(), move == Move.FAN ? 1.3F : 1.04F);
            return true;
        }
        return false;
    }

    private void startGallop(LivingEntity target, Intent goal) {
        begin(Move.GALLOP, position(), heading);
        actionTarget = target.getId();
        ridingGoal = goal;
        // Allow one spell decision across the entire observation window.
        ridingMagic = goal.move() == Move.IDLE && rollMagic();
        MountedSound.CHARGE.play(level(), position(), 0.95F);
    }

    private void advanceGallop(LivingEntity target, int tick) {
        if (pulsePending || actionTarget != target.getId() || !target.isAlive()) {
            completeAction(target);
            return;
        }
        double distance = target.position().subtract(position()).horizontalDistance();
        Vec3 facing = toward(target);
        double limit = Math.toRadians(7);
        double turn = MountedTechnique.turn(heading, facing);
        Vec3 direction = heading.yRot((float) Math.max(-limit, Math.min(limit, turn))).normalize();
        // 3024's repeated observations collapse to the server's tick rate.
        // A failed path is not retried every frame.
        if (tick >= 10 && tick <= 36 && hasLineOfSight(target)) {
            boolean pursuing = ridingGoal.move() != Move.IDLE;
            Intent intent = pursuing ? ridingGoal : TrialCombo.gallop(situation(target, facing, distance),
                    tactics, tickCount, getRandom().nextDouble(), ridingMagic);
            Move move = intent.move();
            if (move != Move.IDLE && tactics.ready(move, tickCount)) {
                if (distance > reach(move)) {
                    // Carry the distant hook through the intermediate glide band.
                    ridingGoal = intent;
                } else if (!pursuing || Math.abs(turn) < Math.toRadians(65)) {
                    if (startIntent(intent, target, false, chainLength)) return;
                    tactics.defer(move, tickCount + 16);
                    ridingGoal = Intent.NONE;
                }
            }
        }
        double speed = getAttributeValue(Attributes.MOVEMENT_SPEED) * 2.5;
        double stop = ridingGoal.move() == Move.IDLE ? MountedScale.distance(2) : Math.min(
                MountedScale.distance(2), reach(ridingGoal.move()) * 0.8);
        if (distance <= stop) {
            face(direction);
            if (tick >= 14 && Math.abs(turn) < limit) completeAction(target);
            return;
        }
        if (!walkToward(direction, Math.min(speed, distance - stop), 4)) {
            tactics.defer(Move.GALLOP, tickCount + 24);
            completeAction(target);
        }
    }

    private boolean startWheel(LivingEntity target, Vec3 facing) {
        TrialFrame route = floor.planWheel(heading, facing);
        if (route == null) return startTechnique(Move.TURN, target, facing, 0);
        begin(route);
        actionTarget = target.getId();
        return true;
    }

    private boolean advanceWheel(int tick) {
        Vec3 at = MountedTechnique.wheelPosition(frame.origin(), frame.initialFacing(), forward(), tick);
        if (!stepTo(at, tick)) return false;
        face(MountedTechnique.wheelFacing(frame.initialFacing(), forward(), tick));
        return true;
    }

    private void approach(Vec3 facing, double distance) {
        if (moveKind() != Move.APPROACH) begin(Move.APPROACH, position(), facing);
        double speed = Math.min(Math.max(0, distance - MountedScale.distance(2.5)), getAttributeValue(Attributes.MOVEMENT_SPEED));
        if (speed > 0) walkToward(facing, speed, 8);
    }

    private boolean walkToward(Vec3 facing, double speed, int cadence) {
        Vec3 direction = facing;
        Vec3 step = floor.walk(position(), position().add(direction.scale(speed)));
        // Try each shoulder at a blocked step. Never dig through the block or snap over a ledge.
        for (int i = 0; step == null && i < 4; i++) {
            float angle = (i < 2 ? 0.88F : 1.57F) * (i % 2 == 0 ? 1 : -1);
            direction = facing.yRot(angle);
            step = floor.walk(position(), position().add(direction.scale(speed)));
        }
        if (step == null) return false;
        face(direction);
        place(step);
        safePoint = step;
        if (tickCount % cadence == 0) hoof(step, tickCount / cadence, 0.96F);
        return true;
    }

    private Vec3 splitTarget(LivingEntity target) {
        Vec3 radial = target.position().subtract(arena()).multiply(1, 0, 1);
        double distance = radial.horizontalDistance();
        if (distance > MountedScale.distance(25)) return null;
        // Reserve the roll and rider footprint. The inward adjustment stays inside the slam.
        double limit = MountedScale.distance(23);
        Vec3 point = arena().add(distance > limit ? radial.scale(limit / distance) : radial);
        if (point.subtract(position()).horizontalDistanceSqr() > SPLIT_REACH * SPLIT_REACH) return null;
        return floor.walk(null, new Vec3(point.x, target.getY(), point.z));
    }

    private Vec3 targetGround(LivingEntity target, Vec3 at) {
        double y = TrialSurface.height(level(), at.x, at.z, arena().y, target.getY());
        return Double.isFinite(y) ? new Vec3(at.x, y, at.z) : null;
    }

    private boolean tryRelay(LivingEntity target, boolean requireRetreat) {
        Vec3 radial = target.position().subtract(arena()).multiply(1, 0, 1);
        double range = radial.horizontalDistance();
        double limit = MountedScale.distance(29);
        Vec3 endpoint = targetGround(target, arena().add(range > limit ? radial.scale(limit / range) : radial));
        if (endpoint == null) return false;
        TrialFrame route = floor.planRelay(endpoint, requireRetreat);
        if (route == null) return false;
        face(route.initialFacing());
        begin(route);
        actionTarget = target.getId();
        MountedSound.CATCH.play(level(), position(), 0.74F);
        return true;
    }

    public Vec3 relayPosition(float tick) {
        return frame.relayPosition(tick);
    }

    public Vec3 relayFacing(float tick) { return frame.relayFacing(tick); }
    public Vec3 relayOrigin() { return frame.origin(); }

    private void advanceRelay(int tick) {
        if (tick > RelayPath.LAUNCH && tick <= RelayPath.RETURN && !frame.origin().equals(center())) {
            Vec3 next = floor.walk(position(), frame.relayRider(tick));
            if (next == null || tick == RelayPath.RETURN && Math.abs(next.y - center().y) > 0.001) {
                stopAction();
                ready = tickCount + 18;
                return;
            }
            face(frame.relayFacing(tick));
            place(next);
            safePoint = next;
        }
        Vec3 from = relayPosition(tick - 1);
        Vec3 to = relayPosition(tick);
        if (tick >= RelayPath.LAUNCH && tick <= RelayPath.CATCH && !floor.relayClear(from, to)) {
            MountedSound.CLEAVE.play(level(), from, 1.24F);
            stopAction();
            ready = tickCount + 18;
            return;
        }
        switch (tick) {
            // The client moves both flight sounds along RelayPath. Impacts remain authoritative.
            case RelayPath.LAUNCH -> tactics.physicalReleased();
            case RelayPath.ARRIVE -> MountedSound.SWING.play(level(), to, 0.8F);
            case RelayPath.CATCH -> MountedSound.CATCH.play(level(), to, 1.0F);
        }
        hits.relay(tick, from, to);
    }

    private void begin(Move move, Vec3 center, Vec3 facing) {
        begin(new TrialFrame(move, level().getGameTime(), arena(), position(), center, facing));
    }

    private void begin(TrialFrame action) {
        Move move = action.move();
        actionTarget = reactionTarget = -1;
        pendingMove = ridingGoal = Intent.NONE;
        followUp = Move.IDLE;
        chainLength = 0;
        if (MountedTechnique.handles(move) || MountedPattern.split(move) || move == Move.RELAY
                || TrialTactics.wave(move) || TrialTactics.maneuver(move)) {
            tactics.started(move, tickCount, settings);
        }
        hits.reset();
        splitProjectiles.clear();
        lastAttackTick = 0;
        broadcast(action);
    }

    private void advanceSplit(LivingEntity target, int tick) {
        if (tick <= 12) {
            Vec3 point = actionTarget == target.getId() ? splitTarget(target) : null;
            // Freeze the previous valid marker if a player exits the safe landing region.
            if (point != null && !point.equals(center())) {
                Vec3 delta = point.subtract(frame.origin()).multiply(1, 0, 1);
                Vec3 direction = delta.lengthSqr() > 0.01 ? delta.normalize() : forward();
                broadcast(new TrialFrame(moveKind(), frame.start(), arena(), frame.origin(), point, direction));
                face(direction);
            }
            if (tick == 12) {
                TrialFrame route = floor.lock(frame);
                if (route == null) {
                    abortSplit();
                    return;
                }
                broadcast(route);
                face(route.forward());
                MountedSound.SWING.play(level(), position(), 1.15F);
            }
            return;
        }
        // The second roll is telegraphed from tick 60. Only shorten an unannounced branch.
        if (tick == 59 && moveKind() == Move.SPLIT && (pulsePending || actionTarget != target.getId()
                || !target.isAlive() || target.position().subtract(position()).horizontalDistance() >= MountedScale.distance(50)
                || !floor.canReturn(frame))) {
            broadcast(frame.split(Move.SHORT_SPLIT, forward()));
        }
        int phase = (int) MountedPattern.phase(moveKind(), tick);
        Vec3 previous = position(), point = floor.riderStep(previous, frame, phase);
        if (point == null || !updateMount(phase)) {
            abortSplit();
            return;
        }
        place(point);
        if (phase >= 28) safePoint = point;
        if (phase == 28) {
            tactics.physicalReleased();
            MountedSound.CLEAVE.play(level(), point, 0.9F);
        }
        // Cue the actual lane before the steed surfaces. SHORT_SPLIT skips the second lane.
        if (phase == 32 || phase == 35 || phase == 64 || phase == 66) {
            Vec3 entry = frame.mount(phase < 38 ? 38 : 67);
            Vec3 feet = floor.mountStep(null, entry);
            MountedSound.HOOF.play(level(), feet == null ? entry : feet, phase == 32 || phase == 64 ? 0.85F : 1.12F);
        }
        if (phase == 40 || phase == 68 || phase == 101) MountedSound.SWING.play(level(), point, 0.82F);
        if (phase == 114) {
            tactics.rememberSplit(tickCount);
            hoof(point, 0, 0.87F);
        }
        hits.split(frame, phase, previous, mount);
    }

    private boolean updateMount(int phase) {
        if (!MountedPattern.horseVisible(phase)) {
            removeMount();
            return true;
        }
        if (mount != null && mount.isRemoved()) return false;
        Vec3 destination = floor.mountStep(mount == null ? null : mount.position(), frame.mount(phase));
        if (destination == null) return false;
        if (mount == null) {
            mount = new TrialMountEntity(ModEntities.TRIAL_MOUNT.get(), level());
            mount.attach(this, frame, phase, destination);
            if (!level().addFreshEntity(mount)) return false;
        } else {
            mount.follow(phase, destination);
        }
        if (phase == 38 || phase == 67 || phase == 95) MountedSound.EMERGE.play(level(), destination, 1.1F);
        if (phase == 50 || phase == 78) MountedSound.CHARGE.play(level(), destination, 1.0F);
        if (MountedPattern.charging(phase) && phase % 4 == 0) {
            MountedSound.HOOF.play(level(), destination, 1.14F);
        }
        return true;
    }

    private void broadcast(TrialFrame action) {
        var tag = action.encode();
        // A late tracker needs the fixed chamber orientation, independent of the current attack heading.
        if (site != null && site.fissure()) tag.putString("FissureRotation", site.rotation().name());
        entityData.set(FRAME, tag);
    }

    private void face(Vec3 facing) {
        heading = facing;
        float yaw = (float) -Math.toDegrees(Math.atan2(facing.x, facing.z));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void place(Vec3 point) {
        setPos(point.x, point.y, point.z);
        setDeltaMovement(Vec3.ZERO);
        fallDistance = 0;
    }

    private void hoof(Vec3 point, int beat, float pitch) {
        double side = MountedScale.distance((beat & 1) == 0 ? -0.34 : 0.34);
        Vec3 front = point.add(heading.scale(MountedScale.distance(0.8))).add(side * heading.z, 0, -side * heading.x);
        MountedSound.HOOF.play(level(), front, pitch);
    }

    private void abortSplit() {
        tactics.defer(Move.SPLIT, tickCount + 60);
        stopAction();
        ready = tickCount + 18;
    }

    private void stopAction() {
        stopAction(Move.IDLE);
    }

    private void stopAction(Move state) {
        removeMount();
        if (safePoint != null) {
            safePoint = floor.walk(null, safePoint);
            if (safePoint == null) safePoint = floor.walk(null, arena());
            if (safePoint != null) {
                place(safePoint);
            } else {
                if (site != null) {
                    // The last stance may have unloaded. Keep the lease, health and phase
                    // while looking for the fixed spawn instead of abandoning a live fight.
                    returnToStart();
                    return;
                }
                // The floor was destroyed during flight. Return the actor to normal gravity.
                safePoint = null;
                frost.clear();
                syncFrost();
                setNoGravity(false);
            }
        }
        begin(state, position(), heading);
    }

    private void resetTrial() {
        // Keep the existing arena owner and its registered attributes. The next challenger
        // can wake the same rider without offering another shard.
        removeMount();
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        entityData.set(ENGAGEMENT, INACTIVE);
        healthBar.removeAllPlayers();
        frost.clear();
        syncFrost();
        opening = true;
        pulsePending = pivoted = false;
        nextDecision = ready = 0;
        contacts.clear();
        splitProjectiles.clear();
        fissureVictory = false;
        rewards.clear();
        tactics.reset();
        entityData.set(GHOST, false);
        healthBar.setColor(BossEvent.BossBarColor.BLUE);
        opponents.reset();
        stagger.reset(level().getGameTime());
        entityData.set(METER, (byte) 0);
        entityData.set(STAGGER_DURATION, 0);
        peakPlayers = 0;
        PlatformBossAttributes.setHealthScaling(this, 0);
        resetCombatVitals();
        healthBar.setProgress(1);
        returnToStart();
    }

    private void returnToStart() {
        Vec3 reset = floor.walk(null, site == null ? arena() : site.home());
        if (reset == null && site != null) reset = floor.walk(null, arena());
        if (reset == null && safePoint != null) reset = floor.walk(null, safePoint);
        safePoint = reset;
        if (reset != null) place(reset);
        // Unbound summons may find new ground if their starting floor has been destroyed.
        setNoGravity(reset != null || site != null);
        Vec3 direction = site == null ? forward() : site.facing();
        face(direction);
        begin(Move.DORMANT, position(), direction);
    }

    private void removeMount() {
        if (mount != null) {
            mount.discard();
            mount = null;
        }
    }

    boolean owns(TrialMountEntity entity) {
        return mount == entity;
    }

    boolean acceptMountHit(TrialMountEntity entity, DamageSource source, float amount) {
        return owns(entity) && receive(source, amount, entity);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return receive(source, amount, this);
    }

    private record Contact(int direct, int attacker, DamageType type) {}
    private final Map<Contact, Integer> contacts = new HashMap<>();
    // A piercing shot can reach another proxy several ticks later, including during the remount.
    // Keep only entity IDs for this split. Lane changes and the short-chain cut share the action.
    private final Map<Integer, Integer> splitProjectiles = new HashMap<>();
    private long contactTick = Long.MIN_VALUE;
    // What the last hit brought past invulnerability frames, already scaled by resistance but not by armour.
    private float incoming;

    @Override
    protected boolean creatureCombatEnabled() {
        return PlatformBossConfig.mountedTrial().creatureCombatMode().enabled();
    }

    @Override
    protected boolean arenaBound() { return site != null; }

    @Override
    protected EncounterBoundary encounterBoundary(ServerPlayer player) {
        return opponents.boundary();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return moveKind() == Move.DORMANT || super.isInvulnerableTo(source);
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        super.actuallyHurt(source, amount);
        incoming = amount;
    }

    private boolean receive(DamageSource source, float amount, Entity receiver) {
        if (!isAlive() || level().isClientSide) return false;
        refreshSettings();
        if (blocksIncomingDamage(source) || !opponents.canReceive(source)) return false;
        if (moveKind() == Move.DORMANT) {
            // A challenger can wake the rider, but cannot damage an idle or resetting encounter.
            if (amount > 0 && creatureCombatEnabled()) {
                BossAggro.creatureAttacker(source).ifPresent(opponents::challenge);
            }
            return false;
        }
        // Keep vanilla armour, attribution and damage hooks on the rider. Suppress only
        // cross-actor duplicates from the same source, never a second player's attack.
        if (level().getGameTime() != contactTick) {
            contacts.clear();
            contactTick = level().getGameTime();
        }
        Entity direct = source.getDirectEntity(), attacker = source.getEntity();
        int actor = receiver.getId();
        boolean splitShot = direct instanceof Projectile && MountedPattern.split(moveKind());
        if (splitShot) {
            Integer struck = splitProjectiles.get(direct.getId());
            if (struck != null && struck != actor) return false;
        }
        Contact contact = new Contact(direct == null ? -1 : direct.getId(),
                attacker == null ? -1 : attacker.getId(), source.type());
        Integer previous = contacts.putIfAbsent(contact, actor);
        if (previous != null && previous != actor) return false;
        float before = getHealth();
        Vec3 contactPoint = receiver.position();
        // Scale before the vanilla hit. On NeoForge an amount changed inside actuallyHurt is ignored.
        double multiplier = settings.resistance(source);
        boolean accepted = multiplier > 0 && super.hurt(source, (float) Math.min(amount * multiplier, Float.MAX_VALUE));
        if (accepted && splitShot && MountedPattern.split(moveKind())) {
            splitProjectiles.putIfAbsent(direct.getId(), actor);
        }
        double loss = before - getHealth();
        if (accepted && isAlive() && loss > 0) {
            checkPhase();
            LivingEntity owner = DamageSourceOwnership.playerOwner(source).orElse(null);
            if (owner == null) owner = BossAggro.creatureAttacker(source).orElse(null);
            if (owner != null) {
                opponents.damaged(owner, loss);
                // Falloff bands and reactions are authored at the original rig's size.
                double distance = owner.position().subtract(contactPoint).horizontalDistance() / SCALE;
                double bonus = owner instanceof Player ? PlatformCuriosCompat.staggerMultiplier(owner) : 1.0;
                stagger.hit(owner.getUUID(), source.getMsgId(), staggerDamage(loss, incoming / multiplier) * bonus,
                        distance, contactTick);
                entityData.set(METER, stagger.meter(contactTick));
                boolean eligible = owner == getTarget() && reactionTarget < 0 && tickCount >= ready
                        && !opening && !pulsePending && !stagger.pending(contactTick) && !stagger.stunned(contactTick)
                        && TrialCombo.canReact(moveKind(), (int) moveTick(0));
                if (tactics.react(tickCount, distance, eligible, getRandom().nextDouble())) {
                    reactionTarget = owner.getId();
                }
            }
        }
        return accepted;
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        healthBar.removePlayer(player);
        super.stopSeenByPlayer(player);
    }

    @Override
    protected boolean shouldDropLoot() {
        return fissureVictory && super.shouldDropLoot();
    }

    /** Keep the original roll, looting context, gamerule and modded drop filters until the collapse ends. */
    public void holdRewards(Collection<ItemEntity> drops) {
        if (!fissureVictory || level().isClientSide) return;
        for (var it = drops.iterator(); it.hasNext();) {
            var stack = it.next().getItem();
            if (!stack.is(ModItems.PUTRESCENCE_REMEMBRANCE.get()) && !stack.is(ModItems.CONGEALED_PUTRESCENCE.get())) continue;
            rewards.add(stack.copy());
            it.remove();
        }
    }

    @Override
    public void die(DamageSource source) {
        if (dead || isRemoved()) return;
        // The encounter owns the rewards even if no player took part in the fight.
        fissureVictory = site != null && site.fissure() && !source.is(DamageTypes.GENERIC_KILL);
        // Let the loader's cancellable death hook and vanilla attribution run exactly once.
        super.die(source);
        if (level().isClientSide || !dead || !isDeadOrDying() || isRemoved()) {
            fissureVictory = false;
            rewards.clear();
            return;
        }
        participation.clearWarnings();
        frost.clear();
        if (settings != null) syncFrost();
        removeMount();
        healthBar.removeAllPlayers();
        entityData.set(ENGAGEMENT, INACTIVE);
        opponents.reset();
        Vec3 at = position();
        Vec3 ground = floor.landing(at);
        if (ground != null) place(ground);
        begin(new TrialFrame(Move.DEFEATED, level().getGameTime(), arena(), at, position(), heading));
        MountedSound.COLLAPSE.play(level(), position(), 1.0F);
    }

    @Override
    protected void tickDeath() {
        if (moveKind() == Move.DEFEATED && deathTime < MountedPattern.duration(Move.DEFEATED) - 1) {
            deathTime++;
            if (!level().isClientSide && deathTime == 42) {
                MountedSound.EMERGE.play(level(), position(), 0.74F);
            }
            return;
        }
        super.tickDeath();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (site != null && site.fissure() && !isRemoved() && reason.shouldDestroy()
                && level() instanceof ServerLevel server) {
            var progress = FissureProgress.get(server);
            if (reason == RemovalReason.KILLED && fissureVictory && moveKind() == Move.DEFEATED
                    && deathTime >= MountedPattern.duration(Move.DEFEATED) && progress.complete(server, site, getUUID())) {
                fissureVictory = false;
                for (var stack : rewards) spawnAtLocation(stack);
                rewards.clear();
                FissureVictory.announce(this, site);
            } else {
                progress.release(site, getUUID());
            }
        }
        frost.clear();
        removeMount();
        healthBar.removeAllPlayers();
        super.remove(reason);
    }
}
