package com.tonywww.elder_bosses.boss.malenia.server;

import com.tonywww.elder_bosses.boss.malenia.source.MaleniaGrounding;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSpatial;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceApproach;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceCollision;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaPhase;
import com.tonywww.elder_bosses.boss.malenia.execution.MaleniaServerIntent;
import com.tonywww.elder_bosses.boss.malenia.execution.MaleniaServerIntent.HitSpec;
import com.tonywww.elder_bosses.boss.malenia.runtime.MaleniaActionSnapshot;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourcePose;
import com.tonywww.elder_bosses.combat.damage.DamageChannel;
import com.tonywww.elder_bosses.combat.damage.ModDamageSources;
import com.tonywww.elder_bosses.combat.geometry.Annulus;
import com.tonywww.elder_bosses.combat.geometry.Capsule;
import com.tonywww.elder_bosses.combat.geometry.Circle;
import com.tonywww.elder_bosses.combat.geometry.HorizontalShape;
import com.tonywww.elder_bosses.combat.geometry.Sector;
import com.tonywww.elder_bosses.combat.geometry.Vec2;
import com.tonywww.elder_bosses.combat.hit.HitId;
import com.tonywww.elder_bosses.combat.hit.HitRegistry;
import com.tonywww.elder_bosses.combat.hit.PerTargetHitCounter;
import com.tonywww.elder_bosses.combat.hit.ShieldBlockProbe;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class MaleniaIntentExecutor {
    private static final Set<UUID> HELD_ENTITIES=new HashSet<>();
    public void configure(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot skills,
                          com.tonywww.elder_bosses.boss.malenia.config.MaleniaCombatConfigSnapshot combat,
                          MaleniaPhase phase) {
        configure(new GeometryDefaults(skills.singleSlash().arcDegrees(),skills.thrust().width()),combat.performance().maxRotZones());
        var grab = skills.grabImpale();
        double grabRot = phase.scaleRotBuildup(skills.phaseTwoRot().basicBuildup(MaleniaActionId.GRAB_IMPALE));
        if (grabImpaleHit != null) grabImpaleHit = new HitSpec(grabImpaleHit.hitIdSuffix(),grab.impaleDamage(),grabImpaleHit.channel(),
                grabRot,grab.healProfile(),false,grabImpaleHit.maxHitsPerTarget());
        if (grabThrowHit != null) grabThrowHit = new HitSpec(grabThrowHit.hitIdSuffix(),grab.throwDamage(),grabThrowHit.channel(),
                grabRot,grab.healProfile(),false,grabThrowHit.maxHitsPerTarget());
        var aeonia = skills.scarletAeonia();
        double baseRadius = MaleniaSpatial.SCALE*skills.tuning(MaleniaActionId.SCARLET_AEONIA).rangeMultiplier()*aeonia.radius();
        activeRotZones.replaceAll((key,zone) -> {
            double radius=baseRadius*MaleniaSpatial.skillRangeMultiplier(zone.openingAeonia());
            var circle = new Circle(zone.center().x,zone.center().z,radius);
            var hit = new HitSpec(zone.hit().hitIdSuffix(),aeonia.zoneDamage(),zone.hit().channel(),aeonia.zoneRotBuildup(),
                    aeonia.healProfile(),false,zone.hit().maxHitsPerTarget());
            return new ActiveRotZone(zone.zoneId(),zone.actionSequence(),zone.actionTick(),zone.startedGameTick(),
                    aeonia.zoneDurationTicks(),aeonia.zoneIntervalTicks(),hit,zone.center(),radius,
                    new StrikeVolume(circle,zone.volume().minY(),zone.volume().maxY()),zone.openingAeonia());
        });
    }

    public void configure(GeometryDefaults geometry, int maximumRotZones) {
        geometryDefaults = Objects.requireNonNull(geometry); maxRotZones = maximumRotZones;
    }

    public static boolean held(LivingEntity entity) {return HELD_ENTITIES.contains(entity.getUUID());}
    public int grabbedEntityId() {return grabbedPlayer==null?-1:grabbedPlayer.getId();}
    private static final double POSITION_EPSILON_SQUARED = 1.0E-6;
    private static final double GRAB_ANCHOR_MARGIN = 1.0 / 16.0;
    private static final double MAX_HORIZONTAL_TRAVEL_PER_TICK = 3.6;
    private static final double LOCKED_POINT_ARRIVAL_MARGIN = 0.5;
    private static final double ENTITY_COLLISION_MARGIN = 0.05;
    // Matches the documented 3-block underfoot rot-pool radius; no config field exists.
    private static final double SCARLET_PHANTOM_SPAWN_RADIUS = 3.0;
    private static final double HALF_CIRCLE_RADIANS = Math.PI;

    private GeometryDefaults geometryDefaults;
    private final InstantGuardHandler instantGuardHandler;
    private final BlockedHitHandler blockedHitHandler;
    private int maxRotZones;
    private final HitRegistry hitRegistry = new HitRegistry();
    private final PerTargetHitCounter hitCounter = new PerTargetHitCounter();
    private final Map<String, Vec3> lockedPoints = new HashMap<>();
    private final Map<String, Integer> groupIndices = new HashMap<>();
    private final Map<String, Integer> occurrenceIndices = new HashMap<>();
    private final Map<String, ActiveRotZone> activeRotZones = new LinkedHashMap<>();
    private final Map<MaleniaServerIntent, Double> movementTravel = new IdentityHashMap<>();
    private final Map<MaleniaServerIntent.MoveToward, MoveTowardProgress> moveTowardProgress =
            new IdentityHashMap<>();
    private final Set<ShieldDamageKey> appliedWaterfowlShieldDamage = new HashSet<>();

    private long activeActionSequence = -1L;
    private MaleniaActionId activeActionId;
    private long lastProcessedSequence = -1L;
    private long lastProcessedGameTick = Long.MIN_VALUE;
    private Vec2 lockedFacing;
    private Vec2 tickMovementStart;
    private Vec2 tickMovementEnd;
    private boolean movementRecorded;
    private double horizontalTravelThisTick;
    private boolean verticalControlActive;
    private UUID grabbedPlayerId;
    private LivingEntity grabbedPlayer;
    private boolean grabbedHadNoGravity;
    private long grabbedAt;
    private double grabLeashDistance;
    private HitSpec grabImpaleHit;
    private HitSpec grabThrowHit;
    private long grabImpaleGameTick = Long.MIN_VALUE;
    private long grabThrowGameTick = Long.MIN_VALUE;
    private Vec3 actionStartPosition;
    private double actionStartY = Double.NaN;
    private LivingEntity gravityControlledBoss;
    private Vec3 sourceTickStart;
    private Vec3 sourceTickEnd;
    private Vec3 sourceMasterOffset=Vec3.ZERO;
    private Vec3 sourceMasterEntryGap=Vec3.ZERO;
    private double sourceFloorY=Double.NaN;
    private double sourceLandingStartFloorY=Double.NaN;
    private long sourceLandingStartMicros;
    private double sourceExtractedY;
    private List<MaleniaSourceApproach.Window> sourceApproachWindows=List.of();
    private int sourceApproachIndex=-1;
    private MaleniaSourceApproach sourceApproach;
    private MaleniaSourceApproach.AerialLock sourceAerialLock;
    private List<Long> sourceRushStarts=List.of();
    private int sourceRushIndex=-1;
    private MaleniaSourceApproach.RushLimit sourceRushLimit;
    private double sourcePathScale=1;
    private double sourceRangeMultiplier=MaleniaSpatial.SCALE;
    private long sourceTickFromMicros;
    private long sourceTickToMicros;
    private float sourceYawStart;
    private float sourceYawEnd;
    private int sourceClip = -1;
    private long sourceMicros;
    private int capturedActionTick = -1;
    private double sourceRate = 20;
    private float capturedYaw,capturedPitch;

    public int sourceCaptureTick() { return capturedActionTick; }

    public MaleniaIntentExecutor(GeometryDefaults geometryDefaults) {
        this(geometryDefaults, InstantGuardHandler.NONE, BlockedHitHandler.NONE, Integer.MAX_VALUE);
    }

    public MaleniaIntentExecutor(
            GeometryDefaults geometryDefaults,
            InstantGuardHandler instantGuardHandler
    ) {
        this(geometryDefaults, instantGuardHandler, BlockedHitHandler.NONE, Integer.MAX_VALUE);
    }

    public MaleniaIntentExecutor(
            GeometryDefaults geometryDefaults,
            InstantGuardHandler instantGuardHandler,
            int maxRotZones
    ) {
        this(geometryDefaults, instantGuardHandler, BlockedHitHandler.NONE, maxRotZones);
    }

    public MaleniaIntentExecutor(
            GeometryDefaults geometryDefaults,
            InstantGuardHandler instantGuardHandler,
            BlockedHitHandler blockedHitHandler,
            int maxRotZones
    ) {
        this.geometryDefaults = Objects.requireNonNull(geometryDefaults, "geometryDefaults");
        this.instantGuardHandler = Objects.requireNonNull(instantGuardHandler, "instantGuardHandler");
        this.blockedHitHandler = Objects.requireNonNull(blockedHitHandler, "blockedHitHandler");
        if (maxRotZones < 0) {
            throw new IllegalArgumentException("maxRotZones must be non-negative");
        }
        this.maxRotZones = maxRotZones;
    }

    public List<HitOutcome> tick(
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            List<? extends MaleniaServerIntent> intents
    ) {
        Objects.requireNonNull(boss, "boss");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(intents, "intents");
        ServerLevel level = requireServerLevel(boss);
        prepareAction(boss, snapshot);
        long gameTick = level.getGameTime();
        if (lastProcessedSequence == snapshot.sequence()
            && lastProcessedGameTick == gameTick) {
            return List.of();
        }
        lastProcessedSequence = snapshot.sequence();
        lastProcessedGameTick = gameTick;

        List<HitOutcome> outcomes = new ArrayList<>();
        boss.setDeltaMovement(0, boss.getDeltaMovement().y, 0);
        releaseVerticalControl(boss);
        maintainGrab(level, boss);
        resolveGrabFollowUps(level, boss, snapshot, outcomes);
        resetMovementTrace(boss);
        for (MaleniaServerIntent intent : intents) {
            handleIntent(
                    level,
                    boss,
                    snapshot,
                    Objects.requireNonNull(intent, "intent"),
                    outcomes
            );
        }
        tickRotZones(level, boss, outcomes);
        applyLockedFacing(boss);
        return List.copyOf(outcomes);
    }

    public List<HitOutcome> tickPersistentEffects(LivingEntity boss) {
        Objects.requireNonNull(boss, "boss");
        ServerLevel level = requireServerLevel(boss);
        List<HitOutcome> outcomes = new ArrayList<>();
        releaseVerticalControl(boss);
        resetMovementTrace(boss);
        tickRotZones(level, boss, outcomes);
        return List.copyOf(outcomes);
    }

    public Optional<Vec2> lockedFacing() {
        return Optional.ofNullable(lockedFacing);
    }

    public Map<String, Vec3> lockedPoints() {
        return Map.copyOf(lockedPoints);
    }

    /** Remaining native advance along the current blade axis, clipped at the locked rush limit. */
    public Optional<Vec3> thrustPreview(Vec3 origin, MaleniaServerIntent.SourceFrame frame) {
        if (activeActionId != MaleniaActionId.THRUST || frame.clip() != sourceClip) return Optional.empty();
        var clip = MaleniaSourceBank.instance().clip(sourceClip);
        double until = clip.events().stream().filter(e -> e.type() == 1 && e.attack() != null)
                .mapToDouble(MaleniaSourceBank.Event::end).max().orElse(0);
        long end = Math.round(until * 1_000_000);
        if (end <= sourceMicros) return Optional.empty();
        double advance = (clip.motion().sample(sourceMicros).z() - clip.motion().sample(end).z()) * frame.rangeMultiplier();
        if (sourceRushLimit != null) advance = Math.min(advance, sourceRushLimit.remaining(origin));
        if (advance <= 0) return Optional.empty();
        double yaw = Math.toRadians(sourceYawEnd);
        return Optional.of(origin.add(-Math.sin(yaw) * advance, 0, Math.cos(yaw) * advance));
    }

    public Optional<MovementTrace> movementTrace() {
        if (!movementRecorded || tickMovementStart == null || tickMovementEnd == null) {
            return Optional.empty();
        }
        return Optional.of(new MovementTrace(tickMovementStart, tickMovementEnd));
    }

    public List<PersistentZoneSnapshot> persistentZones() {
        return activeRotZones.values().stream()
                .map(zone -> new PersistentZoneSnapshot(
                        zone.zoneId(),
                        zone.center(),
                        zone.radius(),
                        zone.startedGameTick(),
                        Math.addExact(zone.startedGameTick(), zone.durationTicks()),
                        zone.hit().channel()
                ))
                .toList();
    }

    public Optional<UUID> grabbedPlayerId() {
        return Optional.ofNullable(grabbedPlayerId);
    }

    public int activeRotZoneCount() {
        return activeRotZones.size();
    }

    public void releaseGrabbedPlayer() {
        releaseGrab();
    }

    public void clearActionTransients() {
        clearActionState();
        activeActionSequence = -1L;
        activeActionId = null;
        lastProcessedSequence = -1L;
        lastProcessedGameTick = Long.MIN_VALUE;
    }

    public void clear() {
        clearActionTransients();
        activeRotZones.clear();
    }

    private void prepareAction(LivingEntity boss, MaleniaActionSnapshot snapshot) {
        if (activeActionSequence == snapshot.sequence() && activeActionId == snapshot.actionId()) {
            return;
        }
        clearActionState();
        activeActionSequence = snapshot.sequence();
        activeActionId = snapshot.actionId();
        actionStartPosition = boss.position();
        actionStartY = boss.getBoundingBox().minY;
    }

    private void clearActionState() {
        releaseGravityControl();
        hitRegistry.clear();
        if (activeActionSequence >= 0L) {
            hitCounter.clearAction(activeActionSequence);
        }
        lockedPoints.clear();
        groupIndices.clear();
        occurrenceIndices.clear();
        movementTravel.clear();
        moveTowardProgress.clear();
        appliedWaterfowlShieldDamage.clear();
        lockedFacing = null;
        tickMovementStart = null;
        tickMovementEnd = null;
        movementRecorded = false;
        horizontalTravelThisTick = 0.0;
        actionStartPosition = null;
        actionStartY = Double.NaN;
        sourceClip = -1;
        capturedActionTick = -1;
        sourceTickStart = sourceTickEnd = null;
        sourceMasterOffset=sourceMasterEntryGap=Vec3.ZERO;
        sourceFloorY=sourceLandingStartFloorY=Double.NaN;sourceExtractedY=0;
        sourceLandingStartMicros=0;
        sourceApproachWindows=List.of();sourceApproachIndex=-1;sourceApproach=null;
        sourceAerialLock=null;
        sourceRushStarts=List.of();sourceRushIndex=-1;sourceRushLimit=null;
        sourcePathScale=1;
        sourceRangeMultiplier=MaleniaSpatial.SCALE;
        releaseGrab();
    }

    private void releaseGravityControl() {
        if (gravityControlledBoss == null) {
            verticalControlActive = false;
            return;
        }
        gravityControlledBoss.setNoGravity(false);
        gravityControlledBoss = null;
        verticalControlActive = false;
    }

    private void handleIntent(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent intent,
            List<HitOutcome> outcomes
    ) {
        if (intent instanceof MaleniaServerIntent.SourceFrame frame) {
            sourceFrame(level, boss, snapshot, frame);
        } else if (intent instanceof MaleniaServerIntent.SourceHit hit) {
            outcomes.addAll(sourceHit(level, boss, snapshot, hit));
        } else if (intent instanceof MaleniaServerIntent.PlaySound sound) {
            if (capturedActionTick < 0) playActionSound(boss,sound);
        } else if (intent instanceof MaleniaServerIntent.LockFacing) {
            lockFacing(level, boss, snapshot);
        } else if (intent instanceof MaleniaServerIntent.LockPoint lockPoint) {
            lockPoint(level, boss, snapshot, lockPoint);
        } else if (intent instanceof MaleniaServerIntent.LockPhantom lockPhantom) {
            lockPhantom(level, boss, snapshot, lockPhantom);
        } else if (intent instanceof MaleniaServerIntent.MoveToward moveToward) {
            moveToward(boss, moveToward);
        } else if (intent instanceof MaleniaServerIntent.MoveVertical moveVertical) {
            moveVertical(boss, moveVertical);
        } else if (intent instanceof MaleniaServerIntent.HoldVertical) {
            holdVertical(boss);
        } else if (intent instanceof MaleniaServerIntent.MoveAway moveAway) {
            moveAway(level, boss, snapshot, moveAway);
        } else if (intent instanceof MaleniaServerIntent.HitSector hitSector) {
            outcomes.addAll(hitSector(level, boss, snapshot, hitSector));
        } else if (intent instanceof MaleniaServerIntent.HitCapsule hitCapsule) {
            outcomes.addAll(hitCapsule(level, boss, snapshot, hitCapsule));
        } else if (intent instanceof MaleniaServerIntent.HitCircle hitCircle) {
            outcomes.addAll(hitCircle(level, boss, snapshot, hitCircle));
        } else if (intent instanceof MaleniaServerIntent.HitAnnulus hitAnnulus) {
            outcomes.addAll(hitAnnulus(level, boss, snapshot, hitAnnulus));
        } else if (intent instanceof MaleniaServerIntent.RotZone rotZone) {
            createRotZone(boss, snapshot, rotZone);
        } else if (intent instanceof MaleniaServerIntent.IndicatorOnlyZone) {
            return;
        } else if (intent instanceof MaleniaServerIntent.Grab grab) {
            grab(level, boss, snapshot, grab, outcomes);
        } else if (intent instanceof MaleniaServerIntent.HitGrabbed hitGrabbed) {
            hitGrabbed(level, boss, snapshot, hitGrabbed.hit()).ifPresent(outcomes::add);
        } else if (intent instanceof MaleniaServerIntent.Release) {
            releaseGrab();
        } else if (intent instanceof MaleniaServerIntent.WaterfowlBurst waterfowlBurst) {
            outcomes.addAll(hitWaterfowlBurst(level, boss, snapshot, waterfowlBurst));
        } else if (intent instanceof MaleniaServerIntent.PhantomStrike phantomStrike) {
            outcomes.addAll(hitPhantomStrike(level, boss, snapshot, phantomStrike));
        }
    }

    private void sourceFrame(ServerLevel level, LivingEntity boss, MaleniaActionSnapshot snapshot,
                             MaleniaServerIntent.SourceFrame frame) {
        sourceRangeMultiplier=frame.contactRangeMultiplier();
        var bank = MaleniaSourceBank.instance();
        sourceRate = boss instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity malenia
                ? malenia.sourceTicksPerSecond() : 20;
        int clip = capturedActionTick >= 0 ? 4100 : frame.clip();
        long from = capturedActionTick >= 0
                ? Math.max(0, Math.round((snapshot.actionTick()-capturedActionTick-1)/sourceRate*1_000_000)) : frame.fromMicros();
        long to = capturedActionTick >= 0
                ? Math.max(0, Math.round((snapshot.actionTick()-capturedActionTick)/sourceRate*1_000_000)) : frame.toMicros();
        sourceTickStart = boss.position(); sourceYawStart = boss.getYRot();
        LivingEntity target = resolveTarget(level, boss, snapshot);
        var nativeClip=bank.clip(clip);
        if(sourceClip!=clip) {
            sourceApproachWindows=MaleniaSourceApproach.windows(activeActionId,nativeClip);
            sourceApproachIndex=-1;sourceApproach=null;
            sourceAerialLock=activeActionId==MaleniaActionId.FLYING_SLASH && !sourceApproachWindows.isEmpty()
                    ? new MaleniaSourceApproach.AerialLock(sourceApproachWindows.get(0),boss.position()) : null;
            sourceRushStarts=MaleniaSourceApproach.rushStarts(activeActionId,nativeClip);
            sourceRushIndex=-1;sourceRushLimit=null;
            sourcePathScale=activeActionId==MaleniaActionId.RETREAT_SLASH
                    ? Math.min(1,3*MaleniaSpatial.SCALE/Math.max(1e-6,nativeClip.motion().horizontalLength()*frame.rangeMultiplier())):1;
        }
        if(sourceAerialLock!=null) {
            sourceAerialLock.update(to,target==null?null:target.position());
            if(sourceAerialLock.committed())lockedPoints.put("source_aerial_target_"+clip,sourceAerialLock.point());
        }
        int rushIndex=-1;
        for(int i=0;i<sourceRushStarts.size();i++)
            if(to>sourceRushStarts.get(i))rushIndex=i;
        if(rushIndex!=sourceRushIndex) {
            sourceRushIndex=rushIndex;
            sourceRushLimit=null;
        }
        Vec3 rushTarget=sourceAerialLock!=null && rushIndex==0?sourceAerialLock.point():target==null?null:target.position();
        if(rushIndex>=0 && sourceRushLimit==null && rushTarget!=null && capturedActionTick<0)
            sourceRushLimit=new MaleniaSourceApproach.RushLimit(boss.position(),rushTarget,boss.getYRot());
        int approachIndex=-1;
        for(int i=0;i<sourceApproachWindows.size();i++)
            if(sourceApproachWindows.get(i).overlaps(from,to)) {approachIndex=i;break;}
        if(approachIndex!=sourceApproachIndex) {
            sourceApproachIndex=approachIndex;
            Vec3 approachTarget=sourceAerialLock!=null?sourceAerialLock.point():target==null?null:target.position();
            if(approachIndex<0 || approachTarget==null)sourceApproach=null;
            else {
                var window=sourceApproachWindows.get(approachIndex);
                var origin=sourceTickStart.subtract(sourceMasterOffset);
                sourceApproach=activeActionId==MaleniaActionId.WATERFOWL_DANCE
                        ? MaleniaSourceApproach.waterfowl(window,nativeClip.motion(),origin,approachTarget,
                                frame.rangeMultiplier(),boss.getYRot())
                        : new MaleniaSourceApproach(window,nativeClip.motion(),origin,approachTarget,
                                frame.rangeMultiplier(),sourceAerialLock!=null?0:(boss.getBbWidth()+target.getBbWidth())*.5+.2);
            }
            if(sourceApproach!=null)lockedPoints.put("source_approach_"+clip+"_"+approachIndex,
                    sourceApproach.destination());
        }
        Vec3 aeoniaLock=activeActionId==MaleniaActionId.SCARLET_AEONIA?lockedPoints.get("aeonia_impact"):null;
        if(aeoniaLock!=null)sourceApproach=null;
        if (sourceClip < 0 && target != null && capturedActionTick < 0) lockFacing(level, boss, snapshot);
        if(sourceApproach!=null) {
            // The lock survives passing/overlapping the player. Waterfowl may
            // choose a new destination for its next native rush, never mid-rush.
            float yaw=activeActionId==MaleniaActionId.WATERFOWL_DANCE
                    ? net.minecraft.util.Mth.approachDegrees(boss.getYRot(),sourceApproach.yaw(boss.getYRot()),
                            (float)Math.min(30,frame.turnDegreesPerSecond()*(to-from)/1_000_000.0))
                    : sourceApproach.yaw(boss.getYRot());
            double angle=Math.toRadians(yaw);lockedFacing=new Vec2(-Math.sin(angle),Math.cos(angle));
        } else if(sourceAerialLock!=null && !sourceAerialLock.committed() && capturedActionTick<0) {
            float yaw=MaleniaSpatial.trackingYaw(boss.position(),sourceAerialLock.point(),boss.getYRot(),
                    (float)(Math.max(540,frame.turnDegreesPerSecond())*(to-from)/1_000_000.0),
                    (boss.getBbWidth()+(target==null?0:target.getBbWidth()))*.5);
            double radians=Math.toRadians(yaw);lockedFacing=new Vec2(-Math.sin(radians),Math.cos(radians));
        } else if (target != null && frame.turnDegreesPerSecond() > 0 && capturedActionTick < 0) {
            float yaw = MaleniaSpatial.trackingYaw(boss.position(),aeoniaLock==null?target.position():aeoniaLock,boss.getYRot(),
                    (float)(frame.turnDegreesPerSecond()*(to-from)/1_000_000.0),
                    (boss.getBbWidth()+target.getBbWidth())*.5);
            double radians = Math.toRadians(yaw); lockedFacing = new Vec2(-Math.sin(radians), Math.cos(radians));
        }
        applyLockedFacing(boss); sourceYawEnd = boss.getYRot();
        var motion = bank.clip(clip).motion();
        double yawFrom=sourceYawEnd;
        double baseYaw=yawFrom-motion.yawDeltaDegrees(from);
        double yawTo=yawFrom+motion.yawDeltaDegrees(to)-motion.yawDeltaDegrees(from);
        double radians=Math.toRadians(yawTo);lockedFacing=new Vec2(-Math.sin(radians),Math.cos(radians));
        applyLockedFacing(boss);sourceYawEnd=boss.getYRot();
        var first = motion.displacement(from, baseYaw); var next = motion.displacement(to, baseYaw);
        var pose = bank.pose(clip);
        var b = pose.masterTranslationDelta(to);
        var zero=bank.pose(20).masterTranslationDelta(0);
        if(sourceClip!=clip) {
            var initial=pose.masterTranslationDelta(0);
            sourceMasterEntryGap=localToWorld(new MaleniaSourcePose.Point(initial.x()-zero.x(),initial.y()-zero.y(),initial.z()-zero.z()),Vec3.ZERO,yawFrom)
                    .scale(MaleniaSpatial.SCALE)
                    .subtract(sourceMasterOffset);
            if(sourceMasterEntryGap.lengthSqr()<.25)sourceMasterEntryGap=Vec3.ZERO;
        }
        // Original follow-up/spawn clips can begin in mid-air. Inherit the
        // previous clip's actor height; fill missing context over 0.3 source seconds.
        // Every clip uses the SAME rest basis, never its own first-frame height.
        Vec3 desiredMaster=localToWorld(new MaleniaSourcePose.Point(b.x()-zero.x(),b.y()-zero.y(),b.z()-zero.z()),Vec3.ZERO,sourceYawEnd)
                .scale(MaleniaSpatial.SCALE)
                .subtract(sourceMasterEntryGap.scale(Math.max(0,1-to/300_000.0)));
        Vec3 body=desiredMaster.subtract(sourceMasterOffset);
        sourceMasterOffset=desiredMaster;
        Vec3 delta = new Vec3((next.x()-first.x())*frame.rangeMultiplier()*sourcePathScale,(next.y()-first.y())*MaleniaSpatial.SCALE,
                (next.z()-first.z())*frame.rangeMultiplier()*sourcePathScale).add(body);
        sourceExtractedY+=(next.y()-first.y())*MaleniaSpatial.SCALE;
        if(sourceApproach!=null) {
            Vec3 goal=sourceApproach.position(to).add(desiredMaster);
            delta=new Vec3(goal.x-boss.getX(),delta.y,goal.z-boss.getZ());
        } else if(activeActionId==MaleniaActionId.WATERFOWL_DANCE)delta=new Vec3(body.x,delta.y,body.z);
        double impact=activeActionId==MaleniaActionId.SCARLET_AEONIA?bank.clip(clip).events().stream()
                .filter(e->e.type()==1).mapToDouble(MaleniaSourceBank.Event::start).min().orElse(0):0;
        if (activeActionId == MaleniaActionId.SCARLET_AEONIA && lockedPoints.containsKey("aeonia_impact")) {
            double remaining = Math.max(1, boss instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity malenia
                    ? malenia.sourceRemainingTicks(from/1_000_000.0,impact) : (impact-from/1_000_000.0)*sourceRate);
            Vec3 targetPoint = lockedPoints.get("aeonia_impact");
            Vec3 offset = targetPoint.subtract(boss.position());
            // After reaching the telegraphed point, retain it through bloom and
            // recovery instead of applying further source horizontal drift.
            delta = new Vec3(offset.x/remaining, delta.y, offset.z/remaining);
        }
        if(sourceRushLimit!=null && capturedActionTick<0)delta=sourceRushLimit.limit(boss.position(),delta);
        if (boss instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity malenia && malenia.arenaBinding().isPresent()) {
            Vec3 bounded = malenia.arenaHorizontalPoint(boss.position().add(delta));
            delta = new Vec3(bounded.x-boss.getX(),delta.y,bounded.z-boss.getZ());
        }
        if(!Double.isFinite(sourceFloorY)) sourceFloorY=MaleniaGrounding
                .surface(boss,boss.position(),boss.getY()).map(Vec3::y).orElse(boss.getY());
        if(activeActionId==MaleniaActionId.SCARLET_AEONIA && Double.isFinite(sourceLandingStartFloorY)
                && lockedPoints.containsKey("aeonia_impact")) {
            double landing=nativeClip.events().stream().filter(e->e.type()==1 && e.start()==impact)
                    .mapToDouble(MaleniaSourceBank.Event::end).max().orElse(impact);
            sourceFloorY=MaleniaGrounding.landingFloor(sourceLandingStartFloorY,lockedPoints.get("aeonia_impact").y,
                    to,sourceLandingStartMicros,Math.round(landing*1_000_000));
        }
        boolean airborne=desiredMaster.y+sourceExtractedY>.05;
        Vec3 destination=boss.position().add(delta.x,0,delta.z);
        // Flights keep their takeoff datum; aeonia's final dive alone blends
        // toward its fixed ground lock, never a player's changing altitude.
        Optional<Vec3> floor=airborne?Optional.empty():
                (activeActionId==MaleniaActionId.SCARLET_AEONIA?groundImpactPoint(boss,destination):
                boss instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity malenia && malenia.arenaBinding().isPresent()
                ? Optional.of(malenia.arenaSurfacePoint(destination,boss.getY()))
                : MaleniaGrounding.surface(boss,destination,boss.getY()));
        if(floor.isPresent()) {
            sourceFloorY=MaleniaGrounding.followFloor(sourceFloorY,floor.get().y,false);
        }
        if(airborne || floor.isPresent()) {
            delta=new Vec3(delta.x,sourceFloorY+Math.max(0,desiredMaster.y+sourceExtractedY)-boss.getY(),delta.z);
            holdVertical(boss);
        } else if(!airborne) releaseGravityControl();
        if (Math.abs(delta.y) > 1e-5 || sourceMasterOffset.y>.05 || activeActionId == MaleniaActionId.SCARLET_AEONIA
                || activeActionId == MaleniaActionId.SCARLET_PHANTOMS || activeActionId == MaleniaActionId.FLYING_SLASH
                || activeActionId == MaleniaActionId.SCARLET_PLUNGE) holdVertical(boss);
        moveControlled(boss, delta, frame, Double.MAX_VALUE);
        recordMovement(new Vec2(sourceTickStart.x,sourceTickStart.z),horizontalPosition(boss));
        sourceTickEnd = boss.position(); sourceClip = clip; sourceMicros = to;
        sourceTickFromMicros = from; sourceTickToMicros = to;
        maintainGrab(level, boss);
    }

    private void playActionSound(LivingEntity boss, MaleniaServerIntent.PlaySound sound) {
        if (boss instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity malenia)
            malenia.playActionSound(sound, sound.pointId().map(lockedPoints::get).orElse(boss.position()));
    }

    private record SourceCapsule(Vec3 start, Vec3 end, double radius) {
        AABB bounds() { return MaleniaSourceCollision.verticalBounds(new AABB(start,end).inflate(radius)); }
        boolean touches(AABB box) { var expanded=MaleniaSourceCollision.verticalBounds(box).inflate(radius); return expanded.contains(start)
                || expanded.contains(end) || expanded.clip(start,end).isPresent(); }
    }

    private List<HitOutcome> sourceHit(ServerLevel level, LivingEntity boss, MaleniaActionSnapshot snapshot,
                                      MaleniaServerIntent.SourceHit hit) {
        if (capturedActionTick >= 0) return List.of();
        var bank=MaleniaSourceBank.instance();
        var event=bank.clip(hit.clip()).events().stream().filter(e->e.index()==hit.eventIndex()).findFirst().orElseThrow();
        var attack=event.attack(); var pose=bank.pose(hit.clip());
        var capsules=new ArrayList<SourceCapsule>();
        var previous=new HashMap<Integer,SourceCapsule>();
        Vec3 actorStart=sourceTickStart==null?boss.position():sourceTickStart;
        Vec3 actorEnd=sourceTickEnd==null?boss.position():sourceTickEnd;
        for (int step=0;step<=4;step++) {
            double fraction=step/4.0;
            long time=hit.fromMicros()+Math.round((hit.toMicros()-hit.fromMicros())*fraction);
            var sampled=pose.sampleJoint(time,129);
            var master=pose.masterTranslationDelta(time);var base=bank.pose(20).masterTranslationDelta(0);
            double actorFraction=sourceTickToMicros<=sourceTickFromMicros?1:
                    net.minecraft.util.Mth.clamp((time-sourceTickFromMicros)/(double)(sourceTickToMicros-sourceTickFromMicros),0,1);
            Vec3 origin=actorStart.lerp(actorEnd,actorFraction);
            double yaw=sourceYawStart+net.minecraft.util.Mth.wrapDegrees(sourceYawEnd-sourceYawStart)*actorFraction;
            for (int i=0;i<16;i++) {
                String prefix="hit"+i+"_";
                if (!attack.has(prefix+"Radius")) break;
                double radius=attack.get(prefix+"Radius").getAsDouble()*hit.rangeMultiplier();
                int first=attack.get(prefix+"DmyPoly1").getAsInt(),second=attack.get(prefix+"DmyPoly2").getAsInt();
                if(radius<=0 || first<0)continue;
                var one=bank.anchor(first);var two=second<0?one:bank.anchor(second);
                var p=sampled.bindPoint(one.bone(),one.point());var q=sampled.bindPoint(two.bone(),two.point());
                Vec3 start=localToWorld(MaleniaSpatial.contactPoint(p,master,base,hit.rangeMultiplier()),origin,yaw);
                Vec3 end=localToWorld(MaleniaSpatial.contactPoint(q,master,base,hit.rangeMultiplier()),origin,yaw);
                var current=new SourceCapsule(start,end,Math.max(.12*MaleniaSpatial.SCALE,radius));
                capsules.add(current);
                var prior=previous.put(i,current);
                if(prior!=null) {
                    capsules.add(new SourceCapsule(prior.start(),start,current.radius()));
                    capsules.add(new SourceCapsule(prior.end(),end,current.radius()));
                }
            }
        }
        AABB bounds=MaleniaSourceCollision.bodyBounds(actorStart,actorEnd,boss.getBbHeight(),hit.rangeMultiplier());
        for(var capsule:capsules)bounds=bounds.minmax(capsule.bounds());
        var outcomes=new ArrayList<HitOutcome>();
        for(var target:level.getEntitiesOfClass(LivingEntity.class,bounds,candidate->validHitTarget(level,boss,candidate)))
            if(MaleniaSourceCollision.bodyTouches(actorStart,actorEnd,boss.getBbHeight(),hit.rangeMultiplier(),target.getBoundingBox())
                    || capsules.stream().anyMatch(c->c.touches(target.getBoundingBox())))
                applyHit(boss,target,snapshot.sequence(),snapshot.actionTick(),hit.hit().hitIdSuffix(),hit.hit()).ifPresent(outcomes::add);
        return outcomes;
    }

    private static Vec3 localToWorld(MaleniaSourcePose.Point point, Vec3 origin, double yawDegrees) {
        double yaw=Math.toRadians(yawDegrees),sin=Math.sin(yaw),cos=Math.cos(yaw);
        return origin.add(point.x()*cos+point.z()*sin,point.y(),point.x()*sin-point.z()*cos);
    }

    private void lockFacing(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot
    ) {
        LivingEntity target = resolveTarget(level, boss, snapshot);
        if (target != null) {
            Vec2 towardTarget = horizontalDirection(boss.position(), target.position());
            if (!towardTarget.isZero()) {
                lockedFacing = towardTarget;
                return;
            }
        }
        lockedFacing = currentFacing(boss);
    }

    private void lockPoint(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.LockPoint intent
    ) {
        if (intent.pointId().equals("aeonia_impact") && lockedPoints.containsKey(intent.pointId())) return;
        LivingEntity target = resolveTarget(level, boss, snapshot);
        {
            Vec3 point = target == null ? boss.position() : target.position();
            if (intent.pointId().startsWith("waterfowl_burst_") && target != null) {
                Vec3 direction = point.subtract(boss.position()).multiply(1, 0, 1).normalize();
                // The three rushes cut through the locked target, then turn in
                // their pauses. Stopping at its collision box erased later rushes.
                point = point.add(direction.scale(MaleniaSourceApproach.TARGET_PASS_DISTANCE));
                if (direction.lengthSqr() > POSITION_EPSILON_SQUARED) lockedFacing = new Vec2(direction.x, direction.z);
            }
            if (intent.maximumHorizontalDistance().isPresent()) {
                Vec3 offset = point.subtract(boss.position()).multiply(1, 0, 1);
                double maximum = intent.maximumHorizontalDistance().getAsDouble();
                if (offset.length() > maximum) {
                    Vec3 bounded = boss.position().add(offset.normalize().scale(maximum));
                    point = new Vec3(bounded.x, point.y, bounded.z);
                }
            }
            if (intent.projectToSurface()) {
                if(intent.pointId().equals("aeonia_impact")) {
                    var surface=groundImpactPoint(boss,point);
                    if(surface.isEmpty())return;
                    point=surface.get();
                    sourceLandingStartFloorY=Double.isFinite(sourceFloorY)?sourceFloorY:point.y;
                    sourceLandingStartMicros=sourceMicros;
                } else if (boss instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity malenia && malenia.arenaBinding().isPresent()) {
                    point = malenia.arenaSurfacePoint(point);
                } else {
                    point = MaleniaGrounding.surface(boss,point,point.y).orElse(point);
                }
            }
            lockedPoints.put(intent.pointId(), point);
        }
    }

    private Optional<Vec3> groundImpactPoint(LivingEntity boss, Vec3 point) {
        if(boss instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity malenia && malenia.arenaBinding().isPresent())
            return Optional.of(malenia.arenaGroundPoint(point));
        return MaleniaGrounding.surfaceBelow(boss,point).or(()->actionStartPosition==null?Optional.empty():
                MaleniaGrounding.surfaceBelow(boss,actionStartPosition));
    }

    private void lockPhantom(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.LockPhantom intent
    ) {
        String pointId = phantomPointId(intent.phantomIndex());
        lockedPoints.put(
                pointId + "_origin",
                phantomSpawnPoint(snapshot.seed(), intent.phantomIndex(), intent.phantomCount())
        );
        if(sourceClip==3037) {
            var pose=MaleniaSourceBank.instance().pose(sourceClip);
            var p=pose.sampleJoint(sourceMicros,67).joint(67);
            var master=pose.masterTranslationDelta(sourceMicros);var base=MaleniaSourceBank.instance().pose(20).masterTranslationDelta(0);
            Vec3 body=localToWorld(MaleniaSpatial.contactPoint(p,master,base,MaleniaSpatial.SCALE),boss.position(),boss.getYRot());
            Vec3 old=lockedPoints.get(pointId+"_origin");
            lockedPoints.put(pointId+"_origin",new Vec3(old.x,body.y-1.7*MaleniaSpatial.SCALE,old.z));
        }
        LivingEntity target = resolveTarget(level, boss, snapshot);
        if (target != null) {
            lockedPoints.put(pointId, target.position());
        }
    }

    private void moveToward(LivingEntity boss, MaleniaServerIntent.MoveToward intent) {
        Vec2 before = horizontalPosition(boss);
        Vec3 target = lockedPoints.get(intent.pointId());
        if (target != null) {
            if (intent.includeVertical()) {
                holdVertical(boss);
            }
            Vec2 direction = horizontalDirection(boss.position(), target);
            if (!direction.isZero()) {
                lockedFacing = direction;
            }
            Vec3 offset = target.subtract(boss.position());
            Vec3 movement = intent.includeVertical()
                    ? offset
                    : new Vec3(offset.x, 0.0, offset.z);
            double distance = movement.length();
            if (distance > 0.0) {
                MoveTowardProgress progress = moveTowardProgress.computeIfAbsent(
                    intent,
                    ignored -> new MoveTowardProgress(
                        Math.min(distance, intent.maxTravel()),
                        intent.travelTicks()
                    )
                );
                double travel = Math.min(distance, progress.nextBudget());
                Vec3 beforeMove = boss.position();
                moveControlled(
                        boss,
                        movement.scale(travel / distance),
                        intent,
                        intent.maxTravel()
                );
                progress.recordTravel(boss.position().distanceTo(beforeMove));
            }
        }
        recordMovement(before, horizontalPosition(boss));
    }

    private void moveVertical(
            LivingEntity boss,
            MaleniaServerIntent.MoveVertical intent
    ) {
        Vec2 before = horizontalPosition(boss);
        holdVertical(boss);
        moveControlled(
                boss,
                new Vec3(0.0, intent.perTickBudget(), 0.0),
                intent,
                intent.maxTravel()
        );
        recordMovement(before, horizontalPosition(boss));
    }

    private void holdVertical(LivingEntity boss) {
        if (gravityControlledBoss != boss) {
            releaseGravityControl();
            gravityControlledBoss = boss;
        }
        boss.setDeltaMovement(Vec3.ZERO);
        boss.setNoGravity(true);
        boss.fallDistance = 0.0F;
        verticalControlActive = true;
    }

    private void releaseVerticalControl(LivingEntity boss) {
        if (!verticalControlActive) {
            return;
        }
        Vec3 movement = boss.getDeltaMovement();
        boss.setDeltaMovement(movement.x, 0.0, movement.z);
        boss.fallDistance = 0.0F;
        releaseGravityControl();
    }

    private void moveAway(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
                MaleniaServerIntent.MoveAway intent
    ) {
        Vec2 before = horizontalPosition(boss);
        LivingEntity target = resolveTarget(level, boss, snapshot);
        Vec2 away = target == null
                ? facing(boss).scale(-1.0)
                : horizontalDirection(target.position(), boss.position());
        if (!away.isZero()) {
            moveControlled(
                boss,
                new Vec3(
                    away.x() * intent.perTickBudget(),
                    0.0,
                    away.z() * intent.perTickBudget()
                ),
                intent,
                intent.maxTravel()
            );
        }
        recordMovement(before, horizontalPosition(boss));
    }

    private List<HitOutcome> hitSector(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.HitSector intent
    ) {
        double arcDegrees = intent.arcDegrees().orElse(geometryDefaults.sectorArcDegrees());
        Sector sector = new Sector(
                boss.getX(),
                boss.getZ(),
                facing(boss).x(),
                facing(boss).z(),
                intent.range(),
                Math.toRadians(arcDegrees * 0.5)
        );
        return hitLivingEntities(level, boss, snapshot, intent.hit(), StrikeVolume.atBoss(sector, boss));
    }

    private List<HitOutcome> hitCapsule(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.HitCapsule intent
    ) {
        double width = intent.width().orElse(geometryDefaults.capsuleWidth());
        Capsule capsule = intent.endPointId().isPresent()
                ? lockedPathCapsule(intent.endPointId().get(), intent.length(), width)
                : forwardCapsule(boss, intent.length(), width);
        if (capsule == null) {
            return List.of();
        }
        return hitLivingEntities(level, boss, snapshot, intent.hit(), StrikeVolume.atBoss(capsule, boss));
    }

    private Capsule lockedPathCapsule(String pointId, double maxRange, double width) {
        Vec3 target = lockedPoints.get(pointId);
        if (target == null || actionStartPosition == null) {
            return null;
        }
        Vec2 start = new Vec2(actionStartPosition.x, actionStartPosition.z);
        Vec2 targetPosition = new Vec2(target.x, target.z);
        Vec2 offset = targetPosition.subtract(start);
        double distance = offset.length();
        Vec2 end = distance > maxRange
                ? start.add(offset.scale(maxRange / distance))
                : targetPosition;
        return new Capsule(start, end, width * 0.5);
    }

    private List<HitOutcome> hitCircle(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.HitCircle intent
    ) {
        Vec3 center = resolveCenter(boss, intent.centerPointId());
        if (center == null) {
            return List.of();
        }
        if (intent.centerPointId().isPresent()
                && !withinLockedPointArrivalRadius(boss, center)) {
            return List.of();
        }
        Circle circle = new Circle(center.x, center.z, intent.radius());
        StrikeVolume volume = intent.centerPointId().isPresent()
            ? StrikeVolume.atPoint(circle, center, boss)
            : StrikeVolume.atBoss(circle, boss);
        return hitLivingEntities(level, boss, snapshot, intent.hit(), volume);
    }

    private List<HitOutcome> hitAnnulus(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.HitAnnulus intent
    ) {
        Annulus annulus = new Annulus(
                boss.getX(),
                boss.getZ(),
                intent.innerRadius(),
                intent.outerRadius()
        );
        return hitLivingEntities(level, boss, snapshot, intent.hit(), StrikeVolume.atBoss(annulus, boss));
    }

    private void createRotZone(
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.RotZone intent
    ) {
        if (maxRotZones == 0) {
            return;
        }
        Vec3 center = resolveCenter(boss, intent.centerPointId());
        if (center == null) {
            return;
        }
        String zoneId = snapshot.sequence()
                + ":" + snapshot.actionId().serializedName()
                + ":" + intent.hit().hitIdSuffix();
        if (activeRotZones.containsKey(zoneId)) {
            return;
        }
        if (activeRotZones.size() >= maxRotZones) {
            Iterator<ActiveRotZone> iterator = activeRotZones.values().iterator();
            if (iterator.hasNext()) {
                iterator.next();
                iterator.remove();
            }
        }
        Circle circle = new Circle(center.x, center.z, intent.radius());
        StrikeVolume volume = intent.centerPointId().isPresent()
            ? StrikeVolume.atPoint(circle, center, boss)
            : StrikeVolume.atBoss(circle, boss);
        activeRotZones.put(zoneId, new ActiveRotZone(
                zoneId,
                snapshot.sequence(),
                snapshot.actionTick(),
                boss.level().getGameTime(),
                intent.durationTicks(),
                intent.intervalTicks(),
                intent.hit(),
                center,
                intent.radius(),
                volume,
                sourceClip==20002
        ));
    }

    private void tickRotZones(
            ServerLevel level,
            LivingEntity boss,
            List<HitOutcome> outcomes
    ) {
        long gameTick = level.getGameTime();
        Iterator<ActiveRotZone> iterator = activeRotZones.values().iterator();
        while (iterator.hasNext()) {
            ActiveRotZone zone = iterator.next();
            long age = gameTick - zone.startedGameTick();
            if (age > 0L
                    && age <= zone.durationTicks()
                    && age % zone.intervalTicks() == 0L) {
                outcomes.addAll(hitLivingEntities(
                        level,
                        boss,
                        zone.actionSequence(),
                        zone.actionTick(),
                        "zone:" + zone.zoneId() + ":" + age,
                        zone.hit(),
                        zone.volume()
                ));
            }
            if (age >= zone.durationTicks()) {
                iterator.remove();
            }
        }
    }

    private void grab(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.Grab intent,
            List<HitOutcome> outcomes
    ) {
        if (grabbedPlayerId != null) {
            return;
        }
        Vec2 start=tickMovementStart==null?horizontalPosition(boss):tickMovementStart;
        Vec2 direction=facing(boss);
        Capsule capsule = new Capsule(start.x(),start.z(),boss.getX()+direction.x()*intent.length(),
                boss.getZ()+direction.z()*intent.length(),intent.width()*.5);
        StrikeVolume volume = StrikeVolume.atBoss(capsule, boss);
        List<LivingEntity> candidates = matchingGrabTargets(level, boss, volume, intent.grabCreatures());
        for (LivingEntity candidate : candidates) {
            if(HELD_ENTITIES.contains(candidate.getUUID()))continue;
            Optional<HitOutcome> outcome = applyHit(
                    boss,
                    candidate,
                    snapshot.sequence(),
                    snapshot.actionTick(),
                    occurrenceKey(snapshot, intent.grabHit()),
                    intent.grabHit()
            );
            if (outcome.isPresent()) {
                if (outcome.get().contactType() == HitOutcome.ContactType.BLOCKED) { outcomes.add(outcome.get()); return; }
                if (!candidate.isAlive()) return;
                grabbedPlayer = candidate;
                grabbedHadNoGravity = candidate.isNoGravity();
                grabbedAt = level.getGameTime();
                capturedActionTick = snapshot.actionTick();
                candidate.stopUsingItem();
                candidate.stopRiding();
                candidate.setNoGravity(true);
                if (candidate instanceof net.minecraft.world.entity.Mob mob) mob.getNavigation().stop();
                grabbedPlayerId = candidate.getUUID();
                HELD_ENTITIES.add(grabbedPlayerId);
                capturedYaw=candidate.getYRot();capturedPitch=candidate.getXRot();
                grabLeashDistance = intent.length() + boss.getBbWidth() + candidate.getBbWidth();
                grabImpaleHit = intent.impaleHit();
                grabThrowHit = intent.throwHit();
                grabImpaleGameTick = Math.addExact(level.getGameTime(), intent.impaleDelayTicks());
                grabThrowGameTick = Math.addExact(level.getGameTime(), intent.throwDelayTicks());
                outcomes.add(outcome.get());
                maintainGrab(level, boss);
                return;
            }
        }
    }

    private void resolveGrabFollowUps(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            List<HitOutcome> outcomes
    ) {
        if (grabbedPlayerId == null) {
            return;
        }
        long gameTick = level.getGameTime();
        if (gameTick == grabImpaleGameTick) {
            playActionSound(boss,new MaleniaServerIntent.PlaySound(
                    com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.Sound.IMPALE,.85F,1,Optional.empty()));
            hitGrabbed(level, boss, snapshot, grabImpaleHit).ifPresent(outcomes::add);
        }
        if (gameTick == grabThrowGameTick) {
            playActionSound(boss,new MaleniaServerIntent.PlaySound(
                    com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.Sound.SLASH,.65F,.85F,Optional.empty()));
            hitGrabbed(level, boss, snapshot, grabThrowHit).ifPresent(outcomes::add);
            releaseGrab();
        } else if (gameTick > grabThrowGameTick) {
            releaseGrab();
        }
    }

    private Optional<HitOutcome> hitGrabbed(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            HitSpec hit
    ) {
        LivingEntity player = resolveGrabbed(level, boss);
        if (player == null) {
            releaseGrab();
            return Optional.empty();
        }
        return applyHit(
                boss,
                player,
                snapshot.sequence(),
                snapshot.actionTick(),
                occurrenceKey(snapshot, hit),
                hit
        );
    }

    private void maintainGrab(ServerLevel level, LivingEntity boss) {
        LivingEntity player = resolveGrabbed(level, boss);
        if (player == null) {
            releaseGrab();
            return;
        }
        double spacing = (boss.getBbWidth() + player.getBbWidth()) * 0.5 + GRAB_ANCHOR_MARGIN;
        Vec2 facing = facing(boss);
        Vec3 anchor = new Vec3(
                boss.getX() + facing.x() * spacing,
                boss.getY() + 1.9 * MaleniaSpatial.SCALE * smoothGrabLift(level.getGameTime() - grabbedAt),
                boss.getZ() + facing.z() * spacing
        );
        if(capturedActionTick>=0 && sourceClip==4100) {
            var pose=MaleniaSourceBank.instance().pose(4100);
            var joint=pose.sampleJoint(sourceMicros,76).joint(76);
            var master=pose.masterTranslationDelta(sourceMicros);var base=MaleniaSourceBank.instance().pose(20).masterTranslationDelta(0);
            anchor=localToWorld(MaleniaSpatial.contactPoint(joint,master,base,MaleniaSpatial.SCALE),boss.position(),boss.getYRot())
                    .add(0,-player.getBbHeight()*.72,0);
        }
        Vec3 offset = anchor.subtract(player.position());
        if (offset.lengthSqr() > grabLeashDistance * grabLeashDistance) {
            releaseGrab();
            return;
        }
        double distance = offset.length();
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        player.setNoGravity(true);
        if (offset.lengthSqr() <= POSITION_EPSILON_SQUARED) return;
        double maxStep = Math.max(boss.getBbWidth(), player.getBbWidth());
        Vec3 step = distance > maxStep ? offset.scale(maxStep / distance) : offset;
        if (!level.noCollision(player, player.getBoundingBox().move(step))) {
            releaseGrab();
            return;
        }
        Vec3 before = player.position();
        player.move(MoverType.SELF, step);
        if (player instanceof ServerPlayer serverPlayer) {
            // Server-authoritative player positioning: a bare move is overwritten by the next client movement packet.
            serverPlayer.connection.teleport(player.getX(), player.getY(), player.getZ(), capturedYaw,capturedPitch);
        } else {
            // Creatures are server-authoritative; hold their facing and stop their own pathing.
            player.setYRot(capturedYaw);player.setXRot(capturedPitch);
            player.setYBodyRot(capturedYaw);player.setYHeadRot(capturedYaw);
            if (player instanceof net.minecraft.world.entity.Mob mob) mob.getNavigation().stop();
        }
        Vec3 actual = player.position().subtract(before);
        if (actual.distanceToSqr(step) > POSITION_EPSILON_SQUARED) {
            releaseGrab();
        }
    }

        private List<HitOutcome> hitWaterfowlBurst(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.WaterfowlBurst intent
    ) {
        return hitLivingEntities(
            level,
            boss,
            snapshot,
            intent.hit(),
                movementPathVolume(boss, intent.width())
        );
    }

    private List<HitOutcome> hitPhantomStrike(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            MaleniaServerIntent.PhantomStrike intent
    ) {
        if (intent.attackKind() == MaleniaServerIntent.PhantomAttackKind.BOSS_DIVE) {
            if (!lockedPoints.containsKey("boss_dive")) {
                return List.of();
            }
            return hitLivingEntities(
                    level,
                    boss,
                    snapshot,
                    intent.hit(),
                    movementPathVolume(boss, intent.width())
            );
        }

        String pointId = phantomPointId(intent.strikeIndex());
        Vec3 origin = lockedPoints.get(pointId + "_origin");
        Vec3 target = lockedPoints.get(pointId);
        if (origin == null || target == null) {
            return List.of();
        }
        Capsule capsule = new Capsule(
                new Vec2(origin.x, origin.z),
                new Vec2(target.x, target.z),
                intent.width() * 0.5
        );
        return hitLivingEntities(
            level,
            boss,
            snapshot,
            intent.hit(),
            StrikeVolume.betweenPoints(capsule, origin, target, boss.getBbHeight())
        );
    }

    private StrikeVolume movementPathVolume(LivingEntity boss, double width) {
        Vec2 end = movementRecorded ? tickMovementEnd : horizontalPosition(boss);
        Vec2 start = movementRecorded ? tickMovementStart : end;
        double radius = width * 0.5;
        HorizontalShape shape = horizontalDistanceSquared(start, end) <= POSITION_EPSILON_SQUARED
                ? new Circle(end, radius)
                : new Capsule(start, end, radius);
        return StrikeVolume.fromActionStart(shape, boss, actionStartY);
    }

    private static String phantomPointId(int phantomIndex) {
        return "phantom_" + (phantomIndex + 1);
    }

    private Vec3 phantomSpawnPoint(long actionSeed, int index, int phantomCount) {
        Vec3 center = Objects.requireNonNull(actionStartPosition, "actionStartPosition");
        long layoutSeed = mixSeed(actionSeed);
        double seedOffset = unitInterval(layoutSeed) * (Math.PI * 2.0);
        int pairCount = phantomCount / 2;
        int pairIndex = index / 2;
        double offset = pairCount == 0 || index >= pairCount * 2
            ? 0.0
            : HALF_CIRCLE_RADIANS * 0.5 * (pairCount - pairIndex) / pairCount;
        boolean positiveFirst = (layoutSeed & 1L) == 0L;
        boolean positiveSide = (index % 2 == 0) == positiveFirst;
        double angle = seedOffset + (positiveSide ? offset : -offset);
        return new Vec3(
                center.x + Math.cos(angle) * SCARLET_PHANTOM_SPAWN_RADIUS * MaleniaSpatial.SCALE,
                center.y,
                center.z + Math.sin(angle) * SCARLET_PHANTOM_SPAWN_RADIUS * MaleniaSpatial.SCALE
        );
    }

    private static long mixSeed(long seed) {
        long mixed = seed + 0x9E3779B97F4A7C15L;
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        return mixed ^ (mixed >>> 31);
    }

    private static double unitInterval(long value) {
        return (value >>> 11) * 0x1.0p-53;
    }

    private List<HitOutcome> hitLivingEntities(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot,
            HitSpec hit,
            StrikeVolume volume
    ) {
        return hitLivingEntities(
                level,
                boss,
                snapshot.sequence(),
                snapshot.actionTick(),
                occurrenceKey(snapshot, hit),
                hit,
                volume,
                true
        );
    }

    private List<HitOutcome> hitLivingEntities(
            ServerLevel level,
            LivingEntity boss,
            long actionSequence,
            int actionTick,
            String occurrenceKey,
            HitSpec hit,
            StrikeVolume volume
    ) {
        return hitLivingEntities(level,boss,actionSequence,actionTick,occurrenceKey,hit,volume,false);
    }

    private List<HitOutcome> hitLivingEntities(ServerLevel level,LivingEntity boss,long actionSequence,
            int actionTick,String occurrenceKey,HitSpec hit,StrikeVolume volume,boolean bodyContact) {
        List<HitOutcome> outcomes = new ArrayList<>();
        for (LivingEntity target : matchingLivingEntities(level, boss, volume,bodyContact)) {
            applyHit(
                    boss,
                target,
                    actionSequence,
                    actionTick,
                    occurrenceKey,
                    hit
            ).ifPresent(outcomes::add);
        }
        return outcomes;
    }

        private List<LivingEntity> matchingLivingEntities(
            ServerLevel level,
            LivingEntity boss,
            StrikeVolume volume,
            boolean bodyContact
    ) {
        Vec3 from=sourceTickStart==null?boss.position():sourceTickStart,to=boss.position();
        AABB query=bodyContact?volume.bounds().minmax(MaleniaSourceCollision.bodyBounds(from,to,boss.getBbHeight(),sourceRangeMultiplier))
                :volume.bounds();
        List<LivingEntity> targets = level.getEntitiesOfClass(
            LivingEntity.class,
                query,
            target -> validHitTarget(level, boss, target)
                && (volume.bounds().intersects(target.getBoundingBox()) && containsTarget(volume.shape(), target)
                || bodyContact && MaleniaSourceCollision.bodyTouches(from,to,boss.getBbHeight(),sourceRangeMultiplier,target.getBoundingBox()))
        );
        targets.sort(Comparator.comparingDouble(boss::distanceToSqr));
        return targets;
    }

    private List<LivingEntity> matchingGrabTargets(
            ServerLevel level,
            LivingEntity boss,
            StrikeVolume volume,
            boolean includeCreatures
    ) {
        Vec3 from=sourceTickStart==null?boss.position():sourceTickStart,to=boss.position();
        List<LivingEntity> targets = level.getEntitiesOfClass(
                LivingEntity.class,
                volume.bounds().minmax(MaleniaSourceCollision.bodyBounds(from,to,boss.getBbHeight(),sourceRangeMultiplier)),
                target -> grabbable(level, boss, target, includeCreatures)
                        && (volume.bounds().intersects(target.getBoundingBox()) && containsTarget(volume.shape(), target)
                        || MaleniaSourceCollision.bodyTouches(from,to,boss.getBbHeight(),sourceRangeMultiplier,target.getBoundingBox()))
        );
        targets.sort(Comparator.comparingDouble(boss::distanceToSqr));
        return targets;
    }

    /** Players are always grabbable; other creatures only when enabled. Bosses and held entities are excluded. */
    private static boolean grabbable(ServerLevel level, LivingEntity boss, LivingEntity target, boolean includeCreatures) {
        if (target == boss || !validTarget(level, target)) return false;
        if (target instanceof Player) return target instanceof ServerPlayer;
        return includeCreatures
                && !(target instanceof net.minecraft.world.entity.decoration.ArmorStand)
                && !(target instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity)
                && !(target instanceof com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity)
                && !(target instanceof com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortCloneEntity)
                && !com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.held(target);
    }

    private Optional<HitOutcome> applyHit(
            LivingEntity boss,
            LivingEntity target,
            long actionSequence,
            int actionTick,
            String occurrenceKey,
            HitSpec hit
    ) {
        int occurrenceIndex = indexFor(occurrenceIndices, occurrenceKey);
        if (!hitRegistry.claim(new HitId(actionSequence, occurrenceIndex), target.getUUID())) {
            return Optional.empty();
        }
        int groupIndex = indexFor(groupIndices, hit.hitIdSuffix());
        if (!hitCounter.claim(
                actionSequence,
                groupIndex,
                target.getUUID(),
                hit.maxHitsPerTarget()
        )) {
            return Optional.empty();
        }

        double evaluatedDamage = hit.damage().evaluate(
                boss.getAttributeValue(Attributes.ATTACK_DAMAGE)
        );
        float attemptedDamage = (float) Math.min(evaluatedDamage, Float.MAX_VALUE);
        DamageSource source = damageSource(boss, hit);
        float healthBefore = target.getHealth();
        float absorptionBefore = target.getAbsorptionAmount();
        Optional<InstantGuardResult> instantGuardResult = hit.instantGuardEligible()
            && target instanceof ServerPlayer player
            ? instantGuardHandler.tryInstantGuard(player, hit, attemptedDamage)
            : Optional.empty();
        if (instantGuardResult.isPresent()) {
            InstantGuardResult guardResult = instantGuardResult.get();
            double damageMultiplier = guardResult.damageMultiplier();
            float reducedDamage = (float) Math.min(
                attemptedDamage * damageMultiplier,
                Float.MAX_VALUE
            );
            if (damageMultiplier > 0.0) {
                boolean hurtAccepted;
                try (ShieldBlockProbe.Scope ignored = ShieldBlockProbe.begin(
                        target,
                        source,
                        ShieldBlockProbe.Policy.OVERRIDE_BLOCK
                )) {
                    hurtAccepted = target.hurt(source, reducedDamage);
                }
                if (!hurtAccepted) {
                    return Optional.empty();
                }
            }
            float healthDamage = Math.max(0.0F, healthBefore - target.getHealth());
            float absorptionDamage = Math.max(
                0.0F,
                absorptionBefore - target.getAbsorptionAmount()
            );
            guardResult.afterDamage().apply(healthDamage);
            return Optional.of(new HitOutcome(
                target.getUUID(),
                actionSequence,
                actionTick,
                hit.hitIdSuffix(),
                hit.channel(),
                HitOutcome.ContactType.BLOCKED,
                attemptedDamage,
                healthDamage,
                absorptionDamage,
                hit.rotBuildup(),
                hit.healProfile(),
                !target.isAlive(),
                true
            ));
        }
        boolean suppressShieldDamage = target instanceof ServerPlayer
            && suppressesVanillaShieldDamage(activeActionId, hit.hitIdSuffix());
        BlockedHitPreparation blockedHitPreparation = suppressShieldDamage
            ? blockedHitHandler.prepare((ServerPlayer) target, activeActionId)
            : ignored -> {
            };
        boolean blocked;
        float blockedDamage;
        boolean grabContact = activeActionId == MaleniaActionId.GRAB_IMPALE;
        if (grabContact) target.invulnerableTime = 0;
        ShieldBlockProbe.Policy blockPolicy = grabContact ? ShieldBlockProbe.Policy.OVERRIDE_BLOCK : suppressShieldDamage
            ? ShieldBlockProbe.Policy.SUPPRESS_SHIELD_DAMAGE
            : ShieldBlockProbe.Policy.OBSERVE;
        try (ShieldBlockProbe.Scope blockProbe = ShieldBlockProbe.begin(
            target,
            source,
            blockPolicy
        )) {
            target.hurt(source, attemptedDamage);
            blocked = blockProbe.blocked();
            blockedDamage = blockProbe.actualBlockedDamage();
        }
        if (blocked && blockedDamage > 0.0F && shouldApplyConfiguredShieldDamage(
            actionSequence,
            hit.hitIdSuffix(),
            target.getUUID()
        )) {
            blockedHitPreparation.apply(blockedDamage);
        }
        float healthDamage = Math.max(0.0F, healthBefore - target.getHealth());
        float absorptionDamage = Math.max(
                0.0F,
                absorptionBefore - target.getAbsorptionAmount()
        );
        HitOutcome.ContactType contactType;
        if (healthDamage > 0.0F || absorptionDamage > 0.0F) {
            contactType = HitOutcome.ContactType.DAMAGED;
        } else if (blocked) {
            contactType = HitOutcome.ContactType.BLOCKED;
        } else if (attemptedDamage == 0.0F) {
            contactType = HitOutcome.ContactType.CONTACT;
        } else {
            return Optional.empty();
        }
        boolean killedTarget = contactType == HitOutcome.ContactType.DAMAGED
            && !target.isAlive();
        return Optional.of(new HitOutcome(
                target.getUUID(),
                actionSequence,
                actionTick,
                hit.hitIdSuffix(),
                hit.channel(),
                contactType,
                attemptedDamage,
                healthDamage,
                absorptionDamage,
                hit.rotBuildup(),
                hit.healProfile(),
                killedTarget,
                hit.instantGuardEligible()
        ));
    }

        private static boolean suppressesVanillaShieldDamage(
            MaleniaActionId actionId,
            String hitIdSuffix
        ) {
        return actionId == MaleniaActionId.KICK
            || actionId == MaleniaActionId.WATERFOWL_DANCE;
        }

        private boolean shouldApplyConfiguredShieldDamage(
            long actionSequence,
            String hitIdSuffix,
            UUID targetId
        ) {
        if (activeActionId != MaleniaActionId.WATERFOWL_DANCE) {
            return activeActionId == MaleniaActionId.KICK;
        }
        return appliedWaterfowlShieldDamage.add(new ShieldDamageKey(
                actionSequence,
                hitIdSuffix,
                targetId
            ));
        }

    private static DamageSource damageSource(LivingEntity boss, HitSpec hit) {
        return switch (hit.channel()) {
            case PHYSICAL -> boss.damageSources().mobAttack(boss);
            case MAGIC -> ModDamageSources.maleniaMagic(
                boss.level().registryAccess(),
                boss,
                boss
            );
            case SCARLET_ROT -> ModDamageSources.scarletRot(
                    boss.level().registryAccess(),
                    boss,
                    boss
            );
        };
    }

    private static boolean containsTarget(HorizontalShape shape, LivingEntity target) {
        double targetRadius = target.getBbWidth() * 0.5;
        if (shape instanceof Annulus annulus) {
            return new Annulus(
                    annulus.center(),
                    Math.max(0.0, annulus.innerRadius() - targetRadius),
                    annulus.outerRadius() + targetRadius
            ).contains(target.getX(), target.getZ());
        }
        if (shape instanceof Circle circle) {
            return new Circle(circle.center(), circle.radius() + targetRadius)
                    .contains(target.getX(), target.getZ());
        }
        if (shape instanceof Capsule capsule) {
            return new Capsule(capsule.start(), capsule.end(), capsule.radius() + targetRadius)
                    .contains(target.getX(), target.getZ());
        }
        return shape.contains(target.getX(), target.getZ());
    }

    private Capsule forwardCapsule(LivingEntity boss, double length, double width) {
        Vec2 facing = facing(boss);
        return new Capsule(
                boss.getX(),
                boss.getZ(),
                boss.getX() + facing.x() * length,
                boss.getZ() + facing.z() * length,
                width * 0.5
        );
    }

    private Vec2 facing(LivingEntity boss) {
        return lockedFacing == null ? currentFacing(boss) : lockedFacing;
    }

    private static Vec2 currentFacing(LivingEntity boss) {
        Vec3 look = boss.getLookAngle();
        return new Vec2(look.x, look.z).normalizedOr(new Vec2(0.0, 1.0));
    }

    private static Vec2 horizontalDirection(Vec3 start, Vec3 end) {
        return new Vec2(end.x - start.x, end.z - start.z).normalized();
    }

    private static Vec2 horizontalPosition(LivingEntity entity) {
        return new Vec2(entity.getX(), entity.getZ());
    }

    private Vec3 resolveCenter(LivingEntity boss, Optional<String> pointId) {
        return pointId.isPresent() ? lockedPoints.get(pointId.get()) : boss.position();
    }

    private static boolean withinLockedPointArrivalRadius(
            LivingEntity boss,
            Vec3 point
    ) {
        double allowedDistance = boss.getBbWidth() * 0.5 + LOCKED_POINT_ARRIVAL_MARGIN;
        return boss.position().distanceToSqr(point) <= allowedDistance * allowedDistance;
    }

    private static double horizontalDistanceSquared(Vec2 start, Vec2 end) {
        double deltaX = end.x() - start.x();
        double deltaZ = end.z() - start.z();
        return deltaX * deltaX + deltaZ * deltaZ;
    }

    private void resetMovementTrace(LivingEntity boss) {
        Vec2 position = horizontalPosition(boss);
        tickMovementStart = position;
        tickMovementEnd = position;
        movementRecorded = false;
        horizontalTravelThisTick = 0.0;
    }

    private void recordMovement(Vec2 before, Vec2 after) {
        if (!movementRecorded) {
            tickMovementStart = before;
        }
        tickMovementEnd = after;
        movementRecorded = true;
    }

    private void moveControlled(
            LivingEntity entity,
            Vec3 requestedMovement,
            MaleniaServerIntent intent,
            double maxTravel
    ) {
        double traveled = movementTravel.getOrDefault(intent, 0.0);
        double remainingTravel = Math.max(0.0, maxTravel - traveled);
        if (remainingTravel == 0.0 || requestedMovement.lengthSqr() == 0.0) {
            return;
        }
        Vec3 movement = requestedMovement;
        double requestedDistance = movement.length();
        // Bound vertical dives as well as horizontal dashes. Packet interpolation
        // cannot disguise a multi-block vertical displacement in a single tick.
        double stepLimit = (activeActionId == MaleniaActionId.SCARLET_AEONIA ? 0.95
                : activeActionId == MaleniaActionId.WATERFOWL_DANCE ? 1.8 : 3.6)
                * MaleniaSpatial.SCALE;
        if (requestedDistance > stepLimit) {
            movement = movement.scale(stepLimit / requestedDistance);
            requestedDistance = stepLimit;
        }
        if (requestedDistance > remainingTravel) {
            movement = movement.scale(remainingTravel / requestedDistance);
        }
        double horizontalDistance = Math.hypot(movement.x, movement.z);
        double remainingHorizontal = Math.max(
                0.0,
                MAX_HORIZONTAL_TRAVEL_PER_TICK * MaleniaSpatial.SCALE - horizontalTravelThisTick
        );
        if (horizontalDistance > remainingHorizontal) {
            movement = movement.scale(remainingHorizontal / horizontalDistance);
        }
        // A diving bloom must reach the floor even when a player is directly
        // underneath it. Block collision is still resolved by Entity.move.
        if (!(intent instanceof MaleniaServerIntent.SourceFrame) && activeActionId != MaleniaActionId.SCARLET_AEONIA && activeActionId != MaleniaActionId.WATERFOWL_DANCE
                && activeActionId != MaleniaActionId.SCARLET_PHANTOMS && activeActionId != MaleniaActionId.GRAB_IMPALE)
            movement = clipMovementAgainstTargets(entity, movement);
        Vec3 before = entity.position();
        entity.move(MoverType.SELF, movement);
        Vec3 actualMovement = entity.position().subtract(before);
        movementTravel.put(intent, Math.min(maxTravel, traveled + actualMovement.length()));
        horizontalTravelThisTick += Math.hypot(actualMovement.x, actualMovement.z);
    }

    private static Vec3 clipMovementAgainstTargets(LivingEntity entity, Vec3 movement) {
        if (!(entity.level() instanceof ServerLevel level)
                || movement.lengthSqr() < POSITION_EPSILON_SQUARED) {
            return movement;
        }
        AABB entityBounds = entity.getBoundingBox();
        AABB sweptBounds = entityBounds.expandTowards(movement).inflate(ENTITY_COLLISION_MARGIN);
        Vec3 start = entityBounds.getCenter();
        Vec3 end = start.add(movement);
        double movementLength = movement.length();
        double maximumDistance = movementLength;
        double horizontalInflation = entity.getBbWidth() * 0.5 + ENTITY_COLLISION_MARGIN;
        double verticalInflation = entity.getBbHeight() * 0.5 + ENTITY_COLLISION_MARGIN;
        for (LivingEntity target : level.getEntitiesOfClass(
                LivingEntity.class,
                sweptBounds,
                candidate -> validHitTarget(level, entity, candidate)
        )) {
            AABB expandedTarget = target.getBoundingBox().inflate(
                    horizontalInflation,
                    verticalInflation,
                    horizontalInflation
            );
            if (expandedTarget.contains(start)) {
                continue;
            }
            Optional<Vec3> collision = expandedTarget.clip(start, end);
            if (collision.isPresent()) {
                maximumDistance = Math.min(
                        maximumDistance,
                        start.distanceTo(collision.get())
                );
            }
        }
        return maximumDistance < movementLength
                ? movement.scale(maximumDistance / movementLength)
                : movement;
    }

    private void applyLockedFacing(LivingEntity boss) {
        if (lockedFacing == null) {
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-lockedFacing.x(), lockedFacing.z()));
        boss.setYRot(yaw);
        boss.setYHeadRot(yaw);
        boss.setYBodyRot(yaw);
    }

    private LivingEntity resolveTarget(
            ServerLevel level,
            LivingEntity boss,
            MaleniaActionSnapshot snapshot
    ) {
        if (snapshot.targetId().isEmpty()) {
            return null;
        }
        net.minecraft.world.entity.Entity entity = level.getEntity(snapshot.targetId().get());
        if (!(entity instanceof LivingEntity target)) {
            return null;
        }
        if (boss == null) {
            return target.level() == level && target.isAlive() && !target.isRemoved()
                    ? target
                    : null;
        }
        return validHitTarget(level, boss, target) ? target : null;
    }

    private LivingEntity resolveGrabbed(ServerLevel level, LivingEntity boss) {
        if (grabbedPlayerId == null) {
            return null;
        }
        LivingEntity held = grabbedPlayer;
        return validTarget(level, held) && validHitTarget(level,boss,held) ? held : null;
    }

    private static boolean validTarget(ServerLevel level, LivingEntity target) {
        return target != null
                && target.level() == level
                && target.isAlive()
                && !target.isRemoved()
                && (!(target instanceof Player player) || !player.isCreative() && !player.isSpectator());
    }

    private static boolean validHitTarget(
            ServerLevel level,
            LivingEntity boss,
            LivingEntity target
    ) {
        // Damage queries are independent of AI focus: every living entity in the
        // attack volume can be hit, including monsters and friendly units.
        // As with the consort, arena participation restricts players only.
        return target != boss
            && target.level() == level
            && target.isAlive()
            && !target.isRemoved()
            && (!(target instanceof Player player)
                || (!player.isCreative() && !player.isSpectator()
                    && (!(boss instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity malenia)
                        || malenia.insideTargetArena(player.position()))));
    }

    private static double smoothGrabLift(long age) {
        double t = Math.max(0, Math.min(1, age / 10.0));
        return t * t * (3 - 2 * t);
    }

    private void releaseGrab() {
        if(grabbedPlayerId!=null)HELD_ENTITIES.remove(grabbedPlayerId);
        if (grabbedPlayer != null) {
            grabbedPlayer.setNoGravity(grabbedHadNoGravity);
            grabbedPlayer.fallDistance = 0;
        }
        grabbedPlayer = null;
        grabbedPlayerId = null;
        grabLeashDistance = 0.0;
        grabImpaleHit = null;
        grabThrowHit = null;
        grabImpaleGameTick = Long.MIN_VALUE;
        grabThrowGameTick = Long.MIN_VALUE;
    }

    private static ServerLevel requireServerLevel(LivingEntity boss) {
        if (!(boss.level() instanceof ServerLevel level)) {
            throw new IllegalStateException("Malenia intents may only execute on a server level");
        }
        return level;
    }

    private static String occurrenceKey(MaleniaActionSnapshot snapshot, HitSpec hit) {
        return snapshot.actionTick() + ":" + hit.hitIdSuffix();
    }

    private static int indexFor(Map<String, Integer> indices, String key) {
        Integer existing = indices.get(key);
        if (existing != null) {
            return existing;
        }
        int index = indices.size();
        indices.put(key, index);
        return index;
    }

    public record GeometryDefaults(double sectorArcDegrees, double capsuleWidth) {
        public GeometryDefaults {
            if (!Double.isFinite(sectorArcDegrees)
                    || sectorArcDegrees <= 0.0
                    || sectorArcDegrees > 360.0) {
                throw new IllegalArgumentException(
                        "sectorArcDegrees must be finite and in (0, 360]"
                );
            }
            if (!Double.isFinite(capsuleWidth) || capsuleWidth <= 0.0) {
                throw new IllegalArgumentException("capsuleWidth must be finite and positive");
            }
        }
    }

    public record MovementTrace(Vec2 start, Vec2 end) {
        public MovementTrace {
            Objects.requireNonNull(start, "start");
            Objects.requireNonNull(end, "end");
        }
    }

    public record PersistentZoneSnapshot(
            String id,
            Vec3 center,
            double radius,
            long startedGameTick,
            long endGameTick,
            DamageChannel hitChannel
    ) {
        public PersistentZoneSnapshot {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(center, "center");
            if (!Double.isFinite(radius) || radius <= 0.0) {
                throw new IllegalArgumentException("radius must be finite and positive");
            }
            if (startedGameTick < 0L || endGameTick <= startedGameTick) {
                throw new IllegalArgumentException("zone timeline must be non-negative and ordered");
            }
            Objects.requireNonNull(hitChannel, "hitChannel");
        }
    }

    @FunctionalInterface
    public interface InstantGuardHandler {
        InstantGuardHandler NONE = (player, hit, attemptedDamage) -> Optional.empty();

        Optional<InstantGuardResult> tryInstantGuard(
                ServerPlayer player,
                HitSpec hit,
                float attemptedDamage
        );
    }

    @FunctionalInterface
    public interface BlockedHitHandler {
        BlockedHitHandler NONE = (player, actionId) -> blockedDamage -> {
        };

        BlockedHitPreparation prepare(
                ServerPlayer player,
                MaleniaActionId actionId
        );
    }

    @FunctionalInterface
    public interface BlockedHitPreparation {
        void apply(float blockedDamage);
    }

    @FunctionalInterface
    public interface AfterDamageHandler {
        void apply(float healthDamage);
    }

    public record InstantGuardResult(double damageMultiplier, AfterDamageHandler afterDamage) {
        public InstantGuardResult {
            if (!Double.isFinite(damageMultiplier)
                    || damageMultiplier < 0.0
                    || damageMultiplier > 1.0) {
                throw new IllegalArgumentException(
                        "damageMultiplier must be finite and between 0 and 1"
                );
            }
            Objects.requireNonNull(afterDamage, "afterDamage");
        }
    }

    private record ShieldDamageKey(
            long actionSequence,
            String hitIdSuffix,
            UUID targetId
    ) {
        private ShieldDamageKey {
            if (actionSequence < 0L) {
                throw new IllegalArgumentException("actionSequence must be non-negative");
            }
            Objects.requireNonNull(hitIdSuffix, "hitIdSuffix");
            Objects.requireNonNull(targetId, "targetId");
        }
    }

    private record StrikeVolume(HorizontalShape shape, double minY, double maxY) {
        private StrikeVolume {
            Objects.requireNonNull(shape, "shape");
            if (!Double.isFinite(minY) || !Double.isFinite(maxY) || maxY <= minY) {
                throw new IllegalArgumentException("vertical bounds must be finite and ordered");
            }
            minY-=MaleniaSourceCollision.VERTICAL_PADDING;
            maxY+=MaleniaSourceCollision.VERTICAL_PADDING;
        }

        private static StrikeVolume atBoss(HorizontalShape shape, LivingEntity boss) {
            AABB bounds = boss.getBoundingBox();
            return new StrikeVolume(shape, bounds.minY, bounds.maxY);
        }

        private static StrikeVolume fromActionStart(
            HorizontalShape shape,
            LivingEntity boss,
            double actionStartY
        ) {
            AABB bounds = boss.getBoundingBox();
            double minY = Double.isFinite(actionStartY)
                ? Math.min(actionStartY, bounds.minY)
                : bounds.minY;
            return new StrikeVolume(shape, minY, bounds.maxY);
        }

        private static StrikeVolume atPoint(
                HorizontalShape shape,
                Vec3 point,
                LivingEntity boss
        ) {
            return new StrikeVolume(shape, point.y, point.y + boss.getBbHeight());
        }

        private static StrikeVolume betweenPoints(
            HorizontalShape shape,
            Vec3 first,
            Vec3 second,
            double height
        ) {
            double minY = Math.min(first.y, second.y);
            double maxY = Math.max(first.y, second.y) + height;
            return new StrikeVolume(shape, minY, maxY);
        }

        private AABB bounds() {
            return new AABB(
                    shape.minX(),
                    minY,
                    shape.minZ(),
                    shape.maxX(),
                    maxY,
                    shape.maxZ()
            );
        }
    }

    private static final class MoveTowardProgress {
        private final double initialDistance;
        private final int duration;
        private int elapsed;
        private double traveled;

        private MoveTowardProgress(double initialDistance, int remainingTicks) {
            this.initialDistance = initialDistance;
            this.duration = remainingTicks;
        }

        private double nextBudget() {
            if (elapsed >= duration) {
                return 0.0;
            }
            double fraction = (double) ++elapsed / duration;
            double cumulative = fraction * fraction * (3 - 2 * fraction);
            return Math.max(0.0, initialDistance * cumulative - traveled);
        }

        private void recordTravel(double distance) {
            traveled = Math.min(initialDistance, traveled + distance);
        }
    }

    private record ActiveRotZone(
            String zoneId,
            long actionSequence,
            int actionTick,
            long startedGameTick,
            int durationTicks,
            int intervalTicks,
            HitSpec hit,
            Vec3 center,
            double radius,
            StrikeVolume volume,
            boolean openingAeonia
    ) {
        private ActiveRotZone {
            Objects.requireNonNull(zoneId, "zoneId");
            Objects.requireNonNull(hit, "hit");
            Objects.requireNonNull(center, "center");
            Objects.requireNonNull(volume, "volume");
        }
    }
}
