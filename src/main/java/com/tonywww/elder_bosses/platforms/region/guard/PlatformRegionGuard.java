package com.tonywww.elder_bosses.platforms.region.guard;

import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.region.guard.GuardMove;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.util.GeckoLibUtil;
//? if forge {
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
//?} else {
/*import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
*///?}

/** Compact telegraph snapshot shared by the body animation and the world-space marks. */
public abstract class PlatformRegionGuard extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(
            PlatformRegionGuard.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(
            PlatformRegionGuard.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(
            PlatformRegionGuard.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Optional<BlockPos>> ANCHOR = SynchedEntityData.defineId(
            PlatformRegionGuard.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Long> FLASH = SynchedEntityData.defineId(
            PlatformRegionGuard.class, EntityDataSerializers.LONG);
    private static final GuardMove[] MOVES = GuardMove.values();
    private static final int IDLE = -1, STAGGER = -2;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    protected PlatformRegionGuard(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    //? if forge {
    @Override protected final void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, IDLE);
        entityData.define(START, 0L);
        entityData.define(AIM, new Vector3f());
        entityData.define(ANCHOR, Optional.empty());
        entityData.define(FLASH, 0L);
    }

    @Override public boolean canChangeDimensions() { return false; }

    @Override protected net.minecraft.resources.ResourceLocation getDefaultLootTable() {
        return PlatformResourceLocation.id(guardLoot());
    }
    //?} else {
    /*@Override protected final void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, IDLE);
        builder.define(START, 0L);
        builder.define(AIM, new Vector3f());
        builder.define(ANCHOR, Optional.empty());
        builder.define(FLASH, 0L);
    }

    @Override public boolean canChangeDimensions(Level from, Level to) { return false; }

    @Override protected net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> getDefaultLootTable() {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                PlatformResourceLocation.id(guardLoot()));
    }
    *///?}

    protected abstract String guardLoot();

    public final GuardMove moveInProgress() {
        int id = entityData.get(ACTION);
        return id < 0 || id >= MOVES.length ? null : MOVES[id];
    }

    public final long elapsed() { return level().getGameTime() - entityData.get(START); }

    public final Vec3 aimPoint() {
        var offset = entityData.get(AIM);
        return position().add(offset.x(), offset.y(), offset.z());
    }

    public final void aimAt(Vec3 point) {
        entityData.set(AIM, point.subtract(position()).toVector3f());
    }

    public final void beginMove(GuardMove move) {
        entityData.set(START, level().getGameTime());
        entityData.set(ACTION, move.ordinal());
    }

    public final void stagger() {
        entityData.set(START, level().getGameTime());
        entityData.set(ACTION, STAGGER);
    }

    public final void clearMove() { entityData.set(ACTION, IDLE); }
    public final Optional<BlockPos> anchor() { return entityData.get(ANCHOR); }
    protected final void anchor(BlockPos pos) { entityData.set(ANCHOR, Optional.ofNullable(pos)); }
    protected final void flashTether() { entityData.set(FLASH, level().getGameTime() + 20); }
    public final boolean tetherLit() { return entityData.get(FLASH) > level().getGameTime(); }

    private static final RawAnimation IDLE_CLIP = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlayAndHold("attack");
    private static final RawAnimation SPECIAL = RawAnimation.begin().thenPlayAndHold("special");
    private static final RawAnimation STAGGER_CLIP = RawAnimation.begin().thenPlayAndHold("stagger");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");

    @Override public final AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override public final void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<PlatformRegionGuard>(this, "guard", 0, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DEATH);
            if (entityData.get(ACTION) == STAGGER) return state.setAndContinue(STAGGER_CLIP);
            var move = moveInProgress();
            if (move != null) return state.setAndContinue(move.special() ? SPECIAL : ATTACK);
            return state.setAndContinue(state.isMoving() ? WALK : IDLE_CLIP);
        }) {
            @Override protected double adjustTick(double tick) {
                double local = super.adjustTick(tick);
                if (isDeadOrDying() || moveInProgress() == null || getCurrentAnimation() == null
                        || getAnimationState() == State.TRANSITIONING) return local;
                // A newly tracking client must not replay an already committed wind-up.
                double phase = Math.max(0, elapsed() + (tick - Math.floor(tick)));
                return Math.min(phase, getCurrentAnimation().animation().length() - .001);
            }
        });
    }
}
