package com.tonywww.elder_bosses.boss.malenia;

import com.tonywww.elder_bosses.combat.targeting.BossAggro;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaGrounding;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSpatial;
import com.tonywww.elder_bosses.arena.MaleniaArenaBinding;
import com.tonywww.elder_bosses.platforms.arena.PlatformMaleniaArenaSavedData;
import com.tonywww.elder_bosses.platforms.arena.PlatformMaleniaArenaNavigation;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;

import com.tonywww.elder_bosses.boss.malenia.action.MaleniaActionCatalog;
import com.tonywww.elder_bosses.combat.action.ActionLifecycleEvent;
import com.tonywww.elder_bosses.combat.action.BossActionDebug;
import com.tonywww.elder_bosses.boss.malenia.config.MaleniaCombatConfigSnapshot;
import com.tonywww.elder_bosses.boss.malenia.config.MaleniaConfigProvider;
import com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot;
import com.tonywww.elder_bosses.boss.malenia.damage.MaleniaIncomingDamageResolver;
import com.tonywww.elder_bosses.boss.malenia.controller.MaleniaCombatController;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaCombatState;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaPhase;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaStateTransitions;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaTimings;
import com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionPlan;
import com.tonywww.elder_bosses.boss.malenia.execution.MaleniaServerIntent;
import com.tonywww.elder_bosses.boss.malenia.execution.MaleniaSkillEventPlanner;
import com.tonywww.elder_bosses.boss.malenia.indicator.IndicatorPoint;
import com.tonywww.elder_bosses.boss.malenia.indicator.MaleniaIndicatorFrame;
import com.tonywww.elder_bosses.boss.malenia.indicator.MaleniaIndicatorGenerator;
import com.tonywww.elder_bosses.boss.malenia.runtime.MaleniaActionRuntime;
import com.tonywww.elder_bosses.boss.malenia.runtime.MaleniaActionSnapshot;
import com.tonywww.elder_bosses.boss.malenia.runtime.MaleniaCooldownSnapshot;
import com.tonywww.elder_bosses.boss.malenia.runtime.MaleniaCooldowns;
import com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector;
import com.tonywww.elder_bosses.boss.malenia.server.HitOutcome;
import com.tonywww.elder_bosses.boss.malenia.server.MaleniaMoveControl;
import com.tonywww.elder_bosses.boss.malenia.server.MaleniaOpeningSweep;
import com.tonywww.elder_bosses.boss.malenia.server.MaleniaIntentExecutor;
import com.tonywww.elder_bosses.boss.malenia.sync.MaleniaIndicatorPacketMapper;
import com.tonywww.elder_bosses.boss.malenia.sync.MaleniaSnapshotChangeDetector;
import com.tonywww.elder_bosses.boss.malenia.sync.MaleniaSyncSnapshotFactory;
import com.tonywww.elder_bosses.combat.action.ActionPhase;
import com.tonywww.elder_bosses.combat.damage.DamageFormula;
import com.tonywww.elder_bosses.combat.geometry.Vec2;
import com.tonywww.elder_bosses.combat.state.HealingBudget;
import com.tonywww.elder_bosses.combat.state.PhaseHealthPool;
import com.tonywww.elder_bosses.combat.state.StaggerTracker;
import com.tonywww.elder_bosses.client.render.MaleniaAnimationClock;
import com.tonywww.elder_bosses.dialogue.DialogueEvent;
import com.tonywww.elder_bosses.dialogue.MaleniaDialogueController;
import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;
import com.tonywww.elder_bosses.network.MaleniaCombatSnapshotPacket;
import com.tonywww.elder_bosses.network.BossDefeatedPacket;
import com.tonywww.elder_bosses.player.PlayerRotService;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.combat.PlatformShieldDurability;
import com.tonywww.elder_bosses.platforms.entity.PlatformMonster;
import com.tonywww.elder_bosses.platforms.entity.PlatformBossAttributes;
import com.tonywww.elder_bosses.platforms.client.PlatformMaleniaAnimationController;
import com.tonywww.elder_bosses.platforms.network.PlatformNetwork;
import com.tonywww.elder_bosses.platforms.registry.ModAttributes;
import com.tonywww.elder_bosses.platforms.registry.ModSoundEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.util.GeckoLibUtil;
//? if forge {
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
//?} else {
/*import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
*///?}

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

public final class MaleniaEntity extends PlatformMonster implements
    GeoEntity,
    MaleniaCombatController.Host,
    MaleniaSyncSnapshotFactory.Host {
    private static final String PHASE_HEALTH_TAG = "PhaseHealth";
    private static final String HEALING_BUDGET_TAG = "HealingBudget";
    private static final String STAGGER_TRACKER_TAG = "StaggerTracker";
    private static final String COOLDOWNS_TAG = "Cooldowns";
    private static final String DIALOGUE_STATE_TAG = "DialogueState";
    private static final String ACTIVE_ACTION_ID_TAG = "ActiveActionId";
        private static final Set<String> COMBAT_POLICY_FIELDS = Set.of("Targeting", "Selector");
        private static final Set<String> TARGETING_POLICY_FIELDS = Set.of(
            "DistanceWeight",
            "RecentDamageWeight",
            "ItemUseWeight",
            "InterruptWeight",
            "RecentDamageWindowTicks"
        );
        private static final Set<String> SELECTOR_POLICY_FIELDS = Set.of(
            "PhaseOneIdleMinTicks",
            "PhaseOneIdleMaxTicks",
            "PhaseTwoIdleMinTicks",
            "PhaseTwoIdleMaxTicks",
            "AvoidLastActionCount",
            "WaterfowlRetreatMaxRange",
            "ItemUsePunishMinRange",
            "ItemUsePunishMaxRange",
            "ItemUseWeightMultiplier",
            "ShieldKickAfterTicks",
            "ShieldKickWeightMultiplier",
            "ShieldGrabWeightMultiplier",
            "NearbyPlayerRange",
            "NearbyPlayerCountThreshold",
            "NearbyPlayerRetreatWeightMultiplier",
            "RecentInterruptWindowTicks",
            "RecentInterruptCountThreshold",
            "RecentInterruptWeightMultiplier",
            "MeleeDistance",
            "GapCloseWeightMultiplier",
            "HighThreatGroupCooldownTicks"
        );
    private static final int SECOND_PHASE_INITIALIZATION_TICK = 71;
    private static final int DORMANT_SCAN_INTERVAL_TICKS = 10;
    private static final int COMBAT_HISTORY_PRUNE_INTERVAL_TICKS = 20;
    private static final int WATERFOWL_PATH_RETENTION_TICKS = 4;
    private static final int DYNAMIC_INDICATOR_SEND_INTERVAL_TICKS = 2;
    private static final int STAGGER_DECAY_SYNC_INTERVAL_TICKS = 5;
    private static final int DEBUG_STATE_OUTPUT_INTERVAL_TICKS = 20;
    private static final double OBSERVATION_MIN_RANGE = 2.8;
    private long nextCruisePathTick;
    private boolean cruiseHalted = true;
    private final MaleniaMoveControl cruiseMoveControl;
    private static final EntityDataAccessor<Integer> COMBAT_STATE =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTIVE_PHASE =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> STATE_STARTED_GAME_TIME =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> PHASE_HEALTH =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PHASE_MAX_HEALTH =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> ACTION_ID =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_TICK =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.INT);
        private static final EntityDataAccessor<String> ANIMATION_CLIP =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.STRING);
        private static final EntityDataAccessor<Float> ANIMATION_TICK =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.FLOAT);
        private static final EntityDataAccessor<Float> ANIMATION_NEXT_TICK =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> ACTION_SEED =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> TARGET_ENTITY_ID =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GRABBED_ENTITY_ID =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> STAGGER =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> STAGGER_CAPACITY =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEALING_BUDGET =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> WINGS_VISIBLE =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DIALOGUE_EVENT_ID =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DIALOGUE_EVENT_START_TICK =
            SynchedEntityData.defineId(MaleniaEntity.class, EntityDataSerializers.LONG);

    private final ServerBossEvent bossEvent;
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private final MaleniaAnimationClock presentationClock = new MaleniaAnimationClock();
    private float animationPartialTick;
    private final MaleniaSnapshotChangeDetector snapshotChangeDetector =
            new MaleniaSnapshotChangeDetector();
    private final Map<UUID, GuardState> guardStates = new HashMap<>();
    private final Set<String> instantGuardContacts = new HashSet<>();
    private final Map<HealingHitGroup, Double> highestHealingCandidateByGroup = new HashMap<>();
    private final Map<UUID, Deque<DamageEvent>> recentDamageByAttacker = new HashMap<>();
    private final BossAggro aggro = new BossAggro();
    private boolean writingCombatTarget;
    private final Deque<InterruptEvent> interruptEvents = new ArrayDeque<>();
    private int stateTicks;
    private MaleniaOpeningSweep openingSweep;
    private MaleniaCombatState stunnedReturnState = MaleniaCombatState.PHASE_1;
    private MaleniaCombatConfigSnapshot combatSnapshot;
    private int instantGuardCueRgb;
    private MaleniaSkillConfigSnapshot skillSnapshot;
    private MaleniaArenaBinding arenaBinding;
    private boolean arenaOwnershipChecked;
    private int arenaEmptyTicks;
    private boolean monitorCreatureEncounter;
    private PhaseHealthPool phaseHealthPool;
    private MaleniaActionCatalog actionCatalog;
    private MaleniaActionRuntime actionRuntime;
    private MaleniaCooldowns cooldowns;
    private MaleniaSkillSelector skillSelector;
    private Map<MaleniaActionId, MaleniaActionPlan> eventPlans = Map.of();
    private MaleniaCombatController combatController;
    private MaleniaIntentExecutor intentExecutor;
    private HealingBudget healingBudget;
    private StaggerTracker<StaggerSourceKey> staggerTracker;
    private TagKey<Item> instantGuardEligibleItemTag;
    private MaleniaDialogueController dialogueController;
    private List<MaleniaDialogueController.DialogueEmission> dialogueEvents = List.of();
    private Set<UUID> activeDialogueParticipants = Set.of();
    private Map<String, IndicatorSnapshotPacket> previousIndicatorPackets = Map.of();
    private Map<String, IndicatorSnapshotPacket> latestIndicatorPackets = Map.of();
    private MaleniaActionSnapshot currentActionSnapshot;
    private long activeHealingActionSequence = -1L;
    private long syncedActionSequence = -1L;
    private ActionPhase syncedActionPhase;
    private StaggerTracker.StaggerState syncedStaggerState;
    private long lastStaggerSyncGameTime = -1L;
    private boolean applyingResolvedDamage;
    private boolean landTravelInWater;
    private float nativeHealthBeforeDamage;
    private double resolvedPhaseHealthLoss;
    private DamageSource defeatDamageSource;
    private boolean defeatFinalized;
    private boolean finalizingDefeat;
    private UUID lastStaggerAttacker;
    private long lastHurtSoundGameTime = -1L;
    private long lastGruntSoundGameTime = -1L;
    private long deflectionStartedGameTick=Long.MIN_VALUE;

    public MaleniaEntity(EntityType<? extends MaleniaEntity> entityType, Level level) {
        super(entityType, level);
        cruiseMoveControl = new MaleniaMoveControl(this,
                () -> cruiseHalted || currentActionSnapshot != null || hasSynchronizedAnimation());
        moveControl = cruiseMoveControl;
        bossEvent = new ServerBossEvent(
                getName(),
                BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.PROGRESS
        );
        bossEvent.setVisible(false);
        setPersistenceRequired();
        PlatformMaleniaArenaNavigation.configure(this);
        PlatformBossAttributes.enableBossHealthRange(this);
        if (!level.isClientSide) applyBaseAttributes(MaleniaConfigProvider.snapshot().general());
        super.setHealth(getMaxHealth());
    }

    private void applyBaseAttributes(MaleniaCombatConfigSnapshot.General general) {
        if (level().isClientSide) return;
        float health = getHealth(), maximum = getMaxHealth();
        if (!PlatformBossAttributes.setBaseValues(getAttributes(), ElderBossesCommonConfig.VALUES.applyConfiguredBossBaseAttributes(),
                general.phaseOneHealth(), general.attackDamage(), general.movementSpeed(), general.followRange(), general.knockbackResistance(),
                general.armor(), general.armorToughness())) return;
        super.setHealth(PlatformBossAttributes.rescaleHealth(health, maximum, getMaxHealth()));
    }

    public static AttributeSupplier.Builder createAttributes(ElderBossesCommonConfig.MaleniaGeneralValues general) {
        AttributeSupplier.Builder builder = Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, general.phaseOneHealth())
                .add(Attributes.ATTACK_DAMAGE, general.attackDamage())
                .add(Attributes.MOVEMENT_SPEED, general.movementSpeed())
                .add(Attributes.FOLLOW_RANGE, general.followRange())
                .add(Attributes.KNOCKBACK_RESISTANCE, general.knockbackResistance())
                .add(Attributes.ARMOR, general.armor())
                .add(Attributes.ARMOR_TOUGHNESS, general.armorToughness());
        return ModAttributes.addScarletRotCapacity(builder, 1_000.0);
    }

    @Override
    protected void definePlatformSynchedData(SynchedDataRegistrar registrar) {
        registrar.define(COMBAT_STATE, MaleniaCombatState.DORMANT.id());
        registrar.define(ACTIVE_PHASE, MaleniaPhase.PHASE_ONE.id());
        registrar.define(STATE_STARTED_GAME_TIME, 0L);
        registrar.define(PHASE_HEALTH, 0.0F);
        registrar.define(PHASE_MAX_HEALTH, 0.0F);
        registrar.define(ACTION_ID, -1);
        registrar.define(ACTION_TICK, -1);
        registrar.define(ANIMATION_CLIP, "");
        registrar.define(ANIMATION_TICK, 0.0F);
        registrar.define(ANIMATION_NEXT_TICK, 0.0F);
        registrar.define(ACTION_SEED, 0L);
        registrar.define(TARGET_ENTITY_ID, -1);
        registrar.define(GRABBED_ENTITY_ID,-1);
        registrar.define(STAGGER, 0.0F);
        registrar.define(STAGGER_CAPACITY, 0.0F);
        registrar.define(HEALING_BUDGET, 0.0F);
        registrar.define(WINGS_VISIBLE, false);
        registrar.define(DIALOGUE_EVENT_ID, -1);
        registrar.define(DIALOGUE_EVENT_START_TICK, 0L);
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    protected net.minecraft.world.entity.ai.control.BodyRotationControl createBodyControl() {
        return new net.minecraft.world.entity.ai.control.BodyRotationControl(this) {
            @Override public void clientTick() {
                if (hasSynchronizedAnimation()) {
                    setYBodyRot(getYRot());
                    setYHeadRot(getYRot());
                } else super.clientTick();
            }
        };
    }

    @Override
    protected float tickHeadTurn(float yaw, float movement) {
        if (hasSynchronizedAnimation()) {
            setYBodyRot(getYRot());
            setYHeadRot(getYRot());
            return movement;
        }
        return super.tickHeadTurn(yaw, movement);
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server && arenaBinding != null && !arenaOwnershipChecked) {
            if (!PlatformMaleniaArenaSavedData.get(server).claim(arenaBinding, getUUID())) {
                discard();
                return;
            }
            arenaOwnershipChecked = true;
        }
        super.tick();
        if (level().isClientSide) {
            return;
        }
        refreshConfiguration();
        dialogueEvents = List.of();

        if (arenaBinding != null) {
            if (level().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
                resetEncounter();
                return;
            }
            if (combatState() != MaleniaCombatState.DEFEATED) {
                if (combatState() == MaleniaCombatState.DORMANT) holdArenaSpawn();
                else if (!arenaBinding.contains(position(), arenaRadius())) {
                    cancelActiveAction(true, false);
                    holdArenaSpawn();
                }
            }
        }

        if (combatState() == MaleniaCombatState.DORMANT) {
            if (aggro.hasAssignment() || tickCount % DORMANT_SCAN_INTERVAL_TICKS == 0) {
                beginEncounter();
            }
            syncNetworkState(Optional.empty(), List.of());
            outputDebugState();
            return;
        }

        // Unbound duels must also end if creature combat is switched off mid-fight.
        if (currentConfig().targeting().creatureCombatMode().enabled()) monitorCreatureEncounter = true;
        if (combatState() != MaleniaCombatState.DEFEATED && (arenaBinding != null || monitorCreatureEncounter)) {
            boolean empty = countEligiblePlayers(followRange()) == 0 && creatureOpponent() == null;
            arenaEmptyTicks = empty ? arenaEmptyTicks + 1 : 0;
            if (arenaEmptyTicks >= Math.max(1, arenaLeashGraceTicks())) {
                resetEncounter();
                return;
            }
        }

        setAggressive(false);
        stateTicks++;
        tickDialogue();
        if (tickCount % COMBAT_HISTORY_PRUNE_INTERVAL_TICKS == 0) {
            pruneCombatHistory(level().getGameTime());
        }
        observeAdditionalPlayers();
        switch (combatState()) {
            case INTRO -> transitionAfter(MaleniaTimings.INTRO_TICKS, MaleniaCombatState.ARENA_CLEARING);
            case ARENA_CLEARING -> tickOpeningSweep();
            case TRANSITION -> tickTransition();
            case AEONIA_OPENING -> {
                if(stateTicks>=MaleniaTimings.AEONIA_OPENING_TICKS && currentActionSnapshot==null)
                    transitionTo(MaleniaCombatState.PHASE_2);
            }
            case STUNNED -> transitionAfter(currentConfig().stagger().stunTicks(), stunnedReturnState);
            case DEFEATED -> transitionAfterDefeat();
            default -> {
            }
        }

        updateGuardStates();
        if (combatController == null || intentExecutor == null) {
            getNavigation().stop();
            syncNetworkState(Optional.empty(), List.of());
            return;
        }
        MaleniaCombatController.TickResult result = combatController.tick();
        currentActionSnapshot = result.action().orElse(null);
        applyControllerTarget(result.target());
        if (currentConfig().targeting().creatureCombatMode().enabled()
                && combatState() != MaleniaCombatState.DEFEATED) aggro.engage(this);
        updateHealingLifecycle(result);
        updateHyperArmorKnockbackResistance(result.action());
        boolean deferredStunTriggered = triggerDeferredStunIfReady(result.action());
        Optional<MaleniaActionSnapshot> activeAction = deferredStunTriggered
            ? Optional.empty()
            : result.action();
        updateCombatNavigation(activeAction);
        instantGuardContacts.clear();
        List<HitOutcome> outcomes = activeAction
            .map(action -> intentExecutor.tick(this, action, result.intents()))
            .orElseGet(() -> intentExecutor.tickPersistentEffects(this));
        processHitOutcomes(outcomes);
        syncCombatComponents(activeAction);
        syncNetworkState(activeAction, result.intents());
        outputDebugState();
    }

    public boolean beginEncounter() {
        int playerCount = countEligiblePlayers(followRange());
        return (playerCount > 0 || creatureOpponent() != null) && beginEncounter(playerCount);
    }

    private double arenaRadius() { return ElderBossesCommonConfig.VALUES.maleniaArenaRadius(); }
    private int arenaLeashGraceTicks() { return ElderBossesCommonConfig.VALUES.maleniaArena().leashGraceTicks(); }
    private boolean arenaUnloadResetsFight() { return ElderBossesCommonConfig.VALUES.maleniaArena().unloadResetsFight(); }

    public void bindArena(MaleniaArenaBinding binding) {
        if (level().isClientSide || arenaBinding != null || phaseHealthPool != null || combatState() != MaleniaCombatState.DORMANT) {
            throw new IllegalStateException("Only a fresh dormant Malenia can bind to an arena");
        }
        arenaBinding = Objects.requireNonNull(binding);
        setPersistenceRequired();
        holdArenaSpawn();
    }

    public Optional<MaleniaArenaBinding> arenaBinding() { return Optional.ofNullable(arenaBinding); }

    public boolean insideBoundArena(Vec3 position) {
        return arenaBinding == null || arenaBinding.contains(position, arenaRadius());
    }

    public boolean insideTargetArena(Vec3 position) {
        // Targeting shares the logical height used by movement and encounter bounds.
        return arenaBinding == null || arenaBinding.contains(position, arenaRadius());
    }

    /** Keep the requested horizontal destination within the arena. */
    public Vec3 arenaHorizontalPoint(Vec3 position) {
        if (arenaBinding == null) throw new IllegalStateException("No bound arena");
        return arenaBinding.clampHorizontal(position, Math.max(.25,arenaRadius()-getBbWidth()/2.0-.1));
    }

    public Vec3 arenaSurfacePoint(Vec3 position) {
        return arenaSurfacePoint(position, position.y);
    }

    public Vec3 arenaSurfacePoint(Vec3 position, double floorReference) {
        if (arenaBinding == null) throw new IllegalStateException("No bound arena");
        Vec3 point = arenaHorizontalPoint(position);
        return MaleniaGrounding.surface(this, point,
                arenaBinding.minimumY(), Math.min(Mth.floor(floorReference+maxUpStep()+1),
                        arenaBinding.maximumY()-Mth.ceil(getBbHeight())))
                .orElse(new Vec3(point.x,arenaBinding.standingAnchor("arena_center").y,point.z));
    }

    public Vec3 arenaGroundPoint(Vec3 position) {
        if (arenaBinding == null) throw new IllegalStateException("No bound arena");
        Vec3 point=arenaHorizontalPoint(position);
        return MaleniaGrounding.surface(this,point,arenaBinding.minimumY(),
                Math.min(Mth.floor(position.y),arenaBinding.maximumY()-Mth.ceil(getBbHeight())))
                .orElse(new Vec3(point.x,arenaBinding.standingAnchor("arena_center").y,point.z));
    }

    private void holdArenaSpawn() {
        getNavigation().stop();
        setCombatTarget(null);
        setNoGravity(false);
        setDeltaMovement(Vec3.ZERO);
        setPos(arenaBinding.standingAnchor("boss_spawn"));
        float yaw = arenaBinding.spawnYaw();
        setYRot(yaw); setYHeadRot(yaw); setYBodyRot(yaw);
        fallDistance = 0;
    }

    private void resetEncounter() {
        cancelActiveAction(true,false);
        resetInvalidEncounterState();
        arenaEmptyTicks = 0;
        if (arenaBinding != null) holdArenaSpawn();
        else {
            getNavigation().stop();
            setCombatTarget(null);
            setNoGravity(false);
            setDeltaMovement(Vec3.ZERO);
        }
        // Keep tracking observers while the bar is hidden so re-entry receives updates.
        syncNetworkState(Optional.empty(),List.of());
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        if (!level().isClientSide && arenaBinding != null) {
            double radius = Math.max(.25,arenaRadius()-getBbWidth()/2.0-.1);
            // Commands can place the entity outside; tick() safely returns it before AI runs.
            if (arenaBinding.contains(position(),arenaRadius())) {
                movement = arenaBinding.clampHorizontal(position().add(movement),radius).subtract(position());
            }
            fallDistance = 0;
        }
        super.move(type,movement);
    }

    @Override
    protected boolean canUseDimensionTravel() { return arenaBinding == null; }

    @Override
    public void travel(Vec3 input) {
        landTravelInWater = isInWater();
        try {
            if (!level().isClientSide && (cruiseHalted || currentActionSnapshot != null)) {
                Vec3 velocity = getDeltaMovement();
                setDeltaMovement(0, velocity.y, 0);
                super.travel(Vec3.ZERO);
                setDeltaMovement(0, getDeltaMovement().y, 0);
            } else super.travel(input);
        } finally {
            landTravelInWater = false;
        }
    }

    @Override
    protected boolean isAffectedByFluids() {
        return !landTravelInWater;
    }

    //? if forge {
    @Override
    public boolean isPushedByFluid(net.minecraftforge.fluids.FluidType type) {
        return type != net.minecraft.world.level.material.Fluids.WATER.getFluidType() && super.isPushedByFluid(type);
    }

    @Override
    public void jumpInFluid(net.minecraftforge.fluids.FluidType type) {
        if (type == net.minecraft.world.level.material.Fluids.WATER.getFluidType()) {
            if (onGround()) jumpFromGround();
        } else super.jumpInFluid(type);
    }
    //?} else {
    /*@Override
    public boolean isPushedByFluid(net.neoforged.neoforge.fluids.FluidType type) {
        return type != net.minecraft.world.level.material.Fluids.WATER.getFluidType() && super.isPushedByFluid(type);
    }

    @Override
    public void jumpInFluid(net.neoforged.neoforge.fluids.FluidType type) {
        if (type == net.minecraft.world.level.material.Fluids.WATER.getFluidType()) {
            if (onGround()) jumpFromGround();
        } else super.jumpInFluid(type);
    }
    *///?}

    @Override
    public void onAboveBubbleCol(boolean down) { }

    @Override
    public void onInsideBubbleColumn(boolean down) { }

    private void haltCruise() {
        cruiseHalted = true;
        getNavigation().stop();
        cruiseMoveControl.stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        nextCruisePathTick = 0;
    }

    @Override
    public boolean shouldDespawnInPeaceful() { return arenaBinding == null && super.shouldDespawnInPeaceful(); }

    public boolean beginEncounter(int initialPlayerCount) {
        if (combatState() != MaleniaCombatState.DORMANT) {
            return false;
        }
        installCombatSnapshot(MaleniaConfigProvider.snapshot());
        skillSnapshot = MaleniaConfigProvider.skillSnapshot();
        int checkedPlayerCount = Mth.clamp(
                initialPlayerCount,
                1,
                combatSnapshot.general().maxActivePlayers()
        );
        phaseHealthPool = new PhaseHealthPool(
                getMaxHealth(),
                getMaxHealth() * combatSnapshot.general().phaseTwoHealth()
                        / combatSnapshot.general().phaseOneHealth(),
                checkedPlayerCount,
                combatSnapshot.general().maxActivePlayers(),
                combatSnapshot.multiplayer().healthPerExtraPlayer(),
                combatSnapshot.general().phaseTwoStartRatio()
        );
        initializeCombatComponents();
        super.setHealth(getMaxHealth());
        syncPhaseHealth();
        bossEvent.setVisible(true);
        return transitionTo(MaleniaCombatState.INTRO);
    }

    public boolean enterStunned() {
        MaleniaCombatState current = combatState();
        if (current != MaleniaCombatState.PHASE_1
                && current != MaleniaCombatState.PHASE_2) {
            return false;
        }
        stunnedReturnState = current;
        boolean transitioned = transitionTo(MaleniaCombatState.STUNNED);
        if (transitioned) {
            playGruntSound(ModSoundEvents.MALENIA_STAGGER.get());
            interruptEvents.addLast(new InterruptEvent(
                    level().getGameTime(),
                    lastStaggerAttacker
            ));
            lastStaggerAttacker = null;
        }
        return transitioned;
    }

    public boolean transitionTo(MaleniaCombatState next) {
        MaleniaCombatState current = combatState();
        if (!MaleniaStateTransitions.allows(current, next)) {
            return false;
        }
        if (shouldCancelActionImmediately(current, next)) {
            boolean clearActionTransients = next != MaleniaCombatState.TRANSITION
                    || combatSnapshot.phaseTransition().clearOwnedSlashHazards();
            cancelActiveAction(
                    clearActionTransients,
                    next == MaleniaCombatState.DEFEATED
            );
        }
        if (next == MaleniaCombatState.DEFEATED) {
            if (healingBudget != null) {
                healingBudget.clear();
            }
            if (cooldowns != null) {
                cooldowns.clear();
            }
            if (staggerTracker != null) {
                staggerTracker.clearAccumulation(level().getGameTime());
            }
        }
        if (next == MaleniaCombatState.TRANSITION
                && !combatSnapshot.phaseTransition().preservePlayerRotBuildup()) {
            cleanseParticipantRot();
        }
        if (next == MaleniaCombatState.PHASE_2) {
            entityData.set(ACTIVE_PHASE, MaleniaPhase.PHASE_TWO.id());
        }
        if (current == MaleniaCombatState.ARENA_CLEARING && openingSweep != null) {
            openingSweep.cancel(this);
            openingSweep = null;
        }
        if (next == MaleniaCombatState.ARENA_CLEARING) {
            haltCruise();
            // A creature duel must not start with the scripted arena-wide execution.
            if (!currentConfig().targeting().creatureCombatMode().enabled()) {
                openingSweep = MaleniaOpeningSweep.begin(this, targetSearchBox(followRange()));
                setNoGravity(true);
            }
            setDeltaMovement(Vec3.ZERO);
        }
        // Aeonia takes off from the end of the transition. Its server intents own
        // the entire flight; the arena anchor must never teleport a fighting boss.
        entityData.set(COMBAT_STATE, next.id());
        entityData.set(STATE_STARTED_GAME_TIME, level().getGameTime());
        stateTicks = 0;
        deflectionStartedGameTick=Long.MIN_VALUE;
        bossEvent.setVisible(next != MaleniaCombatState.DORMANT);
        entityData.set(WINGS_VISIBLE,
                activePhase() == MaleniaPhase.PHASE_TWO
                        && next != MaleniaCombatState.DEFEATED);
        return true;
    }

    private void tickOpeningSweep() {
        haltCruise();
        if (openingSweep == null || openingSweep.tick(this, stateTicks, ElderBossesCommonConfig.VALUES.maleniaOpeningSweepDamage())) {
            transitionTo(MaleniaCombatState.PHASE_1);
        }
    }

    @Override
    //? if forge {
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
    //?} else {
    /*public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
    *///?}
        boolean snap = combatState() == MaleniaCombatState.ARENA_CLEARING;
        //? if forge {
        super.lerpTo(x, y, z, yaw, pitch, snap ? 1 : steps, snap || teleport);
        //?} else {
        /*super.lerpTo(x, y, z, yaw, pitch, snap ? 1 : steps);
        *///?}
        if (!snap) return;
        // Vanilla interpolates even teleport packets. This presentation is a blink, with no travel trail.
        setPos(x, y, z);
        xo = x; yo = y; zo = z;
        setYRot(yaw); setXRot(pitch); setYHeadRot(yaw); setYBodyRot(yaw);
        yRotO = yaw; yHeadRotO = yaw; yBodyRotO = yaw; xRotO = pitch;
    }

    public MaleniaCombatState combatState() {
        return MaleniaCombatState.fromId(entityData.get(COMBAT_STATE));
    }

    public MaleniaPhase activePhase() {
        return MaleniaPhase.fromId(entityData.get(ACTIVE_PHASE));
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable(activePhase() == MaleniaPhase.PHASE_TWO
                ? "entity.elder_bosses.malenia.phase_two" : "entity.elder_bosses.malenia.phase_one");
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (ACTIVE_PHASE.equals(accessor) && bossEvent != null) bossEvent.setName(getName());
    }

    public long stateStartedGameTime() {
        return entityData.get(STATE_STARTED_GAME_TIME);
    }

    public int stateTicks() {
        return stateTicks;
    }

    public float phaseHealth() {
        return entityData.get(PHASE_HEALTH);
    }

    public float phaseMaxHealth() {
        return entityData.get(PHASE_MAX_HEALTH);
    }

    public Optional<MaleniaActionId> actionId() {
        int actionId = entityData.get(ACTION_ID);
        MaleniaActionId[] values = MaleniaActionId.values();
        return actionId >= 0 && actionId < values.length
                ? Optional.of(values[actionId])
                : Optional.empty();
    }

    public int actionTick() {
        return entityData.get(ACTION_TICK);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new PlatformMaleniaAnimationController(this));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    public String animationClip() {
        String synchronizedClip = entityData.get(ANIMATION_CLIP);
        if (!synchronizedClip.isEmpty()) {
            return synchronizedClip;
        }
        if (combatState() == MaleniaCombatState.DORMANT) {
            return "dormant";
        }
        return presentationClock.locomotion(locomotionCandidate(), tickCount);
    }

    private String locomotionCandidate() {
        Vec3 movement = new Vec3(getX() - xo, 0.0, getZ() - zo);
        double horizontalSpeed = movement.horizontalDistanceSqr();
        if (horizontalSpeed > 0.0004 && onGround()) {
            Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
            double ahead = movement.dot(forward);
            double across = movement.x * forward.z - movement.z * forward.x;
            if (Math.abs(across) > Math.abs(ahead) * 1.4) {
                return across > 0 ? "strafe_left" : "strafe_right";
            }
            return ahead < -0.01 ? "walk_back" : horizontalSpeed > 0.05 ? "run" : "walk";
        }
        if (Math.abs(Mth.wrapDegrees(yBodyRot - yBodyRotO)) > 2.0F && onGround()) {
            return Mth.wrapDegrees(yBodyRot - yBodyRotO) > 0 ? "turn_left" : "turn_right";
        }
        return activePhase() == MaleniaPhase.PHASE_TWO ? "idle_phase_two" : "idle_phase_one";
    }

    public boolean hasSynchronizedAnimation() {
        return !entityData.get(ANIMATION_CLIP).isEmpty();
    }

    public boolean activeSourceAction() { return entityData.get(ACTION_ID)>=0 && animationClip().startsWith("source_"); }
    public boolean passiveDeflecting() {
        if(level().isClientSide)return entityData.get(ACTION_ID)<0
                && entityData.get(ANIMATION_CLIP).equals(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.clipName(
                com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.REACTION_CLIP));
        return com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.eligible(combatState(),currentActionSnapshot!=null)
                && deflectionStartedGameTick!=Long.MIN_VALUE
                && level().getGameTime()-deflectionStartedGameTick<deflectionDuration();
    }
    @Override public boolean canSelectActions() {return !passiveDeflecting();}
    private static int deflectionDuration() {
        return (int)Math.ceil(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.instance().clip(
                com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.REACTION_CLIP).duration()*20
                /com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.REACTION_SPEED);
    }
    private boolean canDeflectIncoming() {
        return !level().isClientSide && isAlive()
                && com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.eligible(combatState(),
                currentActionSnapshot!=null || actionRuntime!=null && actionRuntime.snapshot(level().getGameTime()).isPresent());
    }
    private void reactToDeflection() {
        if(passiveDeflecting())return; // A projectile barrage must not restart the pose each hit.
        deflectionStartedGameTick=level().getGameTime();
        haltCruise();
        setAnimationSample(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.clipName(
                com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.REACTION_CLIP),0,
                com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.REACTION_SPEED);
        playSound(ModSoundEvents.MALENIA_PARRY_SUCCESS.get(),1,.95F);
    }
    public boolean deflectIncomingProjectile(net.minecraft.world.entity.projectile.Projectile projectile) {
        if(!canDeflectIncoming() || projectile.isRemoved() || projectile.getOwner()==this)return false;
        reactToDeflection();projectile.discard();return true;
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) return false;
        if (!level().isClientSide) refreshConfiguration();
        if (!level().isClientSide && amount > 0 && combatState() == MaleniaCombatState.DORMANT
                && currentConfig().targeting().creatureCombatMode().enabled()
                && (arenaBinding == null || level().getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL)) {
            LivingEntity attacker = BossAggro.creatureAttacker(source)
                    .filter(creature -> BossAggro.canFight(this, creature)).orElse(null);
            if (attacker != null && beginEncounter(countEligiblePlayers(followRange()))) {
                // The opener triggers the intro, which retains its normal damage protection.
                aggro.recordAggression(attacker, level().getGameTime());
                return false;
            }
        }
        if(amount>0 && canDeflectIncoming()
                && com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.ranged(
                        this,source,currentConfig().targeting().rangedDeflectDistance())) {
            reactToDeflection();
            if(source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile)projectile.discard();
            return false;
        }
        return super.hurt(source,amount);
    }
    public double sourceTicksPerSecond() {
        if(level().isClientSide) {
            double step=entityData.get(ANIMATION_NEXT_TICK)-entityData.get(ANIMATION_TICK);
            return step>1e-5?20/step:20;
        }
        return combatController==null?20:combatController.sourceProgram()
            .map(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceProgram::ticksPerSecond).orElse(20.0); }
    public boolean sourceGrabFinished(int tick) {
        if(intentExecutor==null || combatController==null)return false;
        var program=combatController.sourceProgram().orElseThrow();
        int captured=intentExecutor.sourceCaptureTick();
        return captured<0 ? tick>=Math.ceil(program.gameTicks(program.missSeconds()))
                : tick>=captured+Math.ceil(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.instance().clip(4100).duration()*program.ticksPerSecond());
    }

    public double sourceRemainingTicks(double fromSeconds,double toSeconds) {
        return combatController.sourceProgram().map(p->p.gameTicks(toSeconds)-p.gameTicks(fromSeconds))
                .orElse((toSeconds-fromSeconds)*20);
    }

    public double animationTime(float partialTick) {
        return presentationClock.sample(entityData.get(ANIMATION_CLIP), actionSeed(),
                entityData.get(ANIMATION_TICK), entityData.get(ANIMATION_NEXT_TICK), tickCount + partialTick);
    }

    public void prepareAnimationFrame(float partialTick) {
        animationPartialTick = partialTick;
        presentationClock.advanceGait(animationClip(), animationFrameTime(),
                Mth.lerp(partialTick, xo, getX()), Mth.lerp(partialTick, zo, getZ()));
    }

    public double locomotionTime() {
        return presentationClock.gaitTime(animationClip());
    }

    public double animationTime() {
        return animationTime(animationPartialTick);
    }

    public double animationFrameTime() {
        return tickCount + animationPartialTick;
    }

    public long actionSeed() {
        return entityData.get(ACTION_SEED);
    }

    public int targetEntityId() {
        return entityData.get(TARGET_ENTITY_ID);
    }
    public int grabbedEntityId() {return entityData.get(GRABBED_ENTITY_ID);}

    public float stagger() {
        return entityData.get(STAGGER);
    }

    public float staggerCapacity() {
        return entityData.get(STAGGER_CAPACITY);
    }

    public float healingBudgetRemaining() {
        return entityData.get(HEALING_BUDGET);
    }

    public boolean wingsVisible() {
        return entityData.get(WINGS_VISIBLE);
    }

    public int dialogueEventId() {
        return entityData.get(DIALOGUE_EVENT_ID);
    }

    public long dialogueEventStartTick() {
        return entityData.get(DIALOGUE_EVENT_START_TICK);
    }

    public List<MaleniaDialogueController.DialogueEmission> dialogueEvents() {
        return dialogueEvents;
    }

    public boolean recordPlayerDefeat(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        if (level().isClientSide
                || player.level() != level()
                || dialogueController == null) {
            return false;
        }
        return dialogueController.recordPlayerDefeat(
                player.getUUID(),
                activePhase(),
                level().getGameTime()
        );
    }

    @Override
    public long gameTime() {
        return level().getGameTime();
    }

    @Override
    public int entityId() {
        return getId();
    }

    @Override
    public String phaseSerializedName() {
        return activePhase().serializedName();
    }

    @Override
    public String combatStateSerializedName() {
        return combatState().serializedName();
    }

    @Override
    public long stateStartGameTime() {
        return stateStartedGameTime();
    }

    @Override
    public Optional<MaleniaActionSnapshot> currentActionSnapshot() {
        return currentAction();
    }

    @Override
    public double actionRangeMultiplier() {
        return currentAction()
                .filter(ignored -> skillSnapshot != null)
                .map(action -> skillSnapshot.tuning(action.actionId()).rangeMultiplier())
                .orElse(1.0);
    }

    @Override
    public float healBudget() {
        return healingBudgetRemaining();
    }

    @Override
    public Optional<MaleniaSyncSnapshotFactory.DialogueSnapshot> dialogueSnapshot() {
        return DialogueEvent.fromId(dialogueEventId()).map(event ->
                new MaleniaSyncSnapshotFactory.DialogueSnapshot(
                        event,
                        dialogueEventStartTick()
                )
        );
    }

    @Override
    public int subtitleDurationTicks() {
        return combatSnapshot == null ? 0 : combatSnapshot.dialogue().subtitleDurationTicks();
    }

    @Override
    public MaleniaPhase phase() {
        return activePhase();
    }

    @Override
    public double phaseHealthRatio() {
        return phaseHealthPool == null
                ? 0.0
                : phaseHealthPool.currentHealth() / phaseHealthPool.currentMaximum();
    }

    @Override
    public Collection<? extends LivingEntity> visibleEligibleTargets() {
        return eligibleCombatTargets(followRange());
    }

    @Override
    public double distanceTo(LivingEntity target) {
        return Math.sqrt(MaleniaSpatial.horizontalDistanceSquared(position(), target.position()));
    }

    @Override
    public double targetWeight(LivingEntity target) {
        double creatureWeight = currentConfig().targeting().creatureTargetWeight();
        // At weight zero the candidate pool already gives players priority.
        return target instanceof Player || creatureWeight <= 0.0 ? 1.0 : creatureWeight;
    }

    @Override
    public boolean isUsingItem(LivingEntity target) {
        return target instanceof Player player && player.isUsingItem();
    }

    @Override
    public int guardingTicks(LivingEntity target) {
        GuardState state = guardStates.get(target.getUUID());
        return state == null || !state.blocking() ? 0 : state.ticks();
    }

    @Override
    public int nearbyPlayersWithin(double range) {
        if (!Double.isFinite(range) || range < 0.0) {
            throw new IllegalArgumentException("range must be finite and non-negative");
        }
        return (int) eligiblePlayers(range).stream().count();
    }

    @Override
    public int recentInterrupts(int windowTicks) {
        if (windowTicks <= 0) {
            throw new IllegalArgumentException("windowTicks must be positive");
        }
        long oldestIncludedTick = oldestIncludedTick(level().getGameTime(), windowTicks);
        return (int) interruptEvents.stream()
                .filter(event -> event.gameTick() >= oldestIncludedTick)
                .count();
    }

    @Override
    public double recentDamage(LivingEntity target, int windowTicks) {
        Objects.requireNonNull(target, "target");
        if (windowTicks <= 0) {
            throw new IllegalArgumentException("windowTicks must be positive");
        }
        Deque<DamageEvent> events = recentDamageByAttacker.get(target.getUUID());
        if (events == null) {
            return 0.0;
        }
        long oldestIncludedTick = oldestIncludedTick(level().getGameTime(), windowTicks);
        double total = 0.0;
        for (DamageEvent event : events) {
            if (event.gameTick() >= oldestIncludedTick) {
                total += event.amount();
            }
        }
        return total;
    }

    @Override
    public boolean recentlyInterruptedBy(LivingEntity target, int windowTicks) {
        Objects.requireNonNull(target, "target");
        if (windowTicks <= 0) {
            throw new IllegalArgumentException("windowTicks must be positive");
        }
        long oldestIncludedTick = oldestIncludedTick(level().getGameTime(), windowTicks);
        UUID playerId = target.getUUID();
        return interruptEvents.stream().anyMatch(event -> event.gameTick() >= oldestIncludedTick
                && playerId.equals(event.playerId()));
    }

    @Override
    public double phaseTwoAerialWeightMultiplier() {
        return MaleniaCombatController.DEFAULT_PHASE_TWO_AERIAL_WEIGHT_MULTIPLIER;
    }

    private void transitionAfter(int duration, MaleniaCombatState next) {
        if (stateTicks >= duration) {
            transitionTo(next);
        }
    }

    private void initializeCombatComponents() {
        initializeCombatComponents(null);
    }

    private void initializeCombatComponents(CompoundTag savedData) {
        actionCatalog = new MaleniaActionCatalog(Objects.requireNonNull(skillSnapshot));
        actionRuntime = new MaleniaActionRuntime(actionCatalog);
        actionRuntime.setLifecycleListener(this::broadcastActionDebug);
        cooldowns = savedData == null
            ? new MaleniaCooldowns(actionCatalog, combatSnapshot.selector())
                : readCooldowns(savedData, actionCatalog);
        skillSelector = new MaleniaSkillSelector(skillSnapshot, combatSnapshot.selector());
        MaleniaCombatConfigSnapshot.InstantGuard instantGuard = combatSnapshot.instantGuard();
        instantGuardEligibleItemTag = TagKey.create(
                Registries.ITEM,
                PlatformResourceLocation.parse(instantGuard.eligibleItemTag())
        );
        intentExecutor = new MaleniaIntentExecutor(
            new MaleniaIntentExecutor.GeometryDefaults(
                skillSnapshot.singleSlash().arcDegrees(),
                skillSnapshot.thrust().width()
            ),
            this::tryInstantGuard,
            this::prepareBlockedHitHandling,
            combatSnapshot.performance().maxRotZones()
        );
        healingBudget = savedData == null
                ? createHealingBudget()
                : readHealingBudget(savedData);
        staggerTracker = savedData == null
                ? createStaggerTracker(phaseHealthPool.currentMaximum())
                : readStaggerTracker(savedData);
        dialogueController = savedData == null
            ? new MaleniaDialogueController(combatSnapshot.dialogue())
            : readDialogueController(savedData);
        eventPlans = MaleniaSkillEventPlanner.createPlans(skillSnapshot);
        combatController = new MaleniaCombatController(
                this,
                combatSnapshot,
                skillSnapshot,
                actionCatalog,
                actionRuntime,
                cooldowns,
                skillSelector,
                eventPlans
        );
        activeHealingActionSequence = -1L;
        currentActionSnapshot = null;
        guardStates.clear();
        recentDamageByAttacker.clear();
        // Preserve an assignment or discovered opponent across the dormant -> intro transition.
        monitorCreatureEncounter = combatSnapshot.targeting().creatureCombatMode().enabled();
        if (savedData != null) aggro.clear();
        interruptEvents.clear();
        lastStaggerAttacker = null;
        activeDialogueParticipants = dialogueController.activeLine().isPresent()
                ? dialogueController.persistentState().participants()
                : Set.of();
        syncCombatComponents(Optional.empty());
        syncDialogueActiveLine();
    }

    private HealingBudget createHealingBudget() {
        MaleniaCombatConfigSnapshot.Healing healing = combatSnapshot.healing();
        return new HealingBudget(
                healing.actionCap(),
                healing.windowTicks(),
                healing.windowCap(),
                combatSnapshot.multiplayer().healingWindowCapPerExtraPlayer(),
                combatSnapshot.general().maxActivePlayers()
        );
    }

    private StaggerTracker<StaggerSourceKey> createStaggerTracker(double phaseMaximumHealth) {
        MaleniaCombatConfigSnapshot.Stagger stagger = combatSnapshot.stagger();
        return new StaggerTracker<>(
                phaseMaximumHealth,
                stagger.damageConversionRatio(),
                stagger.capacityHealthRatio(),
                stagger.rapidWindowTicks(),
                stagger.rapidFraction(),
                stagger.distanceBands(),
                stagger.sourceDedupeTicks(),
                stagger.decayDelayTicks(),
                stagger.decayPerTick(),
                stagger.stunTicks(),
                stagger.postStunImmunityTicks()
        );
    }

    private void updateHealingLifecycle(MaleniaCombatController.TickResult result) {
        updateHealingLifecycle(result, true);
    }

    private void updateHealingLifecycle(
            MaleniaCombatController.TickResult result,
            boolean clearActionTransients
    ) {
        result.actionEnded().ifPresent(ended -> {
            if (healingBudget != null && activeHealingActionSequence == ended.sequence()) {
                healingBudget.endAction(ended.sequence());
                activeHealingActionSequence = -1L;
            }
            highestHealingCandidateByGroup.clear();
            if (intentExecutor != null && clearActionTransients) {
                intentExecutor.clearActionTransients();
            }
        });
        result.actionStarted().ifPresent(started -> {
            if (actionCatalog != null && actionCatalog.get(started.actionId()).highThreat()) {
                playGruntSound(ModSoundEvents.MALENIA_GRUNT.get());
            }
            if (healingBudget == null) {
                return;
            }
            if (activeHealingActionSequence >= 0L) {
                healingBudget.abortAction();
            }
            highestHealingCandidateByGroup.clear();
            double actionHealCap = started.actionId() == MaleniaActionId.WATERFOWL_DANCE
                    ? skillSnapshot.waterfowlDance().actionHealCap()
                    : combatSnapshot.healing().actionCap();
            healingBudget.beginAction(started.sequence(), actionHealCap);
            activeHealingActionSequence = started.sequence();
        });
    }

    private void processHitOutcomes(List<HitOutcome> outcomes) {
        if (outcomes.isEmpty()) {
            return;
        }
        Map<HealingHitGroup, Double> healingCandidates = new LinkedHashMap<>();
        for (HitOutcome outcome : outcomes) {
            LivingEntity target = null;
            if (level() instanceof ServerLevel serverLevel) {
                Entity resolvedTarget = serverLevel.getEntity(outcome.targetId());
                if (resolvedTarget instanceof LivingEntity livingTarget) {
                    target = livingTarget;
                }
            }
            double rotBuildup = resolveRotBuildup(outcome);
            boolean applyRot = outcome.contactType() == HitOutcome.ContactType.DAMAGED
                    && rotBuildup > 0.0;
            if (target != null) {
                sendHitFeedback(outcome, target);
                if (outcome.killedTarget() && target instanceof ServerPlayer player) {
                    recordPlayerDefeat(player);
                }
                if (applyRot) {
                    PlayerRotService.addBuildup(
                            target,
                            rotBuildup,
                            getAttributeValue(Attributes.ATTACK_DAMAGE),
                            combatSnapshot.scarletRot()
                    );
                }
            }
            double candidate = healingCandidate(outcome, target);
            if (candidate > 0.0) {
                healingCandidates.merge(
                        new HealingHitGroup(outcome.actionSequence(), outcome.hitIdSuffix()),
                        candidate,
                        Math::max
                );
            }
        }
        if (healingBudget == null
                || phaseHealthPool == null
                || combatState() == MaleniaCombatState.STUNNED) {
            return;
        }
        int playerCount = Math.max(1, countEligiblePlayers(followRange()));
        for (Map.Entry<HealingHitGroup, Double> entry : healingCandidates.entrySet()) {
            HealingHitGroup group = entry.getKey();
            if (group.actionSequence() != activeHealingActionSequence) {
                continue;
            }
            double previousHighest = highestHealingCandidateByGroup.getOrDefault(group, 0.0);
            double newHighest = Math.max(previousHighest, entry.getValue());
            highestHealingCandidateByGroup.put(group, newHighest);
            double incrementalCandidate = newHighest - previousHighest;
            if (incrementalCandidate <= 0.0) {
                continue;
            }
            double headroom = Math.max(
                    0.0,
                    phaseHealthPool.currentMaximum() - phaseHealthPool.currentHealth()
            );
            HealingBudget.HealingGrant grant = healingBudget.consumeHighestCandidate(
                    group.actionSequence(),
                    level().getGameTime(),
                    playerCount,
                    headroom,
                        incrementalCandidate
            );
            if (grant.granted() > 0.0) {
                phaseHealthPool.heal(grant.granted());
            }
        }
        projectNativeHealth();
        syncPhaseHealth();
    }

    private void sendHitFeedback(HitOutcome outcome, LivingEntity target) {
        if (outcome.contactType() == HitOutcome.ContactType.CONTACT) return;
        var result = outcome.blocked()
                ? (instantGuardContacts.remove(target.getUUID() + "/" + outcome.hitIdSuffix())
                    ? com.tonywww.elder_bosses.network.MaleniaHitFeedbackPacket.Result.INSTANT_GUARD
                    : com.tonywww.elder_bosses.network.MaleniaHitFeedbackPacket.Result.BLOCKED)
                : com.tonywww.elder_bosses.network.MaleniaHitFeedbackPacket.Result.DAMAGED;
        Vec3 contact = target.position().add(0, target.getBbHeight() * 0.6, 0)
                .add(position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(target.getBbWidth() * 0.55));
        var packet = new com.tonywww.elder_bosses.network.MaleniaHitFeedbackPacket(getId(), target.getId(),
                outcome.actionSequence(), outcome.actionTick(), outcome.hitIdSuffix(), level().getGameTime(),
                new IndicatorSnapshotPacket.Point(contact.x, contact.y, contact.z), result);
        for (ServerPlayer player : List.copyOf(bossEvent.getPlayers())) PlatformNetwork.sendTo(player, packet);
    }

    private double resolveRotBuildup(HitOutcome outcome) {
        if (outcome.rotBuildup() > 0.0) {
            return outcome.rotBuildup();
        }
        if (activePhase() != MaleniaPhase.PHASE_TWO
                || currentActionSnapshot == null
                || currentActionSnapshot.sequence() != outcome.actionSequence()) {
            return 0.0;
        }
        MaleniaSkillConfigSnapshot.PhaseTwoRot phaseTwoRot = skillSnapshot.phaseTwoRot();
        String hitIdSuffix = outcome.hitIdSuffix();
        return switch (currentActionSnapshot.actionId()) {
            case SINGLE_SLASH, RUNNING_SLASH, RETREAT_SLASH ->
                    hitIdSuffix.equals("slash") ? phaseTwoRot.ordinarySwordBuildup() : 0.0;
            case DOUBLE_SLASH -> switch (hitIdSuffix) {
                case "slash_1", "slash_2" -> phaseTwoRot.ordinarySwordBuildup();
                default -> 0.0;
            };
            case RAPID_SLASHES -> switch (hitIdSuffix) {
                case "opening_1", "opening_2", "opening_3", "finisher" ->
                        phaseTwoRot.ordinarySwordBuildup();
                default -> 0.0;
            };
            case UPWARD_COMBO -> switch (hitIdSuffix) {
                case "upward", "plunge" -> phaseTwoRot.heavyThrustBuildup();
                default -> 0.0;
            };
            case THRUST -> hitIdSuffix.equals("thrust") ? phaseTwoRot.heavyThrustBuildup() : 0.0;
            case GRAB_IMPALE -> switch (hitIdSuffix) {
                case "grab", "impale", "throw" -> phaseTwoRot.heavyThrustBuildup();
                default -> 0.0;
            };
            case WATERFOWL_DANCE -> switch (hitIdSuffix) {
                case "burst_1", "burst_2", "burst_3", "burst_4" -> phaseTwoRot.waterfowlBuildup();
                default -> 0.0;
            };
            case KICK -> hitIdSuffix.equals("kick") ? phaseTwoRot.kickBuildup() : 0.0;
            default -> 0.0;
        };
    }

    private double healingCandidate(HitOutcome outcome, LivingEntity target) {
        MaleniaCombatConfigSnapshot.Healing healing = combatSnapshot.healing();
        if (!healing.enabled()
                || target == null
                || !canHealFromTarget(healing, target)
                || outcome.contactType() == HitOutcome.ContactType.CONTACT
                || outcome.healProfile() == MaleniaSkillConfigSnapshot.HealProfile.NONE) {
            return 0.0;
        }
        DamageFormula formula = switch (outcome.healProfile()) {
            case STANDARD -> healing.standardHeal();
            case HEAVY -> healing.heavyHeal();
            case WATERFOWL -> healing.waterfowlHeal();
            case GRAB -> healing.grabHeal();
            case NONE -> throw new IllegalStateException("NONE healing profile has no formula");
        };
        double candidate = formula.evaluate(getAttributeValue(Attributes.ATTACK_DAMAGE));
        double contactAdjusted = outcome.blocked()
            ? candidate * healing.blockedHitMultiplier()
            : candidate;
        return PlayerRotService.adjustHealing(this, (float) contactAdjusted);
    }

    private static boolean canHealFromTarget(
            MaleniaCombatConfigSnapshot.Healing healing,
            LivingEntity target
    ) {
        if (target.getType().builtInRegistryHolder().is(MaleniaEntityTypeTags.HEALING_EXCLUDED)) {
            return false;
        }
        if (target instanceof Player) {
            return healing.healFromPlayers();
        }
        if (target instanceof ArmorStand) {
            return healing.healFromArmorStands();
        }
        if (target instanceof TamableAnimal tamable && tamable.isTame()) {
            return healing.healFromTamedEntities();
        }
        if (target.getType().builtInRegistryHolder().is(MaleniaEntityTypeTags.HEALING_SUMMONS)) {
            return healing.healFromSummons();
        }
        return healing.healFromNonHostileEntities();
    }

    private void broadcastActionDebug(ActionLifecycleEvent event) {
        if (level().isClientSide || !MaleniaConfigProvider.debugActionBroadcastEnabled()) return;
        MaleniaActionId actionId = MaleniaActionId.valueOf(event.actionId().toUpperCase(Locale.ROOT));
        BossActionDebug.broadcast(this, "malenia", event, new BossActionDebug.State(
                activePhase() == MaleniaPhase.PHASE_ONE ? "P1" : "P2", combatState().serializedName(), stateTicks,
                phaseHealth(), phaseMaxHealth(), stagger(), staggerCapacity(), skillSnapshot.tuning(actionId),
                String.format(Locale.ROOT, "heal_budget=%.2f", healingBudgetRemaining())));
    }

    private void outputDebugState() {
        if (!MaleniaConfigProvider.debugStateOutputEnabled()
                || tickCount % DEBUG_STATE_OUTPUT_INTERVAL_TICKS != 0) {
            return;
        }
        String phase = activePhase() == MaleniaPhase.PHASE_ONE ? "P1" : "P2";
        String action = currentAction().map(snapshot -> String.format(
                Locale.ROOT,
                "%s@%dt/%s",
                snapshot.actionId().serializedName(),
                snapshot.actionTick(),
                snapshot.phase().name().toLowerCase(Locale.ROOT)
        )).orElse("none");
        LivingEntity target = getTarget();
        String targetName = target == null || !target.isAlive()
                ? "none"
                : target.getScoreboardName();
        Component message = Component.literal(String.format(
                Locale.ROOT,
                "[Malenia #%d] %s/%s %dt | action %s | target %s | HP %.1f/%.1f | stagger %.1f/%.1f | heal %.1f",
                getId(),
                phase,
                combatState().serializedName(),
                stateTicks,
                action,
                targetName,
                phaseHealth(),
                phaseMaxHealth(),
                stagger(),
                staggerCapacity(),
                healingBudgetRemaining()
        ));
        double range = followRange();
        for (ServerPlayer player : level().getEntitiesOfClass(
                ServerPlayer.class,
                getBoundingBox().inflate(range),
                candidate -> candidate.isAlive() && distanceToSqr(candidate) <= range * range
        )) {
            player.displayClientMessage(message, true);
        }
    }

    /** Targets written by other code lock the boss onto that creature; the AI's own writes go through setCombatTarget. */
    @Override
    public void setTarget(LivingEntity target) {
        if (!writingCombatTarget && !level().isClientSide) {
            if (target != null && !(target instanceof Player) && !creatureCanFight(target)) return;
            super.setTarget(target);
            aggro.assign(getTarget());
            if (combatController != null) combatController.requestRetarget();
            return;
        }
        super.setTarget(target);
    }

    private void setCombatTarget(LivingEntity target) {
        writingCombatTarget = true;
        try {
            setTarget(target);
        } finally {
            writingCombatTarget = false;
        }
    }

    private void applyControllerTarget(Optional<UUID> targetId) {
        if (!(level() instanceof ServerLevel serverLevel) || targetId.isEmpty()) {
            setCombatTarget(null);
            entityData.set(TARGET_ENTITY_ID, -1);
            return;
        }
        Entity resolvedTarget = serverLevel.getEntity(targetId.get());
        if (!(resolvedTarget instanceof LivingEntity target)
            || !engageableTarget(serverLevel, target, followRange())) {
            setCombatTarget(null);
            entityData.set(TARGET_ENTITY_ID, -1);
            return;
        }
        setCombatTarget(target);
        entityData.set(TARGET_ENTITY_ID, target.getId());
    }

    private void updateCombatNavigation(Optional<MaleniaActionSnapshot> activeAction) {
        MaleniaCombatState state = combatState();
        if (activeAction.isPresent()
                || passiveDeflecting()
                || (state != MaleniaCombatState.PHASE_1
                && state != MaleniaCombatState.PHASE_2)) {
            haltCruise();
            return;
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            haltCruise();
            return;
        }

        getLookControl().setLookAt(target, 30.0F, 30.0F);
        double distance = Math.sqrt(MaleniaSpatial.horizontalDistanceSquared(position(),target.position()));
        long now = level().getGameTime();
        boolean phaseTwo = state == MaleniaCombatState.PHASE_2;
        double scale = MaleniaSpatial.SCALE;
        // The controller's breathing timer gates attacks only; locomotion keeps running.
        double nearRange=OBSERVATION_MIN_RANGE*scale;
        Vec3 destination=MaleniaSpatial.cruiseDestination(position(),target.position(),
                nearRange,(getBbWidth()+target.getBbWidth())*.5+.4,(getId()&1)==0);
        if(arenaBinding!=null) destination=arenaHorizontalPoint(destination);
        double speed=distance<=nearRange+1.5?.48:phaseTwo?.95:distance>12*scale?.85:.48;
        cruiseHalted = false;
        if (now >= nextCruisePathTick) {
            getNavigation().moveTo(destination.x,destination.y,destination.z,speed);
            nextCruisePathTick = now + 8;
        }
        if(getNavigation().isDone()) followTargetTerrain(destination,speed);
    }

    private void followTargetTerrain(Vec3 destination, double speed) {
        Vec3 offset=new Vec3(destination.x-getX(),0,destination.z-getZ());
        double distance=offset.length();
        if(distance<1e-5)return;
        Vec3 direction=offset.scale(1/distance);
        double stride=Math.min(distance,getAttributeValue(Attributes.MOVEMENT_SPEED)*speed);
        Vec3 next=position().add(direction.scale(stride));
        var floor=MaleniaGrounding.surface(this,next,Math.max(getY(),destination.y));
        if(floor.isEmpty()) {
            // Look across the blocking ledge, then climb with real collision-resolved steps.
            Vec3 ahead=position().add(direction.scale(Math.min(distance,getBbWidth()+.5)));
            floor=MaleniaGrounding.surface(this,ahead,destination.y);
        }
        if(floor.isEmpty())return;
        if(arenaBinding!=null)next=arenaBinding.clampHorizontal(next,Math.max(.25,arenaRadius()-getBbWidth()/2-.1));
        double vertical=Mth.clamp(floor.get().y-getY(),-.5,.5);
        move(net.minecraft.world.entity.MoverType.SELF,new Vec3(next.x-getX(),vertical,next.z-getZ()));
        fallDistance=0;
    }

    private void updateGuardStates() {
        Set<UUID> observed = new HashSet<>();
        for (ServerPlayer player : eligiblePlayers(followRange())) {
            UUID playerId = player.getUUID();
            observed.add(playerId);
            GuardState previous = guardStates.get(playerId);
            boolean blocking = player.isUsingItem() && instantGuardEligibleItemTag != null
                    && player.getUseItem().is(instantGuardEligibleItemTag);
            int guardingTicks = blocking
                    ? previous != null && previous.blocking() ? previous.ticks() + 1 : 1
                    : 0;
            long raisedGameTime = blocking && (previous == null || !previous.blocking())
                    ? Math.max(0, level().getGameTime() - player.getTicksUsingItem())
                    : previous == null ? -1L : previous.raisedGameTime();
            guardStates.put(playerId, new GuardState(blocking, guardingTicks, raisedGameTime));
        }
        guardStates.keySet().removeIf(playerId -> !observed.contains(playerId));
    }

    private Optional<MaleniaIntentExecutor.InstantGuardResult> tryInstantGuard(
            ServerPlayer player,
            com.tonywww.elder_bosses.boss.malenia.execution.MaleniaServerIntent.HitSpec hit,
            float attemptedDamage
    ) {
        if (!combatSnapshot.instantGuard().enabled() || !hit.instantGuardEligible()
                || currentActionSnapshot == null) return Optional.empty();
        GuardState guard = guardStates.get(player.getUUID());
        if (guard == null || guard.raisedGameTime() < 0) return Optional.empty();
        MaleniaActionPlan plan = planForAction(currentActionSnapshot.actionId());
        int first = Integer.MAX_VALUE, last = -1;
        for (var scheduled : plan.intents()) {
            var candidate = hitSpec(scheduled.intent());
            if (candidate != null && candidate.hitIdSuffix().equals(hit.hitIdSuffix())) {
                first = Math.min(first, scheduled.actionTick()); last = Math.max(last, scheduled.actionTick());
            }
        }
        var window = new com.tonywww.elder_bosses.boss.malenia.runtime.MaleniaParryWindow(
                Math.max(0, first - combatSnapshot.instantGuard().windowTicks()), last + 1);
        if (!window.accepts(guard.raisedGameTime() - currentActionSnapshot.startGameTick(),
                currentActionSnapshot.actionTick())) return Optional.empty();
        instantGuardContacts.add(player.getUUID() + "/" + hit.hitIdSuffix());
        PlatformShieldDurability.UsedItemSnapshot usedItem =
            PlatformShieldDurability.captureUsedItem(player);
        return Optional.of(new MaleniaIntentExecutor.InstantGuardResult(
            combatSnapshot.instantGuard().blockedDamageMultiplier(),
            healthDamage -> PlatformShieldDurability.applyConfiguredDamage(
                player,
                usedItem,
                healthDamage,
                combatSnapshot.instantGuard().shieldDurabilityMultiplier()
            )
        ));
    }

    private MaleniaIntentExecutor.BlockedHitPreparation prepareBlockedHitHandling(
            ServerPlayer player,
            MaleniaActionId actionId
    ) {
        if (actionId != MaleniaActionId.KICK
                && actionId != MaleniaActionId.WATERFOWL_DANCE) {
            return blockedDamage -> {
            };
        }
        PlatformShieldDurability.UsedItemSnapshot usedItem =
            PlatformShieldDurability.captureUsedItem(player);
        double multiplier = actionId == MaleniaActionId.KICK
                ? skillSnapshot.kick().shieldStaminaMultiplier()
                : 1.0;
        return blockedDamage -> PlatformShieldDurability.applyConfiguredDamage(
            player,
            usedItem,
            blockedDamage,
            multiplier
        );
    }

    private boolean isFacingBoss(ServerPlayer player) {
        Vec3 horizontalView = player.getViewVector(1.0F).multiply(1.0, 0.0, 1.0);
        Vec3 horizontalToBoss = position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
        if (horizontalView.lengthSqr() < 1.0E-6 || horizontalToBoss.lengthSqr() < 1.0E-6) {
            return false;
        }
        return horizontalView.normalize().dot(horizontalToBoss.normalize()) > 0.0;
    }

    private void playHurtSound() {
        playNonverbalSound(
                ModSoundEvents.MALENIA_HURT.get(),
                combatSnapshot.nonverbalAudio().hurtCooldownTicks(),
                true
        );
    }

    public void playActionSound(MaleniaServerIntent.PlaySound cue, Vec3 origin) {
        if (level().isClientSide || combatSnapshot == null) return;
        var audio = combatSnapshot.nonverbalAudio();
        if (!audio.enabled() || audio.volume() <= 0) return;
        level().playSound(null,origin.x,origin.y,origin.z,ModSoundEvents.maleniaAction(cue.sound()),SoundSource.HOSTILE,
                (float)Math.min(16,cue.volume()*audio.volume()),(float)Math.max(.5,Math.min(2,cue.pitch()*audio.pitch())));
    }

    private void playGruntSound(SoundEvent soundEvent) {
        if (combatSnapshot == null) {
            return;
        }
        playNonverbalSound(
                soundEvent,
                combatSnapshot.nonverbalAudio().gruntCooldownTicks(),
                false
        );
    }

    private void playNonverbalSound(SoundEvent soundEvent, int cooldownTicks, boolean hurt) {
        if (combatSnapshot == null || !combatSnapshot.nonverbalAudio().enabled()) {
            return;
        }
        long gameTime = level().getGameTime();
        long lastPlayedGameTime = hurt ? lastHurtSoundGameTime : lastGruntSoundGameTime;
        if (lastPlayedGameTime >= 0L && gameTime - lastPlayedGameTime < cooldownTicks) {
            return;
        }
        MaleniaCombatConfigSnapshot.NonverbalAudio audio = combatSnapshot.nonverbalAudio();
        level().playSound(
                null,
                getX(),
                getY(),
                getZ(),
                soundEvent,
                SoundSource.HOSTILE,
                (float) audio.volume(),
                (float) audio.pitch()
        );
        if (hurt) {
            lastHurtSoundGameTime = gameTime;
        } else {
            lastGruntSoundGameTime = gameTime;
        }
    }

    private static MaleniaServerIntent.HitSpec hitSpec(MaleniaServerIntent intent) {
        if(intent instanceof MaleniaServerIntent.SourceHit hit)return hit.hit();
        if (intent instanceof MaleniaServerIntent.HitSector hitIntent) {
            return hitIntent.hit();
        }
        if (intent instanceof MaleniaServerIntent.HitCapsule hitIntent) {
            return hitIntent.hit();
        }
        if (intent instanceof MaleniaServerIntent.HitCircle hitIntent) {
            return hitIntent.hit();
        }
        if (intent instanceof MaleniaServerIntent.HitAnnulus hitIntent) {
            return hitIntent.hit();
        }
        if (intent instanceof MaleniaServerIntent.RotZone hitIntent) {
            return hitIntent.hit();
        }
        if (intent instanceof MaleniaServerIntent.Grab hitIntent) {
            return hitIntent.hit();
        }
        if (intent instanceof MaleniaServerIntent.HitGrabbed hitIntent) {
            return hitIntent.hit();
        }
        if (intent instanceof MaleniaServerIntent.WaterfowlBurst hitIntent) {
            return hitIntent.hit();
        }
        if (intent instanceof MaleniaServerIntent.PhantomStrike hitIntent) {
            return hitIntent.hit();
        }
        return null;
    }

    private void applyStaggerFromDamage(DamageSource source, double actualHealthLoss) {
        if (actualHealthLoss <= 0.0
                || staggerTracker == null
                || isOpeningAeoniaSequence()
                || (combatState() != MaleniaCombatState.PHASE_1
                && combatState() != MaleniaCombatState.PHASE_2)
                || !(source.getEntity() instanceof Player)) {
            return;
        }
        Entity directEntity = source.getDirectEntity();
        Entity distanceEntity = directEntity != null ? directEntity : source.getEntity();
        double horizontalDistance = Math.hypot(
                getX() - distanceEntity.getX(),
                getZ() - distanceEntity.getZ()
        );
        Player attackingPlayer = (Player) source.getEntity();
        StaggerSourceKey sourceKey = new StaggerSourceKey(
            attackingPlayer.getUUID(),
            source.getMsgId()
        );
        StaggerTracker.StaggerUpdate update = staggerTracker.applyHealthLoss(
                sourceKey,
                actualHealthLoss * com.tonywww.elder_bosses.platforms.compat.PlatformCuriosCompat.staggerMultiplier(attackingPlayer),
                horizontalDistance,
                level().getGameTime(),
                hasHyperArmor(currentAction())
        );
            if (update.appliedIncrease() > 0.0
                && (update.triggered()
                || update.result() == StaggerTracker.StaggerResult.PENDING_STUN)) {
                lastStaggerAttacker = attackingPlayer.getUUID();
            }
        if (update.triggered()) {
            enterStunned();
        }
        syncStagger(update.appliedIncrease() > 0.0);
    }

    private boolean triggerDeferredStunIfReady(Optional<MaleniaActionSnapshot> action) {
        if (staggerTracker == null
                || staggerTracker.state(level().getGameTime())
                != StaggerTracker.StaggerState.PENDING_STUN
                || !stunBoundaryReached(action)) {
            return false;
        }
        staggerTracker.triggerPendingStun(level().getGameTime());
        return enterStunned();
    }

    private boolean stunBoundaryReached(Optional<MaleniaActionSnapshot> action) {
        if (action.isEmpty()) {
            return true;
        }
        MaleniaActionSnapshot snapshot = action.get();
        if (snapshot.actionId() == MaleniaActionId.WATERFOWL_DANCE) {
            return isWaterfowlBurstExclusiveEnd(snapshot.actionTick());
        }
        return !hasHyperArmor(action);
    }

    private Optional<MaleniaActionSnapshot> currentAction() {
        return Optional.ofNullable(currentActionSnapshot);
    }

    private boolean isOpeningAeoniaSequence() {
        return currentActionSnapshot != null
                && currentActionSnapshot.actionId() == MaleniaActionId.SCARLET_AEONIA
                && (combatState() == MaleniaCombatState.AEONIA_OPENING
                || currentActionSnapshot.startGameTick() < stateStartedGameTime());
    }

    private boolean hasHyperArmor(Optional<MaleniaActionSnapshot> action) {
        if (action.isEmpty()) {
            return false;
        }
        MaleniaActionSnapshot snapshot = action.get();
        long elapsedTicks = level().getGameTime() - snapshot.startGameTick();
        int totalTicks = timelineFor(snapshot.actionId()).totalTicks();
        if (elapsedTicks < 0L || elapsedTicks >= totalTicks) {
            return false;
        }
        int actionTick = Math.toIntExact(elapsedTicks);
        return switch (snapshot.actionId()) {
            case KICK -> skillSnapshot.kick().hyperArmor()
                && isActiveActionTick(snapshot.actionId(), actionTick);
            case WATERFOWL_DANCE -> isWaterfowlHyperArmorTick(actionTick);
            case SCARLET_AEONIA -> {
                var timeline = timelineFor(snapshot.actionId());
                yield actionTick >= timeline.activeStartTick(0) + 1 && actionTick < timeline.activeStartTick(0) + 8;
            }
            case SCARLET_PHANTOMS -> skillSnapshot.scarletPhantoms().hyperArmor()
                && actionTick >= planForAction(snapshot.actionId()).intents().stream()
                    .filter(event -> event.intent() instanceof MaleniaServerIntent.LockPhantom)
                    .mapToInt(MaleniaActionPlan.ScheduledIntent::actionTick).min().orElse(Integer.MAX_VALUE)
                && actionTick < timelineFor(snapshot.actionId()).activeEndTick(0);
            default -> false;
        };
    }

        private boolean isActiveActionTick(MaleniaActionId actionId, int actionTick) {
        return timelineFor(actionId).windowAt(actionTick).phase()
            == ActionPhase.ACTIVE;
        }

        private boolean isWaterfowlHyperArmorTick(int actionTick) {
        return planForAction(MaleniaActionId.WATERFOWL_DANCE).intentsAt(actionTick).stream()
                .anyMatch(intent -> intent instanceof MaleniaServerIntent.WaterfowlBurst || intent instanceof MaleniaServerIntent.SourceHit);
        }

        private boolean isWaterfowlBurstExclusiveEnd(int actionTick) {
        return actionTick > 0 && isWaterfowlHyperArmorTick(actionTick - 1)
                && !isWaterfowlHyperArmorTick(actionTick);
        }

        private void updateHyperArmorKnockbackResistance(
            Optional<MaleniaActionSnapshot> action
        ) {
        if (combatSnapshot == null) {
            return;
        }
        PlatformBossAttributes.setHyperArmor(this, hasHyperArmor(action));
        }

    private void cancelActiveAction(
            boolean clearActionTransients,
            boolean clearPersistentEffects
    ) {
        if (combatController != null) {
            updateHealingLifecycle(combatController.cancel(), clearActionTransients);
        }
        highestHealingCandidateByGroup.clear();
        if (intentExecutor != null) {
            if (clearPersistentEffects) {
                intentExecutor.clear();
            } else if (clearActionTransients) {
                intentExecutor.clearActionTransients();
            } else {
                intentExecutor.releaseGrabbedPlayer();
            }
        }
        setCombatTarget(null);
        currentActionSnapshot = null;
        updateHyperArmorKnockbackResistance(Optional.empty());
        entityData.set(TARGET_ENTITY_ID, -1);
        syncAction(Optional.empty());
    }

    private static boolean shouldCancelActionImmediately(
            MaleniaCombatState current,
            MaleniaCombatState next
    ) {
        if (current == MaleniaCombatState.AEONIA_OPENING
                && next == MaleniaCombatState.PHASE_2) {
            return false;
        }
        return current == MaleniaCombatState.PHASE_1
                || current == MaleniaCombatState.AEONIA_OPENING
                || current == MaleniaCombatState.PHASE_2;
    }

    private void syncCombatComponents(Optional<MaleniaActionSnapshot> action) {
        syncAction(action);
        syncStagger();
        if (healingBudget == null || combatSnapshot == null) {
            entityData.set(HEALING_BUDGET, 0.0F);
            return;
        }
        int playerCount = Math.max(1, countEligiblePlayers(followRange()));
        HealingBudget.BudgetSnapshot budget = healingBudget.snapshot(
                level().getGameTime(),
                playerCount
        );
        double remaining = budget.hasActiveAction()
                ? Math.min(budget.actionRemaining(), budget.windowRemaining())
                : budget.windowRemaining();
        entityData.set(HEALING_BUDGET, (float) remaining);
    }

    private void syncAction(Optional<MaleniaActionSnapshot> action) {
        syncAnimation(action);
        if (action.isEmpty()) {
            if (syncedActionSequence >= 0L) {
                entityData.set(ACTION_ID, -1);
                entityData.set(ACTION_TICK, -1);
                entityData.set(ACTION_SEED, 0L);
                syncedActionSequence = -1L;
                syncedActionPhase = null;
            }
            return;
        }
        MaleniaActionSnapshot snapshot = action.get();
        ActionPhase phase = snapshot.phase();
        if (syncedActionSequence == snapshot.sequence() && syncedActionPhase == phase) {
            return;
        }
        entityData.set(ACTION_ID, snapshot.actionId().ordinal());
        entityData.set(ACTION_TICK, snapshot.actionTick());
        entityData.set(ACTION_SEED, snapshot.seed());
        syncedActionSequence = snapshot.sequence();
        syncedActionPhase = phase;
    }

    private void syncAnimation(Optional<MaleniaActionSnapshot> action) {
        entityData.set(GRABBED_ENTITY_ID,intentExecutor==null?-1:intentExecutor.grabbedEntityId());
        if (action.isEmpty()) {
            if (combatState() == MaleniaCombatState.ARENA_CLEARING && openingSweep != null) {
                double time = openingSweep.animationTick(stateTicks);
                if (time < 0) setAnimationSample("idle_phase_one", 0, 0);
                else setAnimationSample(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.clipName(
                        MaleniaOpeningSweep.SLASH_CLIP), time, openingSweep.animationTick(stateTicks + 1));
                return;
            }
            if(passiveDeflecting()) {
                double time=(level().getGameTime()-deflectionStartedGameTick)
                        *com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.REACTION_SPEED;
                setAnimationSample(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.clipName(
                        com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.REACTION_CLIP),time,
                        time+com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.REACTION_SPEED);
                return;
            }
            int source = switch (combatState()) {
                case INTRO -> 20;
                case TRANSITION -> 20001;
                case STUNNED -> 8100;
                case DEFEATED -> 9000;
                default -> -1;
            };
            if (source < 0) { setAnimationSample("",0,0); return; }
            double duration=com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.instance().clip(source).duration()*20;
            int ticks=switch(combatState()) {case INTRO->MaleniaTimings.INTRO_TICKS;case TRANSITION->combatSnapshot.phaseTransition().durationTicks();
                case STUNNED->currentConfig().stagger().stunTicks();case DEFEATED->MaleniaTimings.DEFEATED_TICKS;default->1;};
            double speed=duration/Math.max(1,ticks);
            setAnimationSample(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.clipName(source),
                    Math.min(duration, stateTicks * speed), Math.min(duration, (stateTicks + 1) * speed));
            return;
        }
        var snapshot=action.orElseThrow();
        var program=combatController.sourceProgram().orElseThrow();
        if(snapshot.actionId()==MaleniaActionId.GRAB_IMPALE && intentExecutor.sourceCaptureTick()>=0) {
            double time=(snapshot.actionTick()-intentExecutor.sourceCaptureTick())/program.ticksPerSecond()*20;
            setAnimationSample(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.clipName(4100),time,time+20/program.ticksPerSecond());
            return;
        }
        var sample=program.sample(snapshot.actionTick());
        setAnimationSample(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.clipName(com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.instance().clip(sample.clip()).poseId()),sample.seconds()*20,sample.nextSeconds()*20);
    }

    private MaleniaActionPlan planForAction(MaleniaActionId id) {
        return combatController==null?eventPlans.get(id):combatController.planFor(id);
    }

    private com.tonywww.elder_bosses.combat.action.ActionTimeline timelineFor(MaleniaActionId id) {
        if(combatController!=null && combatController.sourceProgram().filter(p -> p.id()==id).isPresent())
            return combatController.sourceProgram().orElseThrow().timeline();
        return actionCatalog.get(id).timeline();
    }

    private void setAnimationSample(String clip, double current, double next) {
        entityData.set(ANIMATION_CLIP, clip);
        entityData.set(ANIMATION_TICK, (float) current);
        entityData.set(ANIMATION_NEXT_TICK, (float) next);
    }

    private void syncStagger() {
        syncStagger(false);
    }

    private void syncStagger(boolean forceImmediate) {
        if (staggerTracker == null) {
            if (entityData.get(STAGGER) != 0.0F
                    || entityData.get(STAGGER_CAPACITY) != 0.0F) {
                entityData.set(STAGGER, 0.0F);
                entityData.set(STAGGER_CAPACITY, 0.0F);
            }
            syncedStaggerState = null;
            lastStaggerSyncGameTime = -1L;
            return;
        }
        long gameTime = level().getGameTime();
        StaggerTracker.StaggerSnapshot snapshot = staggerTracker.snapshot(gameTime);
        float stagger = (float) snapshot.stagger();
        float capacity = (float) snapshot.capacity();
        float syncedStagger = entityData.get(STAGGER);
        boolean reset = stagger == 0.0F && syncedStagger != 0.0F;
        boolean capacityChanged = Float.compare(
                capacity,
                entityData.get(STAGGER_CAPACITY)
        ) != 0;
        boolean stateChanged = syncedStaggerState != snapshot.state();
        boolean decaySyncDue = stagger < syncedStagger
                && (lastStaggerSyncGameTime < 0L
                || gameTime < lastStaggerSyncGameTime
                || gameTime - lastStaggerSyncGameTime >= STAGGER_DECAY_SYNC_INTERVAL_TICKS);
        if (!forceImmediate && !reset && !capacityChanged && !stateChanged && !decaySyncDue) {
            return;
        }
        entityData.set(STAGGER, stagger);
        entityData.set(STAGGER_CAPACITY, capacity);
        syncedStaggerState = snapshot.state();
        lastStaggerSyncGameTime = gameTime;
    }

    private void tickDialogue() {
        if (dialogueController == null || combatSnapshot == null) {
            return;
        }
        List<UUID> participantIds = eligiblePlayers(followRange())
            .stream()
            .map(ServerPlayer::getUUID)
            .toList();
        dialogueEvents = dialogueController.tick(
            combatState(),
            stateTicks,
            combatSnapshot.phaseTransition().durationTicks(),
            level().getGameTime(),
            participantIds
        );
        if (!dialogueEvents.isEmpty()) {
            activeDialogueParticipants = dialogueEvents.get(dialogueEvents.size() - 1)
                    .participantIds();
        } else if (dialogueController.activeLine().isEmpty()) {
            activeDialogueParticipants = Set.of();
        }
        syncDialogueActiveLine();
    }

    private void syncDialogueActiveLine() {
        Optional<MaleniaDialogueController.ActiveLine> activeLine = dialogueController == null
            ? Optional.empty()
            : dialogueController.activeLine();
        entityData.set(
            DIALOGUE_EVENT_ID,
            activeLine.map(line -> line.event().id()).orElse(-1)
        );
        entityData.set(
            DIALOGUE_EVENT_START_TICK,
            activeLine.map(MaleniaDialogueController.ActiveLine::startGameTick).orElse(0L)
        );
    }

    private void syncNetworkState(
            Optional<MaleniaActionSnapshot> action,
            List<MaleniaServerIntent> intents
    ) {
        long gameTime = level().getGameTime();
        List<IndicatorSnapshotPacket> indicatorPackets = createIndicatorPackets(action, intents);
        Map<String, IndicatorSnapshotPacket> currentById = new LinkedHashMap<>();
        for (IndicatorSnapshotPacket packet : indicatorPackets) {
            currentById.put(packet.indicatorId(), packet);
        }
        latestIndicatorPackets = Map.copyOf(currentById);

        List<IndicatorSnapshotPacket> outboundIndicators = new ArrayList<>();
        for (Map.Entry<String, IndicatorSnapshotPacket> entry : currentById.entrySet()) {
            IndicatorSnapshotPacket previous = previousIndicatorPackets.get(entry.getKey());
            IndicatorSnapshotPacket current = entry.getValue();
            boolean dynamicGeometry = current.shapeType() == IndicatorSnapshotPacket.ShapeType.PATH
                    || current.state() == IndicatorSnapshotPacket.IndicatorState.TRACKING;
            if (!current.equals(previous)
                    && (hasImmediateIndicatorChange(previous, current)
                    || !dynamicGeometry
                    || gameTime % DYNAMIC_INDICATOR_SEND_INTERVAL_TICKS == 0L)) {
                outboundIndicators.add(current);
            }
        }
        for (Map.Entry<String, IndicatorSnapshotPacket> entry : previousIndicatorPackets.entrySet()) {
            if (!currentById.containsKey(entry.getKey())) {
                outboundIndicators.add(expiredPacket(entry.getValue(), gameTime));
            }
        }

        List<ServerPlayer> trackedPlayers = List.copyOf(bossEvent.getPlayers());
        for (ServerPlayer player : trackedPlayers) {
            for (IndicatorSnapshotPacket packet : outboundIndicators) {
                PlatformNetwork.sendTo(player, packet);
            }
        }
        if (!trackedPlayers.isEmpty() && !outboundIndicators.isEmpty()) {
            Map<String, IndicatorSnapshotPacket> sentById = new LinkedHashMap<>(
                    previousIndicatorPackets
            );
            for (IndicatorSnapshotPacket packet : outboundIndicators) {
                IndicatorSnapshotPacket current = currentById.get(packet.indicatorId());
                if (current == null) {
                    sentById.remove(packet.indicatorId());
                } else {
                    sentById.put(packet.indicatorId(), current);
                }
            }
            previousIndicatorPackets = Map.copyOf(sentById);
        }

        MaleniaCombatSnapshotPacket snapshot = MaleniaSyncSnapshotFactory.create(this);
        if (!snapshotChangeDetector.shouldSend(snapshot, gameTime, false)) {
            return;
        }
        for (ServerPlayer player : trackedPlayers) {
            PlatformNetwork.sendTo(player, snapshotForRecipient(snapshot, player));
        }
    }

    private static boolean hasImmediateIndicatorChange(
            IndicatorSnapshotPacket previous,
            IndicatorSnapshotPacket current
    ) {
        return previous == null
                || previous.bossEntityId() != current.bossEntityId()
                || !previous.indicatorId().equals(current.indicatorId())
                || previous.slot() != current.slot()
                || previous.styleRole() != current.styleRole()
                || previous.semantic() != current.semantic()
                || previous.state() != current.state()
                || previous.shapeType() != current.shapeType()
                || previous.startTick() != current.startTick()
                || previous.lockTick() != current.lockTick()
                || previous.activeTick() != current.activeTick()
                || previous.endTick() != current.endTick()
                || previous.instantGuardCue() != current.instantGuardCue();
    }

    private List<IndicatorSnapshotPacket> createIndicatorPackets(
            Optional<MaleniaActionSnapshot> action,
            List<MaleniaServerIntent> intents
    ) {
        if (intentExecutor == null) {
            return List.of();
        }
        Map<String, List<IndicatorPoint>> paths = serverPaths(action, intents);
        List<IndicatorSnapshotPacket> packets = new ArrayList<>();
        if (action.isPresent() && skillSnapshot != null) {
            MaleniaActionSnapshot snapshot = action.get();
            MaleniaActionPlan plan = planForAction(snapshot.actionId());
            if (plan != null && hasRequiredWaterfowlPath(plan, snapshot, paths)) {
                MaleniaIndicatorFrame frame = MaleniaIndicatorGenerator.generate(
                        plan,
                        snapshot,
                        skillSnapshot,
                        indicatorContext(paths)
                );
                if (!combatSnapshot.instantGuard().enabled() || !combatSnapshot.instantGuard().cueEffectEnabled())
                    frame = new MaleniaIndicatorFrame(frame.serverGameTick(), frame.current(), frame.next(), List.of());
                packets.addAll(MaleniaIndicatorPacketMapper.toPackets(
                        frame,
                        combatSnapshot.instantGuard().cuePulseCount(),
                        instantGuardCueRgb,
                        combatSnapshot.instantGuard().windowTicks()
                ));
            }
        }
        for (MaleniaIntentExecutor.PersistentZoneSnapshot zone : intentExecutor.persistentZones()) {
            packets.add(persistentZonePacket(zone));
        }
        return List.copyOf(packets);
    }

    private Map<String, List<IndicatorPoint>> serverPaths(
            Optional<MaleniaActionSnapshot> action,
            List<MaleniaServerIntent> intents
    ) {
        Optional<MaleniaIntentExecutor.MovementTrace> movement = intentExecutor.movementTrace();
        if (action.isPresent() && action.get().actionId() == MaleniaActionId.THRUST) {
            for (var intent : intents) {
                if (intent instanceof MaleniaServerIntent.SourceFrame frame) {
                    var tip = intentExecutor.thrustPreview(position(), frame);
                    if (tip.isPresent()) return Map.of("thrust_" + frame.clip(),
                            List.of(indicatorPoint(position()), indicatorPoint(tip.get())));
                }
            }
        }
        if (action.isEmpty() || movement.isEmpty()) {
            return Map.of();
        }
        MaleniaIntentExecutor.MovementTrace trace = movement.get();
        List<IndicatorPoint> path = List.of(
                indicatorPoint(trace.start(), getY()),
                indicatorPoint(trace.end(), getY())
        );
        Map<String, List<IndicatorPoint>> paths = new LinkedHashMap<>();
        MaleniaActionId actionId = action.get().actionId();
        if (actionId == MaleniaActionId.RUNNING_SLASH
                || actionId == MaleniaActionId.RETREAT_SLASH) {
            paths.put(MaleniaIndicatorGenerator.movementPathKey("slash"), path);
        }
        for (MaleniaServerIntent intent : intents) {
            if (intent instanceof MaleniaServerIntent.WaterfowlBurst burst) {
                paths.put("burst_" + (burst.burstIndex() + 1), path);
            }
        }
        return Map.copyOf(paths);
    }

    private MaleniaIndicatorGenerator.Context indicatorContext(
            Map<String, List<IndicatorPoint>> paths
    ) {
        Map<String, IndicatorPoint> lockedPoints = new LinkedHashMap<>();
        intentExecutor.lockedPoints().forEach((key, point) ->
                lockedPoints.put(key, indicatorPoint(point))
        );
        Map<String, IndicatorPoint> segmentOrigins = new LinkedHashMap<>();
        for (MaleniaIntentExecutor.PersistentZoneSnapshot zone : intentExecutor.persistentZones()) {
            int separator = zone.id().lastIndexOf(':');
            if (separator >= 0 && separator + 1 < zone.id().length()) {
                segmentOrigins.put(zone.id().substring(separator + 1), indicatorPoint(zone.center()));
            }
        }
        Optional<MaleniaIndicatorGenerator.Direction> lockedFacing = intentExecutor.lockedFacing()
                .map(MaleniaEntity::indicatorDirection);
        Optional<IndicatorPoint> trackingTarget = Optional.ofNullable(getTarget())
                .filter(Entity::isAlive)
                .map(Entity::position)
                .map(MaleniaEntity::indicatorPoint);
        return new MaleniaIndicatorGenerator.Context(
                getId(),
                indicatorPoint(position()),
                currentIndicatorDirection(),
                lockedFacing,
                lockedPoints,
                trackingTarget,
                paths,
                segmentOrigins
        );
    }

    private boolean hasRequiredWaterfowlPath(
            MaleniaActionPlan plan,
            MaleniaActionSnapshot action,
            Map<String, List<IndicatorPoint>> paths
    ) {
        if (action.actionId() != MaleniaActionId.WATERFOWL_DANCE) {
            return true;
        }
        MaleniaActionPlan.ScheduledIntent latestBurst = null;
        for (MaleniaActionPlan.ScheduledIntent scheduled : plan.intents()) {
            if (scheduled.actionTick() > action.actionTick()) {
                break;
            }
            if (scheduled.intent() instanceof MaleniaServerIntent.WaterfowlBurst) {
                latestBurst = scheduled;
            }
        }
        if (latestBurst == null
                || action.actionTick() >= latestBurst.actionTick() + WATERFOWL_PATH_RETENTION_TICKS) {
            return true;
        }
        MaleniaServerIntent.WaterfowlBurst burst =
                (MaleniaServerIntent.WaterfowlBurst) latestBurst.intent();
        return paths.containsKey("burst_" + (burst.burstIndex() + 1));
    }

    private IndicatorSnapshotPacket persistentZonePacket(
            MaleniaIntentExecutor.PersistentZoneSnapshot zone
    ) {
        return new IndicatorSnapshotPacket(
                getId(),
                zone.id(),
                IndicatorSnapshotPacket.SegmentSlot.CURRENT,
                IndicatorSnapshotPacket.StyleRole.SCARLET_ROT_DARK_RED,
                IndicatorSnapshotPacket.Semantic.SCARLET_ROT,
                IndicatorSnapshotPacket.IndicatorState.PERSISTENT,
                IndicatorSnapshotPacket.ShapeType.ZONE,
                packetPoint(zone.center()),
                0.0F,
                List.of((float) zone.radius()),
                List.of(),
                zone.startedGameTick(),
                zone.startedGameTick(),
                zone.startedGameTick(),
                zone.endGameTick(),
                false
        );
    }

    private static IndicatorSnapshotPacket expiredPacket(
            IndicatorSnapshotPacket previous,
            long gameTime
    ) {
        if (previous.state() == IndicatorSnapshotPacket.IndicatorState.EXPIRED) {
            return previous;
        }
        long activeTick = Math.min(previous.activeTick(), gameTime);
        long lockTick = Math.min(previous.lockTick(), activeTick);
        long startTick = Math.min(previous.startTick(), lockTick);
        return new IndicatorSnapshotPacket(
                previous.bossEntityId(),
                previous.indicatorId(),
                previous.slot(),
                previous.styleRole(),
                previous.semantic(),
                IndicatorSnapshotPacket.IndicatorState.EXPIRED,
                previous.shapeType(),
                previous.anchor(),
                previous.directionYawDegrees(),
                previous.ranges(),
                previous.pathPoints(),
                startTick,
                lockTick,
                activeTick,
                gameTime,
                previous.instantGuardCue(),
                previous.cuePulseCount(),
                previous.cueRgb()
        );
    }

    private MaleniaCombatSnapshotPacket snapshotForRecipient(
            MaleniaCombatSnapshotPacket snapshot,
            ServerPlayer player
    ) {
        return MaleniaSyncSnapshotFactory.forRecipient(snapshot,
                activeDialogueParticipants.contains(player.getUUID()));
    }

    private MaleniaIndicatorGenerator.Direction currentIndicatorDirection() {
        double yawRadians = Math.toRadians(getYRot());
        return new MaleniaIndicatorGenerator.Direction(
                -Math.sin(yawRadians),
                Math.cos(yawRadians)
        );
    }

    private static MaleniaIndicatorGenerator.Direction indicatorDirection(Vec2 direction) {
        return new MaleniaIndicatorGenerator.Direction(direction.x(), direction.z());
    }

    private static IndicatorPoint indicatorPoint(Vec2 point, double y) {
        return new IndicatorPoint(point.x(), y, point.z());
    }

    private static IndicatorPoint indicatorPoint(Vec3 point) {
        return new IndicatorPoint(point.x, point.y, point.z);
    }

    private static IndicatorSnapshotPacket.Point packetPoint(Vec3 point) {
        return new IndicatorSnapshotPacket.Point(point.x, point.y, point.z);
    }

    private List<ServerPlayer> eligiblePlayers(double range) {
        return level().getEntitiesOfClass(
                ServerPlayer.class,
                targetSearchBox(range),
                player -> player.isAlive()
                        && !player.isSpectator()
                        && !player.isCreative()
                        && insideTargetArena(player.position())
                        && MaleniaSpatial.horizontalDistanceSquared(position(), player.position()) <= range * range
        );
    }

    private List<LivingEntity> eligibleCombatTargets(double range) {
        if (!(level() instanceof ServerLevel server)) return List.of();
        var targeting = currentConfig().targeting();
        List<ServerPlayer> players = eligiblePlayers(range).stream()
                .filter(player -> !isAlliedTo(player) && !player.isAlliedTo(this)).toList();
        return aggro.candidates(server, players, creatureOpponent(), targeting.creatureTargetWeight(),
                targeting.recentDamageWindowTicks(), this::creatureCanFight);
    }

    private boolean creatureCanFight(LivingEntity target) {
        double range = followRange();
        return currentConfig().targeting().creatureCombatMode().enabled()
                && BossAggro.canFight(this, target) && distanceToSqr(target) <= range * range;
    }

    private LivingEntity creatureOpponent() {
        return aggro.opponent(this, currentConfig().targeting().creatureCombatMode(), followRange(),
                this::creatureCanFight, target -> insideTargetArena(target.position()));
    }

    private boolean engageableTarget(ServerLevel serverLevel, LivingEntity target, double range) {
        if (!(target instanceof Player player)) return creatureCanFight(target);
        return player.level() == serverLevel && player.isAlive() && !player.isRemoved()
                && !player.isCreative() && !player.isSpectator() && insideTargetArena(player.position())
                && !isAlliedTo(player) && !player.isAlliedTo(this)
                && MaleniaSpatial.horizontalDistanceSquared(position(), player.position()) <= range * range;
    }

    private net.minecraft.world.phys.AABB targetSearchBox(double range) {
        if (arenaBinding == null) return getBoundingBox().inflate(range);
        return arenaBinding.bounds(arenaRadius());
    }

    private void pruneCombatHistory(long gameTime) {
        int targetingWindow = currentConfig().targeting().recentDamageWindowTicks();
        long oldestDamageTick = oldestIncludedTick(gameTime, targetingWindow);
        recentDamageByAttacker.entrySet().removeIf(entry -> {
            Deque<DamageEvent> events = entry.getValue();
            while (!events.isEmpty() && events.peekFirst().gameTick() < oldestDamageTick) {
                events.removeFirst();
            }
            return events.isEmpty();
        });

        aggro.prune(gameTime, targetingWindow);

        int interruptRetentionTicks = Math.max(
                targetingWindow,
            currentConfig().selector().recentInterruptWindowTicks()
        );
        long oldestInterruptTick = oldestIncludedTick(gameTime, interruptRetentionTicks);
        while (!interruptEvents.isEmpty()
                && interruptEvents.peekFirst().gameTick() < oldestInterruptTick) {
            interruptEvents.removeFirst();
        }
    }

    private static long oldestIncludedTick(long gameTime, int windowTicks) {
        return Math.max(0L, gameTime - windowTicks + 1L);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        boolean firstObserver = bossEvent.getPlayers().isEmpty();
        bossEvent.addPlayer(player);
        for (IndicatorSnapshotPacket packet : latestIndicatorPackets.values()) {
            PlatformNetwork.sendTo(player, packet);
        }
        if (firstObserver) {
            previousIndicatorPackets = latestIndicatorPackets;
        }
        MaleniaCombatSnapshotPacket snapshot = MaleniaSyncSnapshotFactory.create(this);
        PlatformNetwork.sendTo(player, snapshotForRecipient(snapshot, player));
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
        if (bossEvent.getPlayers().isEmpty()) {
            previousIndicatorPackets = Map.of();
        }
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        if (phaseHealthPool == null || !canDamageCurrentState()) {
            return;
        }
        if (MaleniaIncomingDamageResolver.isUnscaled(source)) {
            defeatDamageSource = source;
            resolvedPhaseHealthLoss = damageCurrentPhase(phaseHealthPool.currentHealth());
            recordIncomingDamage(source, resolvedPhaseHealthLoss);
            return;
        }

        double multiplier = MaleniaIncomingDamageResolver.resolve(
                source,
                currentConfig(),
                activePhase() == MaleniaPhase.PHASE_TWO
        ).multiplier();
        float resolvedAmount = (float) Math.min(amount * multiplier, Float.MAX_VALUE);
        applyingResolvedDamage = true;
        nativeHealthBeforeDamage = super.getHealth();
        resolvedPhaseHealthLoss = 0.0;
        defeatDamageSource = source;
        try {
            super.actuallyHurt(source, resolvedAmount);
        } finally {
            applyingResolvedDamage = false;
        }
        recordIncomingDamage(source, resolvedPhaseHealthLoss);
    }

    private void recordIncomingDamage(DamageSource source, double actualHealthLoss) {
        if (actualHealthLoss > 0.0) {
            playHurtSound();
        }
        if (actualHealthLoss > 0.0 && source.getEntity() instanceof LivingEntity attacker && attacker != this) {
            recentDamageByAttacker.computeIfAbsent(
                    attacker.getUUID(),
                    ignored -> new ArrayDeque<>()
            ).addLast(new DamageEvent(level().getGameTime(), actualHealthLoss));
        }
        if (actualHealthLoss > 0.0 && currentConfig().targeting().creatureCombatMode().enabled()) {
            BossAggro.creatureAttacker(source).filter(attacker -> BossAggro.canFight(this, attacker))
                    .ifPresent(attacker -> {
                        arenaEmptyTicks = 0;
                        aggro.recordAggression(attacker, level().getGameTime());
                    });
        }
        applyStaggerFromDamage(source, actualHealthLoss);
    }

    @Override
    public void setHealth(float health) {
        if (finalizingDefeat || level().isClientSide) {
            super.setHealth(health);
            return;
        }
        if (!applyingResolvedDamage) {
            if (health <= 0.0F) {
                exhaustCurrentPhase(damageSources().genericKill());
                return;
            }
            super.setHealth(health);
            return;
        }
        if (phaseHealthPool == null) {
            super.setHealth(health);
            return;
        }

        double resolvedDamage = Math.max(0.0, nativeHealthBeforeDamage - health);
        resolvedPhaseHealthLoss = damageCurrentPhase(resolvedDamage);
    }

    @Override
    public void die(DamageSource source) {
        if (finalizingDefeat) {
            super.die(source);
            return;
        }
        exhaustCurrentPhase(source);
    }

    @Override
    public void kill() {
        if (finalizingDefeat) {
            super.kill();
            return;
        }
        exhaustCurrentPhase(damageSources().genericKill());
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide
                && reason == Entity.RemovalReason.KILLED
                && !defeatFinalized) {
            exhaustCurrentPhase(damageSources().genericKill());
            return;
        }
        // Vanilla's death timer removes the body after the custom defeat sequence.
        // Keeping the hidden boss bar's audience until here avoids an early banner.
        if (!level().isClientSide && !isRemoved() && defeatFinalized
                && reason == Entity.RemovalReason.KILLED) {
            BossDefeatedPacket victory = new BossDefeatedPacket(getUUID(), level().dimension().location(),
                    BossDefeatedPacket.Victory.DEMIGOD_FELLED);
            for (ServerPlayer player : List.copyOf(bossEvent.getPlayers())) {
                if (player.level() == level() && !player.isRemoved()) PlatformNetwork.sendTo(player, victory);
            }
            bossEvent.removeAllPlayers();
        }
        if (!level().isClientSide && arenaBinding != null) {
            if (reason == Entity.RemovalReason.UNLOADED_TO_CHUNK && arenaUnloadResetsFight()
                    && combatState() != MaleniaCombatState.DORMANT && combatState() != MaleniaCombatState.DEFEATED) {
                resetEncounter();
            }
            if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
                PlatformMaleniaArenaSavedData.get(server).release(arenaBinding.origin(),getUUID());
            }
        }
        if (!level().isClientSide && intentExecutor != null) {
            intentExecutor.releaseGrabbedPlayer();
            entityData.set(GRABBED_ENTITY_ID,-1);
        }
        super.remove(reason);
    }

    @Override
    public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) {
        MaleniaCombatState state = combatState();
        return state == MaleniaCombatState.DORMANT
                || state == MaleniaCombatState.INTRO
                || state == MaleniaCombatState.ARENA_CLEARING
                || state == MaleniaCombatState.TRANSITION
                || state == MaleniaCombatState.DEFEATED
                || isAeoniaOpeningInvulnerable()
                || super.isInvulnerableTo(source);
    }

    private boolean isAeoniaOpeningInvulnerable() {
        if (currentActionSnapshot == null
                || currentActionSnapshot.actionId() != MaleniaActionId.SCARLET_AEONIA) {
            return false;
        }
        long actionTick = level().getGameTime() - currentActionSnapshot.startGameTick();
        return actionTick >= 0L && actionTick < timelineFor(MaleniaActionId.SCARLET_AEONIA).activeStartTick(0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (arenaBinding != null) {
            tag.put("ArenaBinding",arenaBinding.save());
        }
        tag.putString("CombatState", combatState().serializedName());
        tag.putInt("CombatStateId", combatState().id());
        tag.putInt("ActivePhaseId", activePhase().id());
        tag.putInt("StateTicks", stateTicks);
        if (openingSweep != null) tag.put("OpeningSweep", openingSweep.save());
        tag.putInt("StunnedReturnStateId", stunnedReturnState.id());
        tag.putBoolean("DefeatFinalized", defeatFinalized);
        if (phaseHealthPool != null) {
            tag.put(PHASE_HEALTH_TAG, writePhaseHealth(phaseHealthPool.persistentState()));
        }
        if (healingBudget != null) {
            tag.put(
                    HEALING_BUDGET_TAG,
                    writeHealingBudget(healingBudget.persistentState(level().getGameTime()))
            );
        }
        if (staggerTracker != null) {
            tag.put(
                    STAGGER_TRACKER_TAG,
                    writeStaggerTracker(staggerTracker.persistentState(level().getGameTime()))
            );
        }
        if (cooldowns != null) {
            tag.put(COOLDOWNS_TAG, writeCooldowns(cooldowns.snapshot(level().getGameTime())));
        }
        if (dialogueController != null) {
            tag.put(DIALOGUE_STATE_TAG, writeDialogueState(dialogueController.persistentState()));
        }
        if (currentActionSnapshot != null) {
            tag.putString(ACTIVE_ACTION_ID_TAG, currentActionSnapshot.actionId().serializedName());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arenaBinding = tag.contains("ArenaBinding",Tag.TAG_COMPOUND) ? new MaleniaArenaBinding(tag.getCompound("ArenaBinding")) : null;
        PlatformMaleniaArenaNavigation.configure(this);
        arenaOwnershipChecked = false;
        arenaEmptyTicks = 0;
        if (arenaBinding != null) {
            setPersistenceRequired();
        }
        MaleniaCombatState restoredState = MaleniaCombatState.fromId(tag.getInt("CombatStateId"));
        defeatFinalized = tag.getBoolean("DefeatFinalized");
        if (restoredState == MaleniaCombatState.DEFEATED && defeatFinalized) {
            super.setHealth(0.0F);
            discard();
            return;
        }
        boolean recoveredOpeningAeonia = restoredState == MaleniaCombatState.AEONIA_OPENING;
        if (recoveredOpeningAeonia) {
            restoredState = MaleniaCombatState.PHASE_2;
            stateTicks = 0;
        } else {
            stateTicks = Math.max(0, tag.getInt("StateTicks"));
        }
        entityData.set(COMBAT_STATE, restoredState.id());
        openingSweep = restoredState == MaleniaCombatState.ARENA_CLEARING && tag.contains("OpeningSweep", Tag.TAG_COMPOUND)
                ? MaleniaOpeningSweep.load(tag.getCompound("OpeningSweep")) : null;
        entityData.set(ACTIVE_PHASE, MaleniaPhase.fromId(tag.getInt("ActivePhaseId")).id());
        stunnedReturnState = MaleniaCombatState.fromId(tag.getInt("StunnedReturnStateId"));
        if (stunnedReturnState != MaleniaCombatState.PHASE_1
                && stunnedReturnState != MaleniaCombatState.PHASE_2) {
            stunnedReturnState = activePhase() == MaleniaPhase.PHASE_TWO
                    ? MaleniaCombatState.PHASE_2
                    : MaleniaCombatState.PHASE_1;
        }
        installCombatSnapshot(MaleniaConfigProvider.snapshot());
        skillSnapshot = MaleniaConfigProvider.skillSnapshot();
        phaseHealthPool = readPhaseHealth(tag);
        if (combatState() != MaleniaCombatState.DORMANT
                && (phaseHealthPool == null || combatSnapshot == null || skillSnapshot == null)) {
            resetInvalidEncounterState();
        } else if (phaseHealthPool != null) {
            entityData.set(
                    ACTIVE_PHASE,
                    phaseHealthPool.activePhase() == PhaseHealthPool.Phase.ONE
                            ? MaleniaPhase.PHASE_ONE.id()
                            : MaleniaPhase.PHASE_TWO.id()
            );
            initializeCombatComponents(tag);
            readSavedActionId(tag).ifPresent(combatController::settleRestoredAction);
            if (recoveredOpeningAeonia
                    && cooldowns.snapshot(level().getGameTime())
                    .phaseTwoOpeningRemainingTicks().isEmpty()) {
                cooldowns.recordPhaseTwoOpeningEnded(level().getGameTime());
            }
            projectNativeHealth();
            syncPhaseHealth();
            bossEvent.setVisible(combatState() != MaleniaCombatState.DORMANT);
            entityData.set(
                    WINGS_VISIBLE,
                    activePhase() == MaleniaPhase.PHASE_TWO
                            && combatState() != MaleniaCombatState.DEFEATED
            );
        }
        entityData.set(STATE_STARTED_GAME_TIME, Math.max(0L, level().getGameTime() - stateTicks));
        if (arenaBinding != null && arenaUnloadResetsFight() && combatState() != MaleniaCombatState.DEFEATED) {
            // Chunk serialization happens before removal; reset again on load to honor the policy.
            resetEncounter();
        }
        if (combatState() == MaleniaCombatState.DORMANT) applyBaseAttributes(MaleniaConfigProvider.snapshot().general());
    }

    private void tickTransition() {
        MaleniaCombatConfigSnapshot.PhaseTransition phaseTransition =
            combatSnapshot.phaseTransition();
        int durationTicks = phaseTransition.durationTicks();
        if (stateTicks >= Math.min(SECOND_PHASE_INITIALIZATION_TICK, durationTicks)
                && phaseHealthPool != null
                && phaseHealthPool.activePhase() == PhaseHealthPool.Phase.ONE) {
            int playerCount = Math.max(1, countEligiblePlayers(
                    followRange()
            ));
            phaseHealthPool.startSecondPhase(playerCount);
            entityData.set(ACTIVE_PHASE, MaleniaPhase.PHASE_TWO.id());
            entityData.set(WINGS_VISIBLE, true);
                updateStaggerForSecondPhase(phaseTransition.resetStagger());
            syncPhaseHealth();
        }
        if (stateTicks >= durationTicks) {
            transitionTo(phaseTransition.openingAeonia()
                    ? MaleniaCombatState.AEONIA_OPENING : MaleniaCombatState.PHASE_2);
        }
    }

            private void updateStaggerForSecondPhase(boolean resetStagger) {
            double phaseMaximumHealth = phaseHealthPool.currentMaximum();
            long gameTime = level().getGameTime();
            if (resetStagger) {
                staggerTracker.resetForPhase(phaseMaximumHealth, gameTime);
                return;
            }
            StaggerTracker.PersistentState state = staggerTracker.persistentState(gameTime);
            double capacity = phaseMaximumHealth * state.capacityHealthRatio();
            double retainedStagger = Math.min(state.stagger(), capacity);
            boolean hasTimedState = state.remainingStunnedTicks() > 0L
                || state.remainingImmunityTicks() > 0L;
            boolean pendingStun = !hasTimedState && retainedStagger == capacity;
            long remainingDecayDelayTicks = retainedStagger == 0.0 || pendingStun
                ? 0L
                : state.remainingDecayDelayTicks();
            staggerTracker = StaggerTracker.restore(
                new StaggerTracker.PersistentState(
                    phaseMaximumHealth,
                    retainedStagger,
                    state.damageConversionRatio(),
                    state.capacityHealthRatio(),
                    state.rapidWindowTicks(),
                    state.rapidFraction(),
                    state.distanceBands(),
                    state.sourceDedupeTicks(),
                    state.decayDelayTicks(),
                    state.decayPerTick(),
                    state.stunnedTicks(),
                    state.immunityTicks(),
                    remainingDecayDelayTicks,
                    state.remainingStunnedTicks(),
                    state.remainingImmunityTicks(),
                    pendingStun,
                    state.rapidLimited(), state.rapidBudget(), state.recentRawRate(),
                    state.milestoneTier(), state.milestoneElapsedTicks()
                ),
                gameTime
            );
            }

            private void cleanseParticipantRot() {
            for (ServerPlayer player : eligiblePlayers(followRange())) {
                PlayerRotService.cleanse(player);
            }
            }

    private void transitionAfterDefeat() {
        long endTick = dialogueController == null ? MaleniaTimings.DEFEATED_TICKS : dialogueController.defeatEndTick();
        if (stateTicks < endTick || defeatFinalized) {
            return;
        }
        defeatFinalized = true;
        bossEvent.setVisible(false);
        finalizingDefeat = true;
        try {
            setHealth(0.0F);
            die(defeatDamageSource != null ? defeatDamageSource : damageSources().genericKill());
        } finally {
            finalizingDefeat = false;
        }
    }

    private void observeAdditionalPlayers() {
        if (phaseHealthPool == null || combatSnapshot == null) {
            return;
        }
        if (combatState() == MaleniaCombatState.TRANSITION
                && phaseHealthPool.activePhase() == PhaseHealthPool.Phase.ONE) {
            return;
        }
        int interval = combatSnapshot.multiplayer().retargetIntervalTicks();
        if (tickCount % interval != 0) {
            return;
        }
        int playerCount = countEligiblePlayers(followRange());
        if (playerCount == 0) {
            return;
        }
        PhaseHealthPool.ScalingChange change = phaseHealthPool
            .increaseCurrentPhaseForPlayerCount(playerCount);
        if (change.changed()) {
            if (staggerTracker != null) {
                staggerTracker.increasePhaseMaximumHealth(change.newMaximum());
            }
            syncPhaseHealth();
        }
    }

    private int countEligiblePlayers(double range) {
        MaleniaCombatConfigSnapshot snapshot = currentConfig();
        int count = eligiblePlayers(range).size();
        return Mth.clamp(count, 0, snapshot.general().maxActivePlayers());
    }

    private boolean canDamageCurrentState() {
        MaleniaCombatState state = combatState();
        return state == MaleniaCombatState.PHASE_1
                || state == MaleniaCombatState.PHASE_2
                || state == MaleniaCombatState.STUNNED
                || state == MaleniaCombatState.AEONIA_OPENING;
    }

    private void exhaustCurrentPhase(DamageSource source) {
        if (level().isClientSide || phaseHealthPool == null || !canDamageCurrentState()) {
            return;
        }
        defeatDamageSource = source;
        double actualHealthLoss = damageCurrentPhase(phaseHealthPool.currentHealth());
        recordIncomingDamage(source, actualHealthLoss);
    }

    private double damageCurrentPhase(double requestedDamage) {
        PhaseHealthPool.HealthChange change = phaseHealthPool.damage(requestedDamage);
        if (change.applied() > 0.0 && phaseHealthPool.isCurrentPhaseDepleted()) {
            if (phaseHealthPool.activePhase() == PhaseHealthPool.Phase.ONE) {
                transitionTo(MaleniaCombatState.TRANSITION);
            } else {
                transitionTo(MaleniaCombatState.DEFEATED);
            }
        }
        projectNativeHealth();
        syncPhaseHealth();
        return change.applied();
    }

    private void syncPhaseHealth() {
        if (phaseHealthPool == null) {
            entityData.set(PHASE_HEALTH, 0.0F);
            entityData.set(PHASE_MAX_HEALTH, 0.0F);
            bossEvent.setProgress(0.0F);
            return;
        }
        float current = (float) phaseHealthPool.currentHealth();
        float maximum = (float) phaseHealthPool.currentMaximum();
        entityData.set(PHASE_HEALTH, current);
        entityData.set(PHASE_MAX_HEALTH, maximum);
        bossEvent.setProgress(Mth.clamp(current / maximum, 0.0F, 1.0F));
    }

    private void projectNativeHealth() {
        if (phaseHealthPool == null) {
            return;
        }
        if (phaseHealthPool.currentHealth() <= 0.0) {
            super.setHealth(1.0F);
            return;
        }
        double ratio = phaseHealthPool.currentHealth() / phaseHealthPool.currentMaximum();
        super.setHealth(Math.max(1.0F, (float) (getMaxHealth() * ratio)));
    }

    @Override
    public double followRange(double configuredRange) {
        return followRange();
    }

    private double followRange() {
        return getAttributeValue(Attributes.FOLLOW_RANGE);
    }

    private void refreshConfiguration() {
        if (combatSnapshot == null || actionCatalog == null) return;
        var combat = MaleniaConfigProvider.snapshot(); var skills = MaleniaConfigProvider.skillSnapshot();
        if (combat == combatSnapshot && skills == skillSnapshot) return;
        if (combatSnapshot.targeting().creatureCombatMode() != combat.targeting().creatureCombatMode()) {
            aggro.clear();
            combatController.requestRetarget();
            if (getTarget() != null && !(getTarget() instanceof Player)) setCombatTarget(null);
        }
        combatSnapshot = combat; skillSnapshot = skills;
        instantGuardCueRgb = MaleniaIndicatorPacketMapper.parseHexColor(combat.instantGuard().redCueColor());
        actionCatalog.configure(skills); cooldowns.configure(combat.selector());
        skillSelector.configure(skills, combat.selector()); combatController.configure(combat, skills);
        eventPlans = MaleniaSkillEventPlanner.createPlans(skills);
        intentExecutor.configure(skills,combat);
        var healing = combat.healing();
        healingBudget.configure(healing.actionCap(), healing.windowTicks(), healing.windowCap(),
                combat.multiplayer().healingWindowCapPerExtraPlayer(), combat.general().maxActivePlayers());
        healingBudget.configureActiveCap(currentActionSnapshot != null && currentActionSnapshot.actionId() == MaleniaActionId.WATERFOWL_DANCE
                ? skills.waterfowlDance().actionHealCap() : healing.actionCap());
        phaseHealthPool.configure(combat.general().maxActivePlayers(), combat.multiplayer().healthPerExtraPlayer(), combat.general().phaseTwoStartRatio());
        var stagger = combat.stagger();
        staggerTracker.configure(stagger.damageConversionRatio(), stagger.capacityHealthRatio(), stagger.rapidWindowTicks(),
                stagger.rapidFraction(), stagger.distanceBands(), stagger.sourceDedupeTicks(), stagger.decayDelayTicks(),
                stagger.decayPerTick(), stagger.stunTicks(), stagger.postStunImmunityTicks());
        dialogueController.configure(combat.dialogue());
        instantGuardEligibleItemTag = TagKey.create(Registries.ITEM, PlatformResourceLocation.parse(combat.instantGuard().eligibleItemTag()));
    }

    private MaleniaCombatConfigSnapshot currentConfig() {
        return MaleniaConfigProvider.snapshot();
    }

    private void installCombatSnapshot(MaleniaCombatConfigSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        int parsedCueRgb = MaleniaIndicatorPacketMapper.parseHexColor(
                snapshot.instantGuard().redCueColor()
        );
        combatSnapshot = snapshot;
        instantGuardCueRgb = parsedCueRgb;
        applyBaseAttributes(snapshot.general());
    }

    private void clearCombatSnapshot() {
        combatSnapshot = null;
        instantGuardCueRgb = 0;
    }

    private void resetInvalidEncounterState() {
        monitorCreatureEncounter = false;
        if (openingSweep != null) openingSweep.cancel(this);
        openingSweep = null;
        deflectionStartedGameTick=Long.MIN_VALUE;
        if (intentExecutor != null) {
            intentExecutor.clear();
        }
        phaseHealthPool = null;
        clearCombatSnapshot();
        skillSnapshot = null;
        actionCatalog = null;
        actionRuntime = null;
        cooldowns = null;
        skillSelector = null;
        eventPlans = Map.of();
        combatController = null;
        intentExecutor = null;
        healingBudget = null;
        staggerTracker = null;
        instantGuardEligibleItemTag = null;
        dialogueController = null;
        dialogueEvents = List.of();
        activeDialogueParticipants = Set.of();
        currentActionSnapshot = null;
        activeHealingActionSequence = -1L;
        syncedActionSequence = -1L;
        syncedActionPhase = null;
        syncedStaggerState = null;
        lastStaggerSyncGameTime = -1L;
        highestHealingCandidateByGroup.clear();
        guardStates.clear();
        recentDamageByAttacker.clear();
        aggro.clear();
        interruptEvents.clear();
        lastStaggerAttacker = null;
        previousIndicatorPackets = Map.of();
        latestIndicatorPackets = Map.of();
        snapshotChangeDetector.clear();
        stateTicks = 0;
        stunnedReturnState = MaleniaCombatState.PHASE_1;
        entityData.set(COMBAT_STATE, MaleniaCombatState.DORMANT.id());
        entityData.set(ACTIVE_PHASE, MaleniaPhase.PHASE_ONE.id());
        entityData.set(PHASE_HEALTH, 0.0F);
        entityData.set(PHASE_MAX_HEALTH, 0.0F);
        entityData.set(ACTION_ID, -1);
        entityData.set(ACTION_TICK, -1);
        entityData.set(ACTION_SEED, 0L);
        entityData.set(TARGET_ENTITY_ID, -1);
        entityData.set(STAGGER, 0.0F);
        entityData.set(STAGGER_CAPACITY, 0.0F);
        entityData.set(HEALING_BUDGET, 0.0F);
        entityData.set(WINGS_VISIBLE, false);
        entityData.set(DIALOGUE_EVENT_ID, -1);
        entityData.set(DIALOGUE_EVENT_START_TICK, 0L);
        bossEvent.setProgress(0.0F);
        bossEvent.setVisible(false);
        applyBaseAttributes(MaleniaConfigProvider.snapshot().general());
        super.setHealth(getMaxHealth());
    }

    private static CompoundTag writePhaseHealth(PhaseHealthPool.PersistentState state) {
        CompoundTag tag = new CompoundTag();
        tag.putString("ActivePhase", state.activePhase().name());
        tag.putDouble("PhaseOneBaseMaximum", state.phaseOneBaseMaximum());
        tag.putDouble("PhaseOneMaximum", state.phaseOneMaximum());
        tag.putDouble("PhaseOneCurrent", state.phaseOneCurrent());
        tag.putInt("PhaseOneScaledPlayerCount", state.phaseOneScaledPlayerCount());
        tag.putDouble("PhaseTwoBaseMaximum", state.phaseTwoBaseMaximum());
        tag.putDouble("PhaseTwoMaximum", state.phaseTwoMaximum());
        tag.putDouble("PhaseTwoCurrent", state.phaseTwoCurrent());
        tag.putInt("PhaseTwoScaledPlayerCount", state.phaseTwoScaledPlayerCount());
        return tag;
    }

    private static PhaseHealthPool readPhaseHealth(CompoundTag parent) {
        if (!parent.contains(PHASE_HEALTH_TAG)) {
            return null;
        }
        CompoundTag tag = parent.getCompound(PHASE_HEALTH_TAG);
        try {
            PhaseHealthPool.PersistentState state = new PhaseHealthPool.PersistentState(
                    PhaseHealthPool.Phase.valueOf(tag.getString("ActivePhase")),
                    tag.getDouble("PhaseOneBaseMaximum"),
                    tag.getDouble("PhaseOneMaximum"),
                    tag.getDouble("PhaseOneCurrent"),
                    tag.getInt("PhaseOneScaledPlayerCount"),
                    tag.getDouble("PhaseTwoBaseMaximum"),
                    tag.getDouble("PhaseTwoMaximum"),
                    tag.getDouble("PhaseTwoCurrent"),
                    tag.getInt("PhaseTwoScaledPlayerCount"),
                    MaleniaConfigProvider.snapshot().general().maxActivePlayers(),
                    MaleniaConfigProvider.snapshot().multiplayer().healthPerExtraPlayer(),
                    MaleniaConfigProvider.snapshot().general().phaseTwoStartRatio()
            );
            return PhaseHealthPool.restore(state);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static CompoundTag writeHealingBudget(HealingBudget.PersistentState state) {
        CompoundTag tag = new CompoundTag();
        ListTag entries = new ListTag();
        for (HealingBudget.WindowEntryState entry : state.windowEntries()) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putInt("AgeTicks", entry.ageTicks());
            entryTag.putDouble("Amount", entry.amount());
            entries.add(entryTag);
        }
        tag.put("WindowEntries", entries);
        return tag;
    }

    private HealingBudget readHealingBudget(CompoundTag parent) {
        if (!parent.contains(HEALING_BUDGET_TAG, Tag.TAG_COMPOUND)) {
            return createHealingBudget();
        }
        try {
            CompoundTag tag = parent.getCompound(HEALING_BUDGET_TAG);
            ListTag entriesTag = tag.getList("WindowEntries", Tag.TAG_COMPOUND);
                List<HealingBudget.WindowEntryState> entries = new java.util.ArrayList<>(
                    entriesTag.size()
                );
            for (int index = 0; index < entriesTag.size(); index++) {
                CompoundTag entry = entriesTag.getCompound(index);
                entries.add(new HealingBudget.WindowEntryState(
                        entry.getInt("AgeTicks"),
                        entry.getDouble("Amount")
                ));
            }
            MaleniaCombatConfigSnapshot.Healing healing = combatSnapshot.healing();
            HealingBudget.PersistentState state = new HealingBudget.PersistentState(
                    healing.actionCap(),
                    healing.windowTicks(),
                    healing.windowCap(),
                    combatSnapshot.multiplayer().healingWindowCapPerExtraPlayer(),
                    combatSnapshot.general().maxActivePlayers(),
                    entries
            );
            return HealingBudget.restore(state, level().getGameTime());
        } catch (IllegalArgumentException exception) {
            return createHealingBudget();
        }
    }

    private static CompoundTag writeStaggerTracker(StaggerTracker.PersistentState state) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("Stagger", state.stagger());
        tag.putLong("RemainingDecayDelayTicks", state.remainingDecayDelayTicks());
        tag.putLong("RemainingStunnedTicks", state.remainingStunnedTicks());
        tag.putLong("RemainingImmunityTicks", state.remainingImmunityTicks());
        tag.putBoolean("PendingStun", state.pendingStun());
        tag.putBoolean("RapidLimited", state.rapidLimited());
        tag.putDouble("RapidBudget", state.rapidBudget());
        tag.putDouble("RecentRawRate", state.recentRawRate());
        tag.putInt("MilestoneTier", state.milestoneTier());
        tag.putInt("MilestoneElapsedTicks", state.milestoneElapsedTicks());
        return tag;
    }

    private StaggerTracker<StaggerSourceKey> readStaggerTracker(CompoundTag parent) {
        if (!parent.contains(STAGGER_TRACKER_TAG, Tag.TAG_COMPOUND)) {
            return createStaggerTracker(phaseHealthPool.currentMaximum());
        }
        try {
            CompoundTag tag = parent.getCompound(STAGGER_TRACKER_TAG);
            MaleniaCombatConfigSnapshot.Stagger stagger = combatSnapshot.stagger();
            double capacity = phaseHealthPool.currentMaximum()*stagger.capacityHealthRatio();
            StaggerTracker.PersistentState state = new StaggerTracker.PersistentState(
                    phaseHealthPool.currentMaximum(),
                    tag.getBoolean("PendingStun") ? capacity : Math.min(tag.getDouble("Stagger"),Math.nextDown(capacity)),
                    stagger.damageConversionRatio(),
                    stagger.capacityHealthRatio(),
                    stagger.rapidWindowTicks(),
                    stagger.rapidFraction(),
                    stagger.distanceBands(),
                    stagger.sourceDedupeTicks(),
                    stagger.decayDelayTicks(),
                    stagger.decayPerTick(),
                    stagger.stunTicks(),
                    stagger.postStunImmunityTicks(),
                    tag.getLong("RemainingDecayDelayTicks"),
                    tag.getLong("RemainingStunnedTicks"),
                    tag.getLong("RemainingImmunityTicks"),
                    tag.getBoolean("PendingStun"),
                    tag.getBoolean("RapidLimited"), Math.min(tag.getDouble("RapidBudget"),capacity*stagger.rapidFraction()), tag.getDouble("RecentRawRate"),
                    tag.getInt("MilestoneTier"), tag.getInt("MilestoneElapsedTicks")
            );
            return StaggerTracker.restore(state, level().getGameTime());
        } catch (IllegalArgumentException exception) {
            return createStaggerTracker(phaseHealthPool.currentMaximum());
        }
    }

    private static CompoundTag writeDialogueState(
            MaleniaDialogueController.PersistentState state
    ) {
        CompoundTag tag = new CompoundTag();
        ListTag participants = new ListTag();
        for (UUID participantId : state.participants()) {
            CompoundTag participant = new CompoundTag();
            participant.putUUID("Id", participantId);
            participants.add(participant);
        }
        tag.put("Participants", participants);
        tag.putIntArray(
                "HandledEventIds",
                state.handledEvents().stream().mapToInt(DialogueEvent::id).toArray()
        );

        ListTag scheduledEvents = new ListTag();
        state.scheduledEvents().forEach((event, dueGameTick) -> {
            CompoundTag scheduledEvent = new CompoundTag();
            scheduledEvent.putInt("EventId", event.id());
            scheduledEvent.putLong("DueGameTick", dueGameTick);
            scheduledEvents.add(scheduledEvent);
        });
        tag.put("ScheduledEvents", scheduledEvents);

        ListTag queuedLines = new ListTag();
        for (MaleniaDialogueController.QueuedLine queuedLine : state.queuedLines()) {
            CompoundTag queuedLineTag = new CompoundTag();
            queuedLineTag.putInt("EventId", queuedLine.event().id());
            queuedLineTag.putLong("Sequence", queuedLine.sequence());
            queuedLines.add(queuedLineTag);
        }
        tag.put("QueuedLines", queuedLines);
        state.activeLine().ifPresent(activeLine -> {
            CompoundTag activeLineTag = new CompoundTag();
            activeLineTag.putInt("EventId", activeLine.event().id());
            activeLineTag.putLong("StartGameTick", activeLine.startGameTick());
            tag.put("ActiveLine", activeLineTag);
        });
        tag.putLong("NextSequence", state.nextSequence());
        return tag;
    }

    private MaleniaDialogueController readDialogueController(CompoundTag parent) {
        if (!parent.contains(DIALOGUE_STATE_TAG, Tag.TAG_COMPOUND)) {
            return new MaleniaDialogueController(combatSnapshot.dialogue());
        }
        try {
            CompoundTag tag = parent.getCompound(DIALOGUE_STATE_TAG);
            Set<UUID> participants = new LinkedHashSet<>();
            ListTag participantTags = tag.getList("Participants", Tag.TAG_COMPOUND);
            for (int index = 0; index < participantTags.size(); index++) {
                CompoundTag participantTag = participantTags.getCompound(index);
                if (participantTag.contains("Id", Tag.TAG_INT_ARRAY)) {
                    participants.add(participantTag.getUUID("Id"));
                }
            }

            Set<DialogueEvent> handledEvents = EnumSet.noneOf(DialogueEvent.class);
            for (int eventId : tag.getIntArray("HandledEventIds")) {
                handledEvents.add(DialogueEvent.fromId(eventId).orElseThrow());
            }

            Map<DialogueEvent, Long> scheduledEvents = new EnumMap<>(DialogueEvent.class);
            ListTag scheduledEventTags = tag.getList("ScheduledEvents", Tag.TAG_COMPOUND);
            for (int index = 0; index < scheduledEventTags.size(); index++) {
                CompoundTag scheduledEventTag = scheduledEventTags.getCompound(index);
                DialogueEvent event = DialogueEvent.fromId(
                        scheduledEventTag.getInt("EventId")
                ).orElseThrow();
                scheduledEvents.put(event, scheduledEventTag.getLong("DueGameTick"));
            }

            List<MaleniaDialogueController.QueuedLine> queuedLines = new ArrayList<>();
            ListTag queuedLineTags = tag.getList("QueuedLines", Tag.TAG_COMPOUND);
            for (int index = 0; index < queuedLineTags.size(); index++) {
                CompoundTag queuedLineTag = queuedLineTags.getCompound(index);
                queuedLines.add(new MaleniaDialogueController.QueuedLine(
                        DialogueEvent.fromId(queuedLineTag.getInt("EventId")).orElseThrow(),
                        queuedLineTag.getLong("Sequence")
                ));
            }

            Optional<MaleniaDialogueController.ActiveLine> activeLine = Optional.empty();
            if (tag.contains("ActiveLine", Tag.TAG_COMPOUND)) {
                CompoundTag activeLineTag = tag.getCompound("ActiveLine");
                activeLine = Optional.of(new MaleniaDialogueController.ActiveLine(
                        DialogueEvent.fromId(activeLineTag.getInt("EventId")).orElseThrow(),
                        activeLineTag.getLong("StartGameTick")
                ));
            }
            MaleniaDialogueController.PersistentState state =
                    new MaleniaDialogueController.PersistentState(
                            participants,
                            handledEvents,
                            scheduledEvents,
                            queuedLines,
                            activeLine,
                            Math.max(0L, tag.getLong("NextSequence"))
                    );
            return MaleniaDialogueController.restore(combatSnapshot.dialogue(), state);
        } catch (RuntimeException exception) {
            return new MaleniaDialogueController(combatSnapshot.dialogue());
        }
    }

    private static CompoundTag writeCooldowns(MaleniaCooldownSnapshot snapshot) {
        CompoundTag tag = new CompoundTag();
        CompoundTag actions = new CompoundTag();
        snapshot.actionRemainingTicks().forEach(
                (actionId, remaining) -> actions.putInt(actionId.serializedName(), remaining)
        );
        tag.put("Actions", actions);
        tag.putInt("HighThreatRemainingTicks", snapshot.highThreatRemainingTicks());
        CompoundTag phaseGates = new CompoundTag();
        snapshot.waterfowlPhaseGateRemainingTicks().forEach(
                (phase, remaining) -> phaseGates.putInt(phase.serializedName(), remaining)
        );
        tag.put("WaterfowlPhaseGates", phaseGates);
        snapshot.phaseTwoOpeningRemainingTicks().ifPresent(
                remaining -> tag.putInt("PhaseTwoOpeningRemainingTicks", remaining)
        );
        tag.putBoolean("PhaseOneWaterfowlStarted", snapshot.phaseOneWaterfowlStarted());
        return tag;
    }

    private MaleniaCooldowns readCooldowns(
            CompoundTag parent,
            MaleniaActionCatalog catalog
    ) {
        if (!parent.contains(COOLDOWNS_TAG, Tag.TAG_COMPOUND)) {
            return new MaleniaCooldowns(catalog, combatSnapshot.selector());
        }
        try {
            CompoundTag tag = parent.getCompound(COOLDOWNS_TAG);
            CompoundTag actionsTag = tag.getCompound("Actions");
            EnumMap<MaleniaActionId, Integer> actions = new EnumMap<>(MaleniaActionId.class);
            for (MaleniaActionId actionId : MaleniaActionId.values()) {
                if (actionsTag.contains(actionId.serializedName())) {
                    actions.put(actionId, actionsTag.getInt(actionId.serializedName()));
                }
            }
            CompoundTag phaseGatesTag = tag.getCompound("WaterfowlPhaseGates");
            EnumMap<MaleniaPhase, Integer> phaseGates = new EnumMap<>(MaleniaPhase.class);
            for (MaleniaPhase phase : MaleniaPhase.values()) {
                if (phaseGatesTag.contains(phase.serializedName())) {
                    phaseGates.put(phase, phaseGatesTag.getInt(phase.serializedName()));
                }
            }
            OptionalInt openingRemaining = tag.contains("PhaseTwoOpeningRemainingTicks")
                    ? OptionalInt.of(tag.getInt("PhaseTwoOpeningRemainingTicks"))
                    : OptionalInt.empty();
            MaleniaCooldownSnapshot snapshot = new MaleniaCooldownSnapshot(
                    actions,
                    tag.getInt("HighThreatRemainingTicks"),
                    phaseGates,
                    openingRemaining,
                    tag.getBoolean("PhaseOneWaterfowlStarted")
            );
            return MaleniaCooldowns.restore(
                    catalog,
                    combatSnapshot.selector(),
                    snapshot,
                    level().getGameTime()
            );
        } catch (IllegalArgumentException exception) {
            return new MaleniaCooldowns(catalog, combatSnapshot.selector());
        }
    }

    private static Optional<MaleniaActionId> readSavedActionId(CompoundTag tag) {
        if (!tag.contains(ACTIVE_ACTION_ID_TAG, Tag.TAG_STRING)) {
            return Optional.empty();
        }
        String serializedName = tag.getString(ACTIVE_ACTION_ID_TAG);
        for (MaleniaActionId actionId : MaleniaActionId.values()) {
            if (actionId.serializedName().equals(serializedName)) {
                return Optional.of(actionId);
            }
        }
        return Optional.empty();
    }

    private record GuardState(boolean blocking, int ticks, long raisedGameTime) {
    }

    private record HealingHitGroup(long actionSequence, String hitIdSuffix) {
    }

    private record StaggerSourceKey(UUID attackerId, String damageType) {
    }

    private record DamageEvent(long gameTick, double amount) {
    }

    private record InterruptEvent(long gameTick, UUID playerId) {
    }
}
