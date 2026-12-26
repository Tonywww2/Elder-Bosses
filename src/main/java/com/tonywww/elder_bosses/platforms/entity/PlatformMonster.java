package com.tonywww.elder_bosses.platforms.entity;

import com.tonywww.elder_bosses.combat.damage.DamageSourceOwnership;
import com.tonywww.elder_bosses.combat.targeting.EncounterBoundary;
import com.tonywww.elder_bosses.combat.targeting.EncounterParticipation;
import com.tonywww.elder_bosses.network.ArenaExitWarningPacket;
import com.tonywww.elder_bosses.platforms.network.PlatformNetwork;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;

public abstract class PlatformMonster extends Monster {
    protected final EncounterParticipation participation = new EncounterParticipation(this::syncExitWarning,
            id -> level().getPlayerByUUID(id) instanceof ServerPlayer player && nearOpenEdge(player));

    protected PlatformMonster(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    protected abstract void definePlatformSynchedData(SynchedDataRegistrar registrar);

    protected abstract boolean creatureCombatEnabled();

    protected abstract EncounterBoundary encounterBoundary(ServerPlayer player);

    /** Whether an arena building marks the edge of this fight. Command summons have none. */
    protected abstract boolean arenaBound();

    private boolean nearOpenEdge(ServerPlayer player) {
        return !arenaBound() && encounterBoundary(player).inset(player.position()) < EncounterBoundary.PREVIEW_DISTANCE;
    }

    // Check the owner at impact time. A shot can cross the boundary between two membership ticks.
    private boolean outsideEncounter(ServerPlayer player) {
        return player.level() != level() || !encounterBoundary(player).contains(player.position());
    }

    protected final boolean blocksIncomingDamage(DamageSource source) {
        if (DamageSourceOwnership.fromCreature(source) && !creatureCombatEnabled()) return true;
        return participation.size() > 0 && DamageSourceOwnership.playerOwner(source).filter(this::outsideEncounter).isPresent();
    }

    public final boolean blocksProjectile(Projectile projectile) {
        if (DamageSourceOwnership.fromCreature(projectile) && !creatureCombatEnabled()) return true;
        return participation.size() > 0 && DamageSourceOwnership.playerOwner(projectile).filter(this::outsideEncounter).isPresent();
    }

    private void syncExitWarning(UUID id, int remainingTicks) {
        if (!(level() instanceof ServerLevel server) || !(server.getPlayerByUUID(id) instanceof ServerPlayer player)
                || player.connection == null || player.isRemoved()) return;
        if (remainingTicks > 0) {
            EncounterBoundary edge = encounterBoundary(player);
            // A change of eligibility (creative mode, alliances, etc.) alone isn't a spatial exit.
            if (edge.radius() > 0 && (!edge.contains(player.position()) || nearOpenEdge(player))) {
                PlatformNetwork.sendTo(player, new ArenaExitWarningPacket(getUUID(), edge.center(), edge.radius(),
                        edge.minY(), edge.maxY(), remainingTicks));
                return;
            }
        }
        PlatformNetwork.sendTo(player, ArenaExitWarningPacket.hide(getUUID()));
    }

    @Override
    public void remove(RemovalReason reason) {
        participation.clearWarnings();
        super.remove(reason);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return blocksIncomingDamage(source) || super.isInvulnerableTo(source);
    }

    /** Scale a hit from inside actuallyHurt and return the amount to pass on. NeoForge settles from its damage
     * container and never reads that argument, so the container has to change as well. */
    protected final float scaleIncoming(float amount, double multiplier) {
        //? if neoforge {
        /*var container = damageContainers.peek();
        container.setNewDamage((float) Math.min(container.getNewDamage() * multiplier, Float.MAX_VALUE));
        *///?}
        return (float) Math.min(amount * multiplier, Float.MAX_VALUE);
    }

    /** Stagger counts a harmful hit before the boss's own armour and resistances, so raising those never makes it
     * harder to break. Damage that other mods add while the hit resolves only shows up in the health loss. */
    protected static double staggerDamage(double healthLoss, double incoming) {
        return healthLoss > 0 && incoming > healthLoss ? Math.min(incoming, Float.MAX_VALUE) : healthLoss;
    }

    protected final void resetCombatVitals() {
        participation.reset();
        clearFire();
        removeAllEffects();
        setAbsorptionAmount(0);
        lastHurtByPlayerTime = 0;
        lastHurtByPlayer = null;
        setLastHurtByMob(null);
        invulnerableTime = hurtTime = 0;
        fallDistance = 0;
        setAggressive(false);
        super.setHealth(getMaxHealth());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        participation.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        participation.load(tag);
    }

    protected boolean canUseDimensionTravel() {
        return true;
    }

    //? if forge {
    @Override
    public boolean canChangeDimensions() {
        return canUseDimensionTravel() && super.canChangeDimensions();
    }
    //?} else {
    /*@Override
    public boolean canChangeDimensions(Level from, Level to) {
        return canUseDimensionTravel() && super.canChangeDimensions(from, to);
    }
    *///?}

    //? if forge {
    @Override
    protected final void defineSynchedData() {
        super.defineSynchedData();
        definePlatformSynchedData(new SynchedDataRegistrar() {
            @Override
            public <T> void define(EntityDataAccessor<T> accessor, T initialValue) {
                entityData.define(accessor, initialValue);
            }
        });
    }
    //?} else {
    /*@Override
    protected final void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        definePlatformSynchedData(new SynchedDataRegistrar() {
            @Override
            public <T> void define(EntityDataAccessor<T> accessor, T initialValue) {
                builder.define(accessor, initialValue);
            }
        });
    }
    *///?}

    @FunctionalInterface
    protected interface SynchedDataRegistrar {
        <T> void define(EntityDataAccessor<T> accessor, T initialValue);
    }
}
