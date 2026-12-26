package com.tonywww.elder_bosses.platforms.region;

import com.tonywww.elder_bosses.region.LegacyRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Short, depth-tested particle cues. No render pass, framebuffer, or always-loaded anchor. */
final class RegionEffects {
    private static final DustParticleOptions AMBER = new DustParticleOptions(new Vector3f(.99F,.68F,.24F),1.22F);
    private static final DustParticleOptions MINT = new DustParticleOptions(new Vector3f(.54F,.93F,.88F),1.15F);

    static void arrive(ServerLevel from,Vec3 start,ServerLevel to,Vec3 end){
        from.sendParticles(ParticleTypes.REVERSE_PORTAL,start.x,start.y+1,start.z,22,.36,.6,.36,.044);
        sound(from,BlockPos.containing(start),SoundEvents.AMETHYST_BLOCK_CHIME,.75f);
        ring(to,end,false);
        sound(to,BlockPos.containing(end),SoundEvents.BEACON_ACTIVATE,1.45f);
    }

    static void control(ServerLevel level,BlockPos pos,String type){
        var sound=switch(type){
            case "legacy_rest","ordina_candle" -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
            case "legacy_cache" -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case "thorn_seal" -> SoundEvents.FIRECHARGE_USE;
            default -> SoundEvents.IRON_TRAPDOOR_OPEN;
        };
        sound(level,pos,sound,1.15f);
        if(type.equals("thorn_seal") || type.equals("ordina_candle")){
            level.sendParticles(ParticleTypes.FLAME,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,18,.32,.31,.32,.035);
        }
        ring(level,Vec3.atCenterOf(pos),true);
    }

    private static void ring(ServerLevel level,Vec3 p,boolean narrow){
        var color=LegacyRegion.in(level)==LegacyRegion.TOWER ? AMBER : MINT;
        // Two stepped arcs offset by half a turn; bright motes float off at their tips.
        int count=narrow?12:24;
        for(int i=0;i<count;i++){
            double a=i*(Math.PI*2/count), r=narrow?.62:1.07;
            double x=p.x+Math.rint(8*r*Math.cos(a))/8,z=p.z+Math.rint(8*r*Math.sin(a))/8;
            double y=p.y+.15+((i%(count/2))*.12);
            level.sendParticles(color,x,y,z,1,0,0,0,0);
        }
        level.sendParticles(ParticleTypes.END_ROD,p.x,p.y+.64,p.z,9,.34,.25,.34,.022);
    }

    private static void sound(ServerLevel level,BlockPos pos,SoundEvent sound,float pitch){
        level.playSound(null,pos,sound,SoundSource.BLOCKS,.72f,pitch);
    }

    private RegionEffects(){}
}
