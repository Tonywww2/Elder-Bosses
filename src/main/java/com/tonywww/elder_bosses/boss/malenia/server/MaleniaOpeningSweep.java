package com.tonywww.elder_bosses.boss.malenia.server;

import com.tonywww.elder_bosses.boss.malenia.MaleniaEntity;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaGrounding;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSpatial;
import com.tonywww.elder_bosses.combat.damage.DamageFormula;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One opening pass over a fixed arena population; never a selectable combat skill. */
public final class MaleniaOpeningSweep {
    public static final int DURATION_TICKS = 20;
    public static final int SLASH_CLIP = 3000;
    private final Vec3 origin;
    private final float yaw;
    private final boolean originalNoGravity;
    private final List<UUID> targets;
    private final AABB bounds;
    private int cursor;
    private int lastStrikeTick = -1;

    private MaleniaOpeningSweep(Vec3 origin, float yaw, boolean originalNoGravity, List<UUID> targets, AABB bounds) {
        this.origin = origin;
        this.yaw = yaw;
        this.originalNoGravity = originalNoGravity;
        this.targets = List.copyOf(targets);
        this.bounds = bounds;
    }

    public static MaleniaOpeningSweep begin(MaleniaEntity boss, AABB bounds) {
        var level = (ServerLevel) boss.level();
        var targets = level.getEntitiesOfClass(LivingEntity.class, bounds, target -> eligible(boss, target, bounds))
                .stream().sorted(Comparator.comparingDouble((LivingEntity target) -> target.distanceToSqr(boss))
                        .thenComparing(LivingEntity::getUUID)).map(LivingEntity::getUUID).toList();
        return new MaleniaOpeningSweep(boss.position(), boss.getYRot(), boss.isNoGravity(), targets, bounds);
    }

    public static boolean eligible(MaleniaEntity boss, LivingEntity target, AABB bounds) {
        return target != boss && !(target instanceof Player) && !(target instanceof ArmorStand)
                && target.level() == boss.level() && target.isAlive() && !target.isRemoved()
                && bounds.contains(target.position()) && boss.insideTargetArena(target.position())
                && MaleniaSpatial.horizontalDistanceSquared(bounds.getCenter(), target.position())
                        <= bounds.getXsize() * bounds.getXsize() * .25;
    }

    /** Reserve the last tick for returning; batch large populations without extending the phase. */
    public static int dueCount(int population, int tick) {
        int bounded = Math.max(0, Math.min(DURATION_TICKS - 1, tick));
        return (int) (((long) population * bounded + DURATION_TICKS - 2) / (DURATION_TICKS - 1));
    }

    public boolean tick(MaleniaEntity boss, int tick, DamageFormula damage) {
        boss.getNavigation().stop();
        boss.setNoGravity(true);
        boss.setDeltaMovement(Vec3.ZERO);
        var level = (ServerLevel) boss.level();
        int due = dueCount(targets.size(), tick);
        while (cursor < due) {
            var entity = level.getEntity(targets.get(cursor++));
            // Revalidate after teleport/movement or death. A departed target is never chased outside.
            if (!(entity instanceof LivingEntity target) || !eligible(boss, target, bounds)) continue;
            Vec3 stop = beside(boss, target);
            float yaw = (float) Math.toDegrees(Math.atan2(stop.x - target.getX(), target.getZ() - stop.z));
            blink(boss, stop, yaw);
            lastStrikeTick = tick;
            // One ordinary damage event, with vanilla armor/resistance and hurt immunity rules.
            target.hurt(boss.damageSources().mobAttack(boss), (float) damage.evaluate(boss.getAttributeValue(Attributes.ATTACK_DAMAGE)));
        }
        if (tick < DURATION_TICKS) return false;
        blink(boss, origin, yaw);
        cancel(boss);
        return true;
    }

    private Vec3 beside(MaleniaEntity boss, LivingEntity target) {
        Vec3 inward = origin.subtract(target.position()).multiply(1, 0, 1);
        if (inward.lengthSqr() < 1e-6) inward = new Vec3(0, 0, 1);
        double spacing = (boss.getBbWidth() + target.getBbWidth()) * .5 + .3;
        Vec3 candidate = target.position().add(inward.normalize().scale(spacing));
        return boss.arenaBinding().isPresent() ? boss.arenaGroundPoint(candidate)
                : MaleniaGrounding.surface(boss, candidate, target.getY()).orElse(candidate);
    }

    private static void blink(MaleniaEntity boss, Vec3 point, float yaw) {
        boss.moveTo(point.x, point.y, point.z, yaw, 0);
        boss.setYHeadRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setDeltaMovement(Vec3.ZERO);
        boss.fallDistance = 0;
        // Send each stop, including multiple victims in one tick; do not depend on the periodic tracker.
        ((ServerLevel) boss.level()).getChunkSource().broadcast(boss, new ClientboundTeleportEntityPacket(boss));
    }

    public double animationTick(int tick) {
        if (lastStrikeTick < 0) return -1;
        var clip = MaleniaSourceBank.instance().clip(SLASH_CLIP);
        double start = clip.events().stream().filter(e -> e.type() == 1).mapToDouble(e -> e.start()).min().orElse(0) * 20;
        return Math.min(clip.duration() * 20, start + Math.max(0, tick - lastStrikeTick) * 2.0);
    }

    public void cancel(MaleniaEntity boss) {
        boss.setNoGravity(originalNoGravity);
        boss.setDeltaMovement(Vec3.ZERO);
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putDouble("X", origin.x); tag.putDouble("Y", origin.y); tag.putDouble("Z", origin.z);
        tag.putFloat("Yaw", yaw); tag.putBoolean("NoGravity", originalNoGravity);
        tag.putDouble("MinX", bounds.minX); tag.putDouble("MinY", bounds.minY); tag.putDouble("MinZ", bounds.minZ);
        tag.putDouble("MaxX", bounds.maxX); tag.putDouble("MaxY", bounds.maxY); tag.putDouble("MaxZ", bounds.maxZ);
        tag.putInt("Cursor", cursor); tag.putInt("LastStrikeTick", lastStrikeTick);
        var list = new ListTag();
        for (UUID id : targets) {var entry = new CompoundTag(); entry.putUUID("Id", id); list.add(entry);}
        tag.put("Targets", list);
        return tag;
    }

    public static MaleniaOpeningSweep load(CompoundTag tag) {
        var targets = new ArrayList<UUID>();
        var list = tag.getList("Targets", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) targets.add(list.getCompound(i).getUUID("Id"));
        var sweep = new MaleniaOpeningSweep(new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                tag.getFloat("Yaw"), tag.getBoolean("NoGravity"), targets,
                new AABB(tag.getDouble("MinX"), tag.getDouble("MinY"), tag.getDouble("MinZ"),
                        tag.getDouble("MaxX"), tag.getDouble("MaxY"), tag.getDouble("MaxZ")));
        sweep.cursor = Math.max(0, Math.min(targets.size(), tag.getInt("Cursor")));
        sweep.lastStrikeTick = tag.getInt("LastStrikeTick");
        return sweep;
    }
}
