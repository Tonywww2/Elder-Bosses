package com.tonywww.elder_bosses.platforms.arena;

import com.tonywww.elder_bosses.arena.MaleniaArenaBinding;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.arena.MountedScale;
import com.tonywww.elder_bosses.arena.PromisedConsortArenaBinding;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
//? if forge {
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
//?} else {
/*import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.bus.api.EventPriority;
*///?}

/** Suppresses natural spawning in authored arenas independently of an active boss encounter. */
public final class PlatformArenaSpawning {
    private static final Map<StructureStart, SpawnRegion> REGIONS = new WeakHashMap<>();

    private PlatformArenaSpawning() {}

    public static void register() {
        //? if forge {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlatformArenaSpawning::onPositionCheck);
        //?} else {
        /*NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlatformArenaSpawning::onPositionCheck);
        *///?}
    }

    private static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL
                || ElderBossesCommonConfig.VALUES.arenaAllowsNaturalSpawns()
                || !(event.getLevel() instanceof ServerLevel level)) return;
        Vec3 point = new Vec3(event.getX(), event.getY(), event.getZ());
        if (!insideArena(level, point)) return;
        //? if forge {
        event.setResult(Event.Result.DENY);
        //?} else {
        /*event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        *///?}
    }

    private static boolean insideArena(ServerLevel level, Vec3 point) {
        double radius = ElderBossesCommonConfig.VALUES.maleniaArenaRadius();
        for (var binding : PlatformMaleniaArenaPlacement.manualBindings(level)) {
            if (binding.contains(point, radius)) return true;
        }
        BlockPos position = BlockPos.containing(point);
        for (var site : MountedArenaPlacement.sites(level)) {
            if (site.fissure() && site.bounds().isInside(position)) return true;
        }
        var natural = FissurePiece.at(level, position);
        if (natural != null && position.getY() < natural.entrance().getY()) {
            var delta = position.subtract(natural.origin());
            if (delta.getX() * delta.getX() + delta.getZ() * delta.getZ() <= MountedArenaSite.EXTENT * MountedArenaSite.EXTENT
                    || Math.abs(delta.getX()) <= MountedScale.blocks(16) || Math.abs(delta.getZ()) <= MountedScale.blocks(16)) return true;
        }
        return insideStructure(level, position, point, "malenia_arena", true)
                || insideStructure(level, position, point, "promised_consort_arena", false);
    }

    private static boolean insideStructure(ServerLevel level, BlockPos position, Vec3 point, String id, boolean malenia) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(PlatformResourceLocation.id(id));
        if (malenia ? !(structure instanceof PlatformMaleniaArenaStructure) : !(structure instanceof PlatformArenaStructure)) return false;
        // The structure manager resolves saved starts even when their origin chunk is not fully loaded.
        var start = level.structureManager().getStructureAt(position, structure);
        if (!start.isValid()) return false;
        var region = REGIONS.computeIfAbsent(start, key -> region(key, malenia));
        double radius = malenia ? ElderBossesCommonConfig.VALUES.maleniaArenaRadius()
                : ElderBossesCommonConfig.VALUES.promisedConsortArenaRadius();
        return region != null && region.contains(point, radius);
    }

    private static SpawnRegion region(StructureStart start, boolean malenia) {
        for (var piece : start.getPieces()) {
            if (!(piece instanceof PlatformArenaPiece arena)) continue;
            var metadata = arena.arenaMetadata();
            if (malenia) {
                var binding = new MaleniaArenaBinding(metadata);
                return new SpawnRegion(binding.standingAnchor("arena_center"), binding.minimumY(), binding.maximumY());
            }
            var binding = new PromisedConsortArenaBinding(metadata);
            var bounds = start.getBoundingBox();
            return new SpawnRegion(binding.combatCenter(), bounds.minY(), bounds.maxY() + 1);
        }
        return null;
    }

    private record SpawnRegion(Vec3 center, int minimumY, int maximumY) {
        private boolean contains(Vec3 point, double radius) {
            double dx = point.x - center.x, dz = point.z - center.z;
            return point.y >= minimumY && point.y <= maximumY && dx * dx + dz * dz <= radius * radius;
        }
    }
}
