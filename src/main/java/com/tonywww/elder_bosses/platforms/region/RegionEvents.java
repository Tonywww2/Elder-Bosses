package com.tonywww.elder_bosses.platforms.region;

import com.tonywww.elder_bosses.boss.malenia.config.MaleniaConfigProvider;
import com.tonywww.elder_bosses.player.PlayerRotService;
import com.tonywww.elder_bosses.region.LegacyRegion;
import com.tonywww.elder_bosses.region.RegionPlan;
import com.tonywww.elder_bosses.region.guard.RegionGuardEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;
//? if forge {
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
//?} else {
/*import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
*///?}

public final class RegionEvents {
    private RegionEvents(){}

    public static void register(){
        RegionGuardEntity.installHooks(new RegionEncounters());
        //? if forge {
        MinecraftForge.EVENT_BUS.register(RegionEvents.class);
        //?} else {
        /*NeoForge.EVENT_BUS.register(RegionEvents.class);
        *///?}
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event){
        var player=event.getEntity();
        if(event.getLevel() instanceof ServerLevel level && LegacyRegion.in(level)!=null && player instanceof ServerPlayer visitor
                && !RegionTravel.allowed(visitor,level,event.getPos().getX(),event.getPos().getZ())){
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        if(!(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof RegionControl control))return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        if(event.getHand()==InteractionHand.MAIN_HAND && player instanceof ServerPlayer serverPlayer)
            RegionActions.use(serverPlayer,event.getPos(),control);
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("elderreturn").executes(ctx->{
            var player=ctx.getSource().getPlayerOrException();
            if(LegacyRegion.in(player.level())==null){RegionTravel.tell(player,"outside");return 0;}
            var ledger=RegionLedger.get(player.serverLevel().getServer());
            ledger.returns.put(player.getUUID(),new Recall(player.position(),player.tickCount+100));
            RegionTravel.tell(player,"recall");
            return 1;
        }));
    }

    @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer player && LegacyRegion.in(player.level())==null)
            departed(player);
    }

    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event){
        if(event.getEntity() instanceof ServerPlayer player && LegacyRegion.in(player.level())==null)
            departed(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player && LegacyRegion.in(player.level())!=null){
            var data=RegionLedger.get(player.serverLevel().getServer());
            data.returns.remove(player.getUUID());
            data.soaking.remove(player.getUUID());
        }
    }

    private static void departed(ServerPlayer player){
        var data=RegionLedger.get(player.serverLevel().getServer());
        data.leave(player.getUUID());
        data.returns.remove(player.getUUID());
        data.soaking.remove(player.getUUID());
    }

    //? if forge {
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase==TickEvent.Phase.END)update(event.getServer());
    }
    //?} else {
    /*@SubscribeEvent public static void tick(ServerTickEvent.Post event){
        update(event.getServer());
    }
    *///?}

    record Recall(Vec3 position,int deadline){}

    private static void update(MinecraftServer server){
        boolean scan=server.getTickCount()%10==0;
        RegionLedger data=null;
        var groups=scan?new HashMap<RegionLedger.State,List<ServerPlayer>>():null;
        for(ServerPlayer player:server.getPlayerList().getPlayers()){
            var region=LegacyRegion.in(player.level());
            if(region==null || player.isRemoved() || !player.isAlive())continue;
            if(data==null)data=RegionLedger.get(server);
            RegionTravel.contain(player);
            if(LegacyRegion.in(player.level())!=region)continue;
            var id=player.getUUID();
            var visit=data.visit(id);
            if(visit==null || visit.state().source.region()!=region)continue;
            var recall=data.returns.get(id);
            if(recall!=null){
                if(player.position().distanceToSqr(recall.position())>.25 || player.hurtTime>0){
                    data.returns.remove(id);
                    RegionTravel.tell(player,"cancelled");
                }else if(player.tickCount>=recall.deadline()){
                    data.returns.remove(id);
                    if(RegionTravel.returnHome(player))continue;
                }
            }
            if(region==LegacyRegion.TREE && !player.isCreative() && !player.isSpectator()){
                var point=player.position().subtract(visit.state().plot.x(),0,visit.state().plot.z());
                boolean wet=false;
                for(var box:RegionPlan.of(region).rot)if(box.contains(point)){
                    var tile=player.level().getBlockState(player.blockPosition());
                    wet=tile.is(com.tonywww.elder_bosses.platforms.registry.ModBlocks.HALIGTREE_SILT_SLAB.get())
                            && !tile.getFluidState().isEmpty();
                    break;
                }
                if(!wet)data.soaking.remove(id);
                else if(data.soaking.merge(id,1,Integer::sum)>=20){
                    data.soaking.remove(id);
                    PlayerRotService.addBuildup(player,4,6,MaleniaConfigProvider.snapshot().scarletRot());
                }
            }
            if(scan)groups.computeIfAbsent(visit.state(),s->new ArrayList<>()).add(player);
        }
        if(scan){
            if(data==null)data=RegionLedger.get(server);
            // One final observation when a party leaves starts ordinary guard cooldowns.
            for(var old:data.lastActive)if(!groups.containsKey(old) && old.needsObservation()){
                var level=server.getLevel(old.source.region().dimension);
                if(level!=null)RegionEncounters.update(level,old,List.of());
            }
            data.lastActive.clear();
            groups.forEach((state,players)->RegionEncounters.update(players.get(0).serverLevel(),state,players));
            data.lastActive.addAll(groups.keySet());
        }
    }
}
