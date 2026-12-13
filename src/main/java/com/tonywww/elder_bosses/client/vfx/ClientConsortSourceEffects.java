package com.tonywww.elder_bosses.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import java.util.*;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Block fragments, bloodflame and gravity share the source visual clock and anchors. */
public final class ClientConsortSourceEffects {
    static final float GRAVITY_INTENSITY=.85F;
    private static final Set<Integer> BLOOD=Set.of(4080,652220,652222,652223);
    private static final Map<String,Long> BURSTS=new HashMap<>();
    private static Object levelIdentity;
    private static long lastTick=Long.MIN_VALUE;
    public static boolean replaced(int fxr) {return BLOOD.contains(fxr) || PromisedConsortSourceFfx.isGravity(fxr);}
    static boolean gravityVisual(int id) {return PromisedConsortSourceFfx.isGravity(id) && id!=652286;}
    static boolean gravityBlade(int id) {return id==652210 || id==652225;}
    static float gravityFade(CompoundTag tag,double worldMicros) {
        return (float)PromisedConsortSourceFfx.gravityOpacity(tag.getLong("Born"),tag.getLong("Stop"),worldMicros);
    }
    static float gravitySkillIntensity(PromisedConsortEntity boss,CompoundTag tag) {
        var playback=boss.sourcePlayback();
        int tae=playback==null?0:playback.actor().taeId();
        return PromisedConsortSourceFfx.gravitySkillIntensity(tae,tag.getInt("FXR"));
    }
    static Vec3 gravityPoint(CompoundTag tag,double worldMicros) {
        double elapsed=Math.max(0,worldMicros-tag.getLong("At"))/1_000_000;
        return point(tag).add(tag.getFloat("VX")*elapsed,tag.getFloat("VY")*elapsed,tag.getFloat("VZ")*elapsed);
    }
    public static void tick() {
        var mc=Minecraft.getInstance();
        if(mc.level!=levelIdentity) {BURSTS.clear();lastTick=Long.MIN_VALUE;levelIdentity=mc.level;}
        if(mc.level==null || mc.player==null || mc.isPaused()) return;
        long tick=mc.level.getGameTime();if(tick==lastTick) return;lastTick=tick;BURSTS.values().removeIf(end->end<tick);
        var config=ElderBossesCommonConfig.VALUES.skillVfx();if(!config.enabled()) return;
        for(var boss:ClientBossRenderIndex.nearbyConsorts(mc.player.getBoundingBox().inflate(config.renderDistance()))) {
            int budget=Math.min(64,config.particleBudgetPerBossPerTick());var list=boss.sourceVisuals().getList("Instances",Tag.TAG_COMPOUND);
            for(int index=0;index<list.size() && budget>0;index++) {
                var tag=list.getCompound(index);int id=tag.getInt("FXR");if(!replaced(id)) continue;
                double age=(tick*50_000-tag.getLong("Born"))/1_000_000.0;if(age<0) continue;
                long stop=tag.getLong("Stop");if(stop!=Long.MAX_VALUE && tick*50_000-stop>900_000) continue;
                Vec3 p=gravityPoint(tag,tick*50_000);if(p.distanceToSqr(mc.player.position())>config.renderDistance()*config.renderDistance()) continue;
                boolean burst=id==4080 || id==652222 || id==652286;
                if(burst) {
                    String key=boss.getId()+":"+id+":"+tag.getLong("Born")+":"+p;
                    if(age>.8 || BURSTS.putIfAbsent(key,tick+40)!=null) continue;
                }
                int count=Math.min(budget,id==4080?(int)boss.sourceConfig().number("visuals.bleed_burst_particles"):burst?20:BLOOD.contains(id)?(int)boss.sourceConfig().number("visuals.bloodflame_particles_per_tick"):4);budget-=count;
                var random=new Random(boss.getId()*31L+tick*17+index);
                float fade=gravityVisual(id)?gravityFade(tag,tick*50_000)*gravitySkillIntensity(boss,tag):1;
                for(int n=0;n<count;n++) {
                    if(fade<1 && random.nextFloat()>=fade) continue;
                    double angle=random.nextDouble()*Math.PI*2,radius=burst?random.nextDouble()*.8:random.nextDouble()*.35;
                    Vec3 location=p.add(Math.cos(angle)*radius,random.nextDouble()*.5,Math.sin(angle)*radius);
                    ParticleOptions type=id==4080?new BlockParticleOption(ParticleTypes.BLOCK,Blocks.REDSTONE_BLOCK.defaultBlockState()):
                            id==652286?new BlockParticleOption(ParticleTypes.BLOCK,Blocks.CRYING_OBSIDIAN.defaultBlockState()):
                            id==652220?(n%3==0?ParticleTypes.SMOKE:ParticleTypes.CRIMSON_SPORE):
                            BLOOD.contains(id)?(n%3==0?ParticleTypes.SMOKE:ParticleTypes.SMALL_FLAME):ParticleTypes.PORTAL;
                    mc.level.addParticle(type,location.x,location.y,location.z,Math.cos(angle)*.06,.03+random.nextDouble()*.08,Math.sin(angle)*.06);
                }
            }
        }
    }
    public static void render(PoseStack poses,Camera camera,long tick,float partial) {
        var mc=Minecraft.getInstance();var config=ElderBossesCommonConfig.VALUES.skillVfx();
        if(mc.level==null || !config.enabled()) return;
        Vec3 view=camera.getPosition();double time=tick+partial;var buffers=mc.renderBuffers().bufferSource();
        poses.pushPose();poses.translate(-view.x,-view.y,-view.z);
        try {
            for(var boss:ClientBossRenderIndex.nearbyConsorts(new AABB(view,view).inflate(config.renderDistance()))) {
                var list=boss.sourceVisuals().getList("Instances",Tag.TAG_COMPOUND);int count=0;
                int limit=Math.min(12,config.particleBudgetPerBossPerTick());
                for(int i=0;i<list.size() && count<limit;i++) {
                    var tag=list.getCompound(i);int id=tag.getInt("FXR");if(id==652220 || id==652223) {
                        Vec3 origin=point(tag);
                        if(origin.distanceToSqr(view)<=config.renderDistance()*config.renderDistance()
                                && bloodSeam(poses,buffers,view,origin,tag,time,id==652223)) count++;
                        continue;
                    }
                    if(!gravityVisual(id)) continue;
                    float strength=gravityFade(tag,time*50_000)*GRAVITY_INTENSITY*gravitySkillIntensity(boss,tag);if(strength<=0) continue;
                    Vec3 p=gravityPoint(tag,time*50_000);
                    if(p.distanceToSqr(view)>config.renderDistance()*config.renderDistance()) continue;count++;
                    boolean rock=id==652285;
                    if(rock && (tag.getLong("Stop")==Long.MAX_VALUE || time*50_000<tag.getLong("Stop"))) {
                        float size=(float)boss.sourceConfig().number("visuals.meteor_size")*.68F;
                        float spin=(float)((time-tag.getLong("Born")/50_000.0)*.047 + tag.getLong("VisualId")%37*1.73);
                        poses.pushPose();
                        try {
                            poses.translate(p.x,p.y,p.z);
                            poses.mulPose(new org.joml.Quaternionf().rotationXYZ(spin*.72F,spin,.42F));
                            poses.scale(size,size*.87F,size*.94F);
                            poses.translate(-.5,-.5,-.5);
                            mc.getBlockRenderer().renderSingleBlock(Blocks.CRYING_OBSIDIAN.defaultBlockState(),poses,buffers,
                                    15728880,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
                        } finally { poses.popPose(); }
                    }
                    if(!ConsortEnergyShader.ready()) continue;
                    float clock=(float)(time/20%1200)+boss.getId()*.137F+i*.713F;
                    ConsortEnergyShader.configure(4,clock,0,0);var consumer=buffers.getBuffer(ConsortEnergyShader.ENERGY);
                    if(rock) ClientConsortEnergyRenderer.rockAura(consumer,poses.last(),p,view,time,false,boss.sourceConfig().number("visuals.meteor_size"),strength*(float)(boss.sourceConfig().number("visuals.gravity_strength_multiplier")/1.5));
                    else {
                        boolean blade=gravityBlade(id);
                        double radius=(blade?.9:id==652211?3.2:2.6)*boss.sourceConfig().number("visuals.gravity_size_multiplier");
                        float brightness=(float)(boss.sourceConfig().number("visuals.gravity_strength_multiplier")/1.5);
                        ClientConsortEnergyRenderer.gravityAura(consumer,poses.last(),p,view,time+i*13.7,radius,blade?radius*.65:radius,
                                Math.min(1,.20F*strength*brightness));
                    }
                    buffers.endBatch(ConsortEnergyShader.ENERGY);
                    if(rock && new Vec3(tag.getFloat("VX"),tag.getFloat("VY"),tag.getFloat("VZ")).lengthSqr()>.01) {
                        Vec3 v=new Vec3(tag.getFloat("VX"),tag.getFloat("VY"),tag.getFloat("VZ")).normalize();
                        double size=boss.sourceConfig().number("visuals.meteor_size")/1.35;
                        ConsortEnergyShader.configure(4,clock,0,0);ClientConsortEnergyRenderer.ribbon(buffers.getBuffer(ConsortEnergyShader.ENERGY),poses.last(),p.subtract(v.scale(2.4*size)),p,.35*size,0x9523EE,.22F*strength);buffers.endBatch(ConsortEnergyShader.ENERGY);
                    }
                }
            }
        } finally {poses.popPose();}
    }
    private static boolean bloodSeam(PoseStack poses,net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers,
            Vec3 view,Vec3 origin,CompoundTag tag,double time,boolean ignite) {
        if(!ConsortEnergyShader.ready()) return false;
        double age=time-tag.getLong("Born")/50_000.0;
        double life=ignite?8:19;
        if(age<0 || age>=life) return false;
        Vec3 facing=new Vec3(tag.getFloat("DX"),0,tag.getFloat("DZ")).normalize();
        if(facing.lengthSqr()<.01) return false;
        Vec3 across=new Vec3(facing.z,0,-facing.x);
        float fade=(float)Math.min(1,(life-age)/(ignite?5:7));
        double span=ignite?2.6:1.9;
        ConsortEnergyShader.configure(18,0,0,0);
        var out=buffers.getBuffer(ConsortEnergyShader.ENERGY);
        for(int i=0;i<11;i++) {
            if(i==3 || i==8 || (!ignite && i>age*4+1)) continue;
            double x=(i-5)/5.5;
            double lift=.23*(1-x*x)+((i*7)%5)*.035;
            Vec3 a=origin.add(across.scale((x-.09)*span)).add(0,lift-x*.38,0);
            Vec3 b=a.add(across.scale(span*.17)).add(0,i%2==0?.035:-.11,0);
            MaleniaEffectGeometry.band(out,poses.last(),a,b,view,ignite?.115:.062,0x771D34,.85F*fade);
            if(ignite) {
                MaleniaEffectGeometry.band(out,poses.last(),a,b,view,.048,0xFF9A44,fade);
                Vec3 tip=b.add(across.scale(.13)).add(0,(.35+(i%3)*.14)*fade,0);
                MaleniaEffectGeometry.band(out,poses.last(),b,tip,view,.065,0xD44231,.78F*fade);
            }
        }
        buffers.endBatch(ConsortEnergyShader.ENERGY);
        return true;
    }

    private static Vec3 point(CompoundTag tag) {return new Vec3(tag.getDouble("X"),tag.getDouble("Y"),tag.getDouble("Z"));}
    private ClientConsortSourceEffects() {}
}
