package com.tonywww.elder_bosses.client.vfx;

import com.tonywww.elder_bosses.boss.malenia.MaleniaEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortCloneEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortGravityRockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Share one source-entity scan per client tick across the world VFX renderers. */
public final class ClientBossRenderIndex {
    private static ClientLevel level;
    private static long tick = Long.MIN_VALUE;
    private static List<Entity> sources = List.of();

    private ClientBossRenderIndex() {}

    public static List<Entity> sources() {
        var current = Minecraft.getInstance().level;
        if (current == null) { clear(); return sources; }
        long now = current.getGameTime();
        if (level != current || tick != now) {
            var found = new ArrayList<Entity>();
            for (var entity : current.entitiesForRendering()) {
                if (isSource(entity) && !entity.isRemoved()) found.add(entity);
            }
            sources = List.copyOf(found);
            level = current;
            tick = now;
        }
        return sources;
    }

    public static boolean hasNearbySource(Vec3 camera, double distance) {
        var currentSources = sources();
        if (currentSources.isEmpty()) return false;
        var bounds = new AABB(camera, camera).inflate(distance);
        for (var entity : currentSources) {
            if (!entity.isRemoved() && bounds.intersects(entity.getBoundingBox())) return true;
        }
        return false;
    }

    /** Match ClientLevel's class/AABB query without repeating its section/entity scan. */
    public static List<PromisedConsortEntity> nearbyConsorts(AABB bounds) {
        var currentSources = sources();
        if (currentSources.isEmpty()) return List.of();
        var found = new ArrayList<PromisedConsortEntity>();
        for (var entity : currentSources) {
            if (entity instanceof PromisedConsortEntity boss && !boss.isRemoved()
                    && bounds.intersects(boss.getBoundingBox())) found.add(boss);
        }
        return found;
    }

    public static void onEntityChanged(Entity entity) {
        if (isSource(entity)) tick = Long.MIN_VALUE;
    }

    public static void clear() {
        sources = List.of();
        level = null;
        tick = Long.MIN_VALUE;
    }

    private static boolean isSource(Entity entity) {
        return entity instanceof PromisedConsortEntity || entity instanceof MaleniaEntity
                || entity instanceof PromisedConsortCloneEntity || entity instanceof PromisedConsortGravityRockEntity;
    }
}
