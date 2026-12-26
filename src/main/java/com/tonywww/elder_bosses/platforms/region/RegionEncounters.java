package com.tonywww.elder_bosses.platforms.region;

import com.tonywww.elder_bosses.region.LegacyRegion;
import com.tonywww.elder_bosses.region.RegionPlan;
import com.tonywww.elder_bosses.region.RegionPlot;
import com.tonywww.elder_bosses.region.guard.RegionGuardEntity;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

final class RegionEncounters implements RegionGuardEntity.Hooks {
    private static RegionLedger.State town(ServerLevel level,BlockPos position) {
        var region=LegacyRegion.in(level);
        return region==null?null:RegionLedger.get(level.getServer()).at(region,RegionPlot.at(position));
    }

    @Override public boolean isSafe(ServerLevel level,Vec3 point){
        var region=LegacyRegion.in(level);
        if(region==null)return false;
        var plot=RegionPlot.at(BlockPos.containing(point));
        for(var b:RegionPlan.of(region).safe){
            if(b.contains(point.x-plot.x(),point.y,point.z-plot.z()))return true;
        }
        return false;
    }

    @Override public boolean ballistaDisabled(ServerLevel level, RegionGuardEntity guard){
        var state=town(level,guard.home());
        return state!=null && state.has("h_ballista");
    }

    @Override public void onDeath(ServerLevel level,RegionGuardEntity guard){
        var state=town(level,guard.home());
        if(state==null || guard.postId().isEmpty())return;
        var post=RegionPlan.of(state.source.region()).posts.get(guard.postId());
        if(post==null || !state.plot.world(post.home()).equals(guard.home()))return;
        state.fallen(post.id(),post.once()||guard.kind().elite(),level.getGameTime());
        if(post.once() && (post.kind().equals("beam_captain")||post.kind().equals("bell_captain"))){
            state.open(post.encounter()+"_clear");
        }
    }

    @Override public boolean shouldRemain(ServerLevel level,RegionGuardEntity guard){
        var state=town(level,guard.home());
        if(state==null)return false;
        var post=RegionPlan.of(state.source.region()).posts.get(guard.postId());
        return post!=null && !retired(state,post) && !state.absent(post.id());
    }

    private static boolean retired(RegionLedger.State state,RegionPlan.Post post){
        return (post.once()&&state.has(post.encounter()+"_clear")) ||
                (state.has("h_lamps") && state.source.region().inSnowTown(post.home().getX(),post.home().getZ()));
    }

    static void update(ServerLevel level,RegionLedger.State state,List<ServerPlayer> players){
        var plan=RegionPlan.of(state.source.region());
        if(!players.isEmpty())RegionActions.project(level,state,plan);
        for(var post:plan.posts.values()){
            if(retired(state,post))continue;
            var home=state.plot.world(post.home());
            boolean near=false,occupied=false;
            for(var player:players){
                if(player.isSpectator()||!player.isAlive())continue;
                Vec3 at=player.position();
                if(at.distanceToSqr(Vec3.atBottomCenterOf(home))<48.0*48.0)near=true;
                if(post.bounds().contains(at.x-state.plot.x(),at.y,at.z-state.plot.z()))occupied=true;
            }
            if(state.absent(post.id())){
                state.observe(post.id(),occupied,level.getGameTime());
                if(state.absent(post.id()))continue;
            }
            if(!near || !level.hasChunkAt(home) || level.getDifficulty()==Difficulty.PEACEFUL
                    || !level.areEntitiesLoaded(new ChunkPos(home).toLong()))continue;
            UUID id=state.postIds.computeIfAbsent(post.id(),key->UUID.nameUUIDFromBytes(
                    ("elder_bosses:"+plan.region+":"+state.number()+":"+key).getBytes(StandardCharsets.UTF_8)));
            var current=level.getEntity(id);
            if(current instanceof RegionGuardEntity guard){
                if(guard.tethered()&&state.has("h05_spool"))guard.cutTether();
                if(guard.operatingBallista()&&state.has("h_ballista"))guard.disableBallista();
                continue;
            }
            if(current!=null)continue;
            var unit=RegionGuardEntity.spawn(level,home,post.kind(),post.encounter(),post.id(),state.plot.world(post.bounds()),
                    post.yaw(),post.patrol()==null?null:state.plot.world(post.patrol()),id);
            if(unit!=null && post.tether()!=null){
                if(state.has("h05_spool"))unit.cutTether();
                else unit.tetherTo(state.plot.world(post.tether()));
            }
        }
    }
}
