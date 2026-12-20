package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Temporary pickable hitbox. It has no attributes, AI, health, loot or independent action clock. */
public final class TrialMountEntity extends Entity {
    public static final float FOOTPRINT = 1.6F * SCALE;
    public static final float HEIGHT = 1.9F * SCALE;
    private static final EntityDataAccessor<CompoundTag> FRAME =
            SynchedEntityData.defineId(TrialMountEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private MountedTrialEntity owner;
    private TrialFrame frame = TrialFrame.EMPTY;

    public TrialMountEntity(EntityType<? extends TrialMountEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    //? if forge {
    @Override
    protected void defineSynchedData() {
        entityData.define(FRAME, new CompoundTag());
    }
    //?} else {
    /*@Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FRAME, new CompoundTag());
    }
    *///?}

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (FRAME.equals(accessor)) frame = TrialFrame.decode(entityData.get(FRAME));
    }

    void attach(MountedTrialEntity owner, TrialFrame action, float phase, Vec3 destination) {
        this.owner = owner;
        entityData.set(FRAME, action.encode());
        follow(phase, destination);
    }

    void follow(float phase, Vec3 at) {
        Vec3 direction = phase >= 111 ? frame.forward()
                : phase >= 95 ? frame.center().subtract(at)
                : MountedPattern.laneEnd(frame.center(), frame.forward(), phase < 64 ? 0 : 1)
                        .subtract(MountedPattern.laneStart(frame.center(), frame.forward(), phase < 64 ? 0 : 1));
        setPos(at.x, at.y, at.z);
        setYRot((float) -Math.toDegrees(Math.atan2(direction.x, direction.z)));
    }

    public float phase(float partialTick) {
        return frame.phase(level().getGameTime(), partialTick);
    }

    public Vec3 visualPosition(float partialTick) {
        float phase = phase(partialTick);
        if (!MountedPattern.horseVisible(phase)) return position();
        Vec3 at = TrialSurface.visualStand(level(), frame.mount(phase), frame.arena().y, MountedTrialEntity.FOOTPRINT, getY());
        return at != null ? at : position();
    }

    @Override
    public boolean isPickable() {
        float phase = phase(0);
        // The first two ticks of each emergence are still below the floor.
        return !isRemoved() && MountedPattern.horseVisible(phase)
                && phase >= (phase < 64 ? 40 : phase < 92 ? 69 : 97);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return isPickable() && owner != null && owner.acceptMountHit(this, source, amount);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (owner == null || !owner.isAlive() || owner.level() != level()
                || !owner.owns(this) || !MountedPattern.horseVisible(phase(0)))) {
            discard();
        }
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
