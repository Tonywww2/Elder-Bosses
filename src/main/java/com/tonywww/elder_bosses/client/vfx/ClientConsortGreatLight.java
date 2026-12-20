package com.tonywww.elder_bosses.client.vfx;

import com.mojang.blaze3d.vertex.*;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortCombatState;
import com.tonywww.elder_bosses.boss.promisedconsort.source.*;
import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** A single continuously sampled cast, independent of decoration budgets and packet interpolation. */
public final class ClientConsortGreatLight {
    private static final RenderType MATERIAL=ColumnType.material();
    private record Key(int boss,long id,long born) {}
    private static final Map<Key,Cast> CASTS=new HashMap<>();
    private static Object level;
    private static final double[] X=new double[33],Z=new double[33];
    static {for(int i=0;i<=32;i++) {double angle=i*Math.PI/16;X[i]=Math.cos(angle);Z[i]=Math.sin(angle);}}
    private record Cast(PromisedConsortEntity boss,long id,long born,long stop,Vec3 floor,PromisedConsortSourcePlayback clock,
                        boolean rain,net.minecraft.nbt.CompoundTag source) {
        long elapsed(double tick) {return clock.sourceMicros(Math.round(tick*50_000))-clock.sourceMicros(born);}
        PromisedConsortGreatLight.Phase phase(double tick) {
            return rain?PromisedConsortGreatLight.rainSample(boss.sourceConfig(),elapsed(tick)):PromisedConsortGreatLight.sample(boss.sourceConfig(),elapsed(tick));
        }
    }
    private ClientConsortGreatLight() {}
    public static boolean hasEffects() { return !CASTS.isEmpty(); }
    public static void remove(int entityId) { CASTS.keySet().removeIf(key -> key.boss()==entityId); }
    public static void clear() {CASTS.clear();level=null;}
    private static List<Cast> casts(double now,double distance) {
        var mc=Minecraft.getInstance();
        if(level!=mc.level) {clear();level=mc.level;}
        if(mc.level==null || mc.player==null) return List.of();
        var result=new ArrayList<Cast>();var live=new HashSet<Key>();int bosses=0;
        for(var entity:ClientBossRenderIndex.sources()) {
            if(!(entity instanceof PromisedConsortEntity boss) || !boss.isAlive() || boss.isRemoved()
                    || boss.combatState()==PromisedConsortCombatState.DORMANT
                    || boss.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())>distance*distance) continue;
            var instances=boss.sourceVisuals().getList("Instances",Tag.TAG_COMPOUND);
            int before=result.size();
            for(int i=0;i<instances.size();i++) {
                var tag=instances.getCompound(i);
                boolean rain=tag.contains("LightRainClock",Tag.TAG_COMPOUND);
                if((!rain && !tag.contains("GreatLightClock",Tag.TAG_COMPOUND)) || now*50_000<tag.getLong("Born") || now*50_000>=tag.getLong("Stop")) continue;
                long id=tag.getLong("VisualId"),born=tag.getLong("Born");var key=new Key(boss.getId(),id,born);var cast=CASTS.get(key);
                if(cast==null || cast.boss()!=boss || cast.source()!=tag) {
                    cast=new Cast(boss,id,born,tag.getLong("Stop"),new Vec3(tag.getDouble("X"),tag.getDouble("Y"),tag.getDouble("Z")),
                            PromisedConsortSourcePlayback.decode(tag.getCompound(rain?"LightRainClock":"GreatLightClock")),rain,tag);
                    CASTS.put(key,cast);
                }
                live.add(key);result.add(cast);
            }
            if(result.size()>before && ++bosses>=4) break;
        }
        CASTS.keySet().retainAll(live);return result;
    }
    public static List<IndicatorSnapshotPacket> indicators(long tick,float partial,double distance) {
        var result=new ArrayList<IndicatorSnapshotPacket>();double now=tick+partial;
        for(var cast:casts(now,distance)) {
            var phase=cast.phase(now);if(!phase.visible() || phase.warningRadius()<=0) continue;
            var timing=PromisedConsortGreatLight.timing(cast.boss().sourceConfig());
            long start=(cast.born()+49_999)/50_000;
            long active=(cast.clock().worldAtSource(cast.clock().sourceMicros(cast.born())+(cast.rain()?PromisedConsortGreatLight.rainWarning(cast.boss().sourceConfig()):timing.rise()))+49_999)/50_000;
            long end=(cast.stop()+49_999)/50_000;Vec3 point=cast.floor();
            active=Math.max(start,active);
            end=Math.max(active+1,end);
            String id="source_great_light:"+cast.id();
            var center=new IndicatorSnapshotPacket.Point(point.x,point.y,point.z);
            boolean growing=phase.stage()==PromisedConsortGreatLight.Stage.GROW;
            // Keep the same timed disk from the first warning through impact for both column sizes.
            var state=!phase.damaging()?IndicatorSnapshotPacket.IndicatorState.IMMINENT
                    :growing?IndicatorSnapshotPacket.IndicatorState.ACTIVE:IndicatorSnapshotPacket.IndicatorState.PERSISTENT;
            float radius=(float)(phase.damaging()?phase.radius():phase.warningRadius());
            result.add(new IndicatorSnapshotPacket(cast.boss().getId(),id,
                    IndicatorSnapshotPacket.SegmentSlot.CURRENT,IndicatorSnapshotPacket.StyleRole.HOLY_IVORY,IndicatorSnapshotPacket.Semantic.HOLY,
                    state,IndicatorSnapshotPacket.ShapeType.CIRCLE,center,0,List.of(radius),List.of(),start,start,active,end,false));
            // During expansion the leading edge is an outline only, sharing the original impact time.
            if(growing && phase.warningRadius()-phase.radius()>.18) {
                result.add(new IndicatorSnapshotPacket(cast.boss().getId(),id+":front",
                        IndicatorSnapshotPacket.SegmentSlot.NEXT,
                        IndicatorSnapshotPacket.StyleRole.HOLY_IVORY,IndicatorSnapshotPacket.Semantic.HOLY,
                        IndicatorSnapshotPacket.IndicatorState.IMMINENT,IndicatorSnapshotPacket.ShapeType.CIRCLE,center,0,
                        List.of((float)phase.warningRadius()),List.of(),start,start,active,end,false));
            }
        }
        return result;
    }
    public static void render(PoseStack poses,Camera camera,long tick,float partial) {
        var config=ElderBossesCommonConfig.VALUES.skillVfx();if(!config.enabled()) return;
        var mc=Minecraft.getInstance();if(mc.level==null) return;
        var buffers=mc.renderBuffers().bufferSource();double now=tick+partial;Vec3 view=camera.getPosition();boolean drawn=false;
        for(var cast:casts(now,config.renderDistance())) {
            var phase=cast.phase(now);if(!phase.visible() || phase.alpha()<=0 || phase.radius()<=0) continue;
            var settings=PromisedConsortHolyColumns.settings(cast.boss().sourceConfig(),
                    cast.rain()?"impact":"great_light");
            poses.pushPose();poses.translate(cast.floor().x-view.x,cast.floor().y-view.y+.035,cast.floor().z-view.z);
            try {
                var consumer=buffers.getBuffer(MATERIAL);
                drawn=true;
                Vec3 local=new Vec3(0,cast.rain()?PromisedConsortGreatLight.rainAltitude(cast.boss().sourceConfig(),cast.elapsed(now)):0,0);
                cylinder(consumer,poses.last(),local,phase.radius(),phase.height(),0xFFE5A0,phase.alpha());
                cylinder(consumer,poses.last(),local.add(0,.004,0),phase.radius()*settings.innerRatio(),phase.height(),0xFFFBE9,phase.alpha());
            } finally {poses.popPose();}
        }
        if(drawn) buffers.endBatch(MATERIAL);
    }
    private static void cylinder(VertexConsumer consumer,PoseStack.Pose pose,Vec3 p,double radius,double height,int color,double alpha) {
        for(int i=0;i<32;i++) {
            double ax=p.x+X[i]*radius,az=p.z+Z[i]*radius,bx=p.x+X[i+1]*radius,bz=p.z+Z[i+1]*radius;
            vertex(consumer,pose,ax,p.y,az,color,alpha);vertex(consumer,pose,bx,p.y,bz,color,alpha);
            vertex(consumer,pose,bx,p.y+height,bz,color,alpha);vertex(consumer,pose,ax,p.y+height,az,color,alpha);
            vertex(consumer,pose,p.x,p.y+height,p.z,color,alpha);vertex(consumer,pose,ax,p.y+height,az,color,alpha);
            vertex(consumer,pose,bx,p.y+height,bz,color,alpha);vertex(consumer,pose,p.x,p.y+height,p.z,color,alpha);
        }
    }
    private static void vertex(VertexConsumer consumer,PoseStack.Pose pose,double x,double y,double z,int color,double alpha) {
        PlatformVertexConsumer.addPositionColor(consumer,pose,(float)x,(float)y,(float)z,color>>16&255,color>>8&255,color&255,(int)Math.round(alpha*255));
    }
    private static final class ColumnType extends RenderType {
        private ColumnType() {super("unused",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,32768,false,false,()->{},()->{});}
        static RenderType material() {
            return create("elder_bosses_great_light",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,32768,false,false,
                    CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
    }
}
