package com.tonywww.elder_bosses.platforms.region;

import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.region.LegacyRegion;
import com.tonywww.elder_bosses.region.RegionPlan;
import com.tonywww.elder_bosses.region.RegionPlot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** All ordinary travel is player-only. Furniture, mounts and loose entities never get cloned. */
public final class RegionTravel {
    private RegionTravel() {}

    public static boolean allowed(ServerPlayer player, ServerLevel dest, double x, double z) {
        LegacyRegion region=LegacyRegion.in(dest);
        if(region==null)return true;
        var visit=RegionLedger.get(dest.getServer()).visit(player.getUUID());
        if(visit==null || visit.state().source.region()!=region)return false;
        RegionPlot plot=visit.state().plot;
        int u=(int)Math.floor(x)-plot.x(), v=(int)Math.floor(z)-plot.z();
        if(!region.contains(u,v))return false;
        return region!=LegacyRegion.TREE || region.inSnowTown(u,v) || visit.state().has("h_lamps");
    }

    static void enter(ServerPlayer player,BlockPos gate,LegacyRegion region){
        var origin=player.serverLevel();
        var server=origin.getServer();
        ServerLevel dest=server.getLevel(region.dimension);
        if(dest==null || !(dest.getChunkSource().getGenerator() instanceof RegionGenerator)){
            tell(player,"unavailable");
            return;
        }
        RegionLedger ledger=RegionLedger.get(server);
        var address=new RegionLedger.Address(origin.dimension().location().toString(),gate.immutable(),region);
        var state=ledger.resolve(address);
        if(state==null || !insideBorder(dest,state)){
            tell(player,"border");
            return;
        }
        var record=new RegionLedger.Visit(state,player.blockPosition().immutable(),player.getYRot(),player.getXRot());
        ledger.enter(player.getUUID(),record);
        boolean moved=false;
        try {
            // Sneak always starts at the original entrance, even if a later checkpoint is unlocked.
            moved=resume(player,dest,state,!player.isShiftKeyDown());
        } finally {
            if(!moved)ledger.leave(player.getUUID());
        }
        if(!moved){tell(player,"blocked");return;}
        RegionActions.illuminate(origin,gate);
        tell(player,region==LegacyRegion.TOWER?"tower":"tree");
    }

    private static boolean insideBorder(ServerLevel level,RegionLedger.State state){
        int west=state.source.region()==LegacyRegion.TREE?-2512:-528;
        return level.getWorldBorder().isWithinBounds(state.plot.world(new BlockPos(west,0,-432)))
                && level.getWorldBorder().isWithinBounds(state.plot.world(new BlockPos(527,0,431)));
    }

    private static boolean resume(ServerPlayer player,ServerLevel level,RegionLedger.State state,boolean useRest){
        var plan=RegionPlan.of(state.source.region());
        String rest=state.checkpoint(player.getUUID());
        if(useRest && rest!=null){
            var marker=plan.byId.get(rest);
            if(marker!=null && marker.rest() && jump(player,level,state.plot.world(marker.target()),marker.yaw(),0))return true;
        }
        return jump(player,level,state.plot.world(plan.entry),plan.yaw,0);
    }

    static boolean returnHome(ServerPlayer player) {
        var server=player.serverLevel().getServer();
        RegionLedger ledger=RegionLedger.get(server);
        var visit=ledger.visit(player.getUUID());
        if(visit!=null) {
            var source=visit.state().source;
            var key=ResourceKey.create(Registries.DIMENSION,PlatformResourceLocation.parse(source.dimension()));
            var home=server.getLevel(key);
            if(home!=null && LegacyRegion.in(home)==null &&
                    (jump(player,home,visit.returnPos(),visit.yaw(),visit.pitch()) ||
                     jump(player,home,source.gate().south(2),visit.yaw(),0))){
                ledger.leave(player.getUUID());
                return true;
            }
        }
        var home=server.overworld();
        BlockPos spawn=home.getSharedSpawnPos();
        if(jump(player,home,spawn,0,0) ||
                jump(player,home,home.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,spawn),0,0)){
            ledger.leave(player.getUUID());
            return true;
        }
        tell(player,"blocked");
        return false;
    }

    /** Handles logout, command/mod movement and falling off a disconnected terrace. */
    static void contain(ServerPlayer player) {
        var level=player.serverLevel();
        var region=LegacyRegion.in(level);
        if(region==null || !player.isAlive() || player.isRemoved())return;
        if(player.getY()>LegacyRegion.MIN_Y+5 && player.getY()<LegacyRegion.MIN_Y+LegacyRegion.HEIGHT+32
                && allowed(player,level,player.getX(),player.getZ()))return;
        var visit=RegionLedger.get(level.getServer()).visit(player.getUUID());
        if(visit!=null && visit.state().source.region()==region && resume(player,level,visit.state(),true)){
            tell(player,"boundary");
        }else returnHome(player);
    }

    static boolean jump(ServerPlayer player,ServerLevel dest,BlockPos anchor,float yaw,float pitch){
        if(!dest.getWorldBorder().isWithinBounds(anchor) ||
                !allowed(player,dest,anchor.getX()+.5,anchor.getZ()+.5))return false;
        dest.getChunk(anchor.getX()>>4,anchor.getZ()>>4);
        BlockPos landing=null;
        for(BlockPos p:BlockPos.withinManhattan(anchor,4,3,4)){
            if(!dest.hasChunkAt(p) || !dest.getWorldBorder().isWithinBounds(p) ||
                    dest.isOutsideBuildHeight(p.below()) || dest.isOutsideBuildHeight(p.above()))continue;
            var floor=dest.getBlockState(p.below());
            if(!floor.isFaceSturdy(dest,p.below(),Direction.UP) || floor.is(Blocks.MAGMA_BLOCK)
                    || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE))continue;
            if(!clear(dest,p) || !clear(dest,p.above()))continue;
            landing=p.immutable();
            break;
        }
        if(landing==null)return false;
        var old=player.serverLevel();
        var from=player.position();
        player.stopRiding();
        player.setCamera(player);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance=0;
        if(!player.teleportTo(dest,landing.getX()+.5,landing.getY(),landing.getZ()+.5,Set.of(),yaw,pitch)
                || player.serverLevel()!=dest || player.distanceToSqr(Vec3.atBottomCenterOf(landing))>4.0)return false;
        player.fallDistance=0;
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked=true;
        RegionEffects.arrive(old,from,dest,player.position());
        return true;
    }

    private static boolean clear(ServerLevel level,BlockPos p){
        var block=level.getBlockState(p);
        return block.getCollisionShape(level,p).isEmpty() && block.getFluidState().isEmpty()
                && !block.is(Blocks.FIRE) && !block.is(Blocks.SOUL_FIRE) && !block.is(Blocks.POWDER_SNOW)
                && !block.is(Blocks.NETHER_PORTAL) && !block.is(Blocks.END_PORTAL);
    }

    static void tell(ServerPlayer player,String key,Object... args){
        player.displayClientMessage(Component.translatable("region.elder_bosses."+key,args),true);
    }
}
