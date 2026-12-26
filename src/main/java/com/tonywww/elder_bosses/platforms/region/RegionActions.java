package com.tonywww.elder_bosses.platforms.region;

import com.tonywww.elder_bosses.region.LegacyRegion;
import com.tonywww.elder_bosses.region.RegionPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

final class RegionActions {
    private RegionActions(){}

    static void use(ServerPlayer player,BlockPos pos,RegionControl control){
        if(!player.isAlive() || player.isSpectator() || player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64)return;
        ServerLevel level=player.serverLevel();
        var region=LegacyRegion.in(level);
        if(region==null) {
            for(var kind:LegacyRegion.values())if(control.id().equals(kind.gateway)){
                RegionTravel.enter(player,pos,kind);
                return;
            }
            RegionTravel.tell(player,"unbound");
            return;
        }
        if(!RegionTravel.allowed(player,level,pos.getX(),pos.getZ()))return;
        var state=RegionLedger.get(level.getServer()).visit(player.getUUID()).state();
        var plan=RegionPlan.of(region);
        var m=plan.markers.get(state.plot.local(pos));
        if(m==null || !control.id().equals(m.block())){
            RegionTravel.tell(player,"unbound");
            return;
        }
        if(!state.ready(m.requires())){
            if(m.requires().contains("h_lamps"))RegionTravel.tell(player,"lamps",lamps(state));
            else if(m.requires().contains("t_burn"))RegionTravel.tell(player,"branches");
            else if(m.requires().stream().anyMatch(k->k.endsWith("_clear")||k.endsWith("_defeated")))RegionTravel.tell(player,"guarded");
            else RegionTravel.tell(player,"other_side");
            return;
        }
        if(m.block().equals("legacy_return") || (m.rest()&&player.isShiftKeyDown())){
            RegionTravel.returnHome(player);
            return;
        }
        if(!m.reward().isEmpty()){
            if(!state.claim(player.getUUID(),m.id())){RegionTravel.tell(player,"empty");return;}
            for(var gift:m.reward()){
                var stack=new ItemStack(gift.item(),gift.count());
                if(!player.addItem(stack)&&!stack.isEmpty())player.drop(stack,false);
            }
            RegionTravel.tell(player,"found");
        }
        boolean changed=state.open(m.flag());
        if(m.rest()){
            state.rest(player.getUUID(),m.id());
            state.open("rest_"+m.id());
            RegionTravel.tell(player,"rest",Component.translatable("region.elder_bosses.site."+m.id()));
        } else if(m.block().equals("ordina_candle")){
            int count=lamps(state);
            if(count==4 && state.open("h_lamps")){
                changed=true;
                level.playSound(null,pos,SoundEvents.BELL_RESONATE,SoundSource.BLOCKS,1.1f,.84f);
            }
            RegionTravel.tell(player,count==4?"town_open":"lamps",count);
        } else if(changed && m.target()==null && m.reward().isEmpty()){
            RegionTravel.tell(player,m.flag().equals("t_burn")?"burned":"opened");
        } else if(!changed && m.target()==null && m.reward().isEmpty()){
            RegionTravel.tell(player,"already");
            return;
        }
        if(changed || m.rest())illuminate(level,pos);
        if(changed)project(level,state,plan);
        RegionEffects.control(level,pos,m.block());
        if(!m.rest() && m.target()!=null){
            if(!RegionTravel.jump(player,level,state.plot.world(m.target()),m.yaw(),0))RegionTravel.tell(player,"blocked");
        }
    }

    private static int lamps(RegionLedger.State state){
        int count=0;
        for(int i=1;i<=4;i++)if(state.has("h_light_"+i))count++;
        return count;
    }

    static void illuminate(ServerLevel level,BlockPos pos){
        if(!level.hasChunkAt(pos))return;
        var state=level.getBlockState(pos);
        if(state.getBlock() instanceof RegionControl && !state.getValue(RegionControl.LIT)){
            level.setBlock(pos,state.setValue(RegionControl.LIT,true),2);
        }
    }

    /** Resolve the visible state only for loaded chunks; keep pending gates for later visits. */
    static void project(ServerLevel level,RegionLedger.State state,RegionPlan plan){
        for(var m:plan.markers.values()){
            if(m.block().equals("legacy_return") || m.rest() && state.has("rest_"+m.id()) ||
                    !m.flag().isEmpty() && state.has(m.flag()) ||
                    m.target()!=null && !m.rest() && state.ready(m.requires()) && m.flag().isEmpty())
                illuminate(level,state.plot.world(m.pos()));
        }
        for(var gate:plan.gates){
            if(!state.ready(gate.requires())||state.removedGates.contains(gate.id()))continue;
            var a=state.plot.world(gate.a());
            var b=state.plot.world(gate.b());
            boolean ready=true,broken=false;
            for(BlockPos p:BlockPos.betweenClosed(a,b)){
                if(!level.hasChunkAt(p)){ready=false;continue;}
                if(level.getBlockState(p).is(RegionBlocks.block("thorn_lattice"))){
                    level.setBlock(p,Blocks.AIR.defaultBlockState(),2);
                    broken=true;
                }
            }
            if(broken){
                level.playSound(null,a,SoundEvents.CHAIN_STEP,SoundSource.BLOCKS,1,.55f);
                level.sendParticles(ParticleTypes.ASH,(a.getX()+b.getX()+1)*.5,(a.getY()+b.getY()+1)*.5,
                        (a.getZ()+b.getZ()+1)*.5,25,1.4,1.4,.8,.05);
            }
            if(ready)state.removedGates.add(gate.id());
        }
    }
}
