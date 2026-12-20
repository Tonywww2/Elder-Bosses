package com.tonywww.elder_bosses.client.vfx;

import com.mojang.blaze3d.vertex.*;
import com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalDouble;

/** Nearby, terrain-projected arena edge; uses vanilla lines and never draws a fog volume. */
public final class ClientConsortArenaOutline {
    private static final RenderType BACKDROP=LineType.material("backdrop",5);
    private static final RenderType OUTLINE=LineType.material("outline",2.5);
    private static final Map<Integer,State> ARENAS=new LinkedHashMap<>();
    private static Object level;
    private static long lastTick=Long.MIN_VALUE;
    private static final int MAX_ARENAS=4,SURFACE_REFRESH_TICKS=10;
    private static final double SURFACE_OFFSET=.045;

    private static final class State {
        final PromisedConsortEntity boss;
        CompoundTag tag;
        PromisedConsortArenaBoundary boundary;
        Vec3[] points,surfaces;
        long[] refreshAt;
        float[] visible;
        boolean active;
        double changedAt;
        float start;
        State(PromisedConsortEntity boss) {this.boss=boss;}
        float alpha(double now) {return PromisedConsortArenaBoundary.opacity(start,now-changedAt,active);}
        void active(boolean value,double now) {
            if(value==active) return;
            start=alpha(now);changedAt=now;active=value;
        }
        void boundary(CompoundTag value) {
            tag=value;boundary=PromisedConsortArenaBoundary.read(value);points=boundary.outline();
            surfaces=new Vec3[points.length];refreshAt=new long[points.length];visible=new float[points.length];
            java.util.Arrays.fill(refreshAt,Long.MIN_VALUE);
        }
        void prepare(Vec3 player,Vec3 view,long tick,float alpha,double renderDistanceSquared) {
            var mc=Minecraft.getInstance();var world=mc.level;
            for(int i=0;i<points.length-1;i++) {
                visible[i]=0;
                // Only sample the nearby arc, never query every column of the arena each frame.
                if(points[i].subtract(player).horizontalDistanceSqr()>=
                        PromisedConsortArenaBoundary.ARC_HIDE_DISTANCE*PromisedConsortArenaBoundary.ARC_HIDE_DISTANCE) continue;
                if(tick>=refreshAt[i]) {
                    refreshAt[i]=tick+SURFACE_REFRESH_TICKS;surfaces[i]=null;
                    if(world.hasChunkAt(BlockPos.containing(points[i]))) {
                        var hit=world.clip(new ClipContext(points[i].add(0,12,0),points[i].add(0,-16,0),
                                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
                        if(hit.getType()==HitResult.Type.BLOCK) surfaces[i]=hit.getLocation().add(0,SURFACE_OFFSET,0);
                    }
                }
                if(surfaces[i]!=null && surfaces[i].distanceToSqr(view)<=renderDistanceSquared)
                    visible[i]=alpha*PromisedConsortArenaBoundary.pointOpacity(player,surfaces[i]);
            }
            int last=points.length-1;surfaces[last]=surfaces[0];visible[last]=visible[0];
        }
    }
    private ClientConsortArenaOutline() {}
    public static boolean hasEffects() { return !ARENAS.isEmpty(); }
    public static void clear() {ARENAS.clear();level=null;lastTick=Long.MIN_VALUE;}
    public static void tick() {
        var mc=Minecraft.getInstance();
        if(level!=mc.level) {clear();level=mc.level;}
        if(mc.level==null || !ElderBossesCommonConfig.VALUES.indicators().enabled()) {ARENAS.clear();return;}
        long now=mc.level.getGameTime();if(lastTick==now) return;lastTick=now;
        for(var entity:ClientBossRenderIndex.sources()) {
            if(entity instanceof PromisedConsortEntity boss && !boss.arenaBoundary().isEmpty() && boss.isAlive()
                    && PromisedConsortArenaBoundary.active(boss.combatState()) && ARENAS.size()<MAX_ARENAS && !ARENAS.containsKey(boss.getId()))
                ARENAS.put(boss.getId(),new State(boss));
        }
        var iterator=ARENAS.values().iterator();
        while(iterator.hasNext()) {
            State state=iterator.next();var boss=state.boss;
            CompoundTag tag=boss.arenaBoundary();
            boolean active=boss.level()==mc.level && !boss.isRemoved() && boss.isAlive() && !tag.isEmpty()
                    && PromisedConsortArenaBoundary.active(boss.combatState());
            if(active && tag!=state.tag) state.boundary(tag);
            state.active(active,now);
            if(!active && state.alpha(now)<=0) iterator.remove();
        }
    }
    public static void render(PoseStack poses,Camera camera,long tick,float partial) {
        tick();var mc=Minecraft.getInstance();
        if(ARENAS.isEmpty() || mc.player==null) return;
        Vec3 player=mc.player.getPosition(partial),view=camera.getPosition();
        double now=tick+partial;
        var buffers=mc.renderBuffers().bufferSource();
        double renderDistance=ElderBossesCommonConfig.VALUES.indicators().renderDistance();
        for(State state:ARENAS.values()) {
            if(ClientArenaExitWarning.active(state.boss.getUUID())) continue;
            var boundary=state.boundary;if(boundary==null) continue;
            float alpha=state.alpha(now)*boundary.proximityOpacity(player);
            if(alpha<=.002) continue;
            state.prepare(player,view,tick,alpha,renderDistance*renderDistance);
            var center=boundary.center();
            poses.pushPose();poses.translate(center.x-view.x,center.y-view.y,center.z-view.z);
            try {
                draw(buffers.getBuffer(BACKDROP),poses.last(),state,44,34,20,.8f);
                buffers.endBatch(BACKDROP);
                draw(buffers.getBuffer(OUTLINE),poses.last(),state,232,211,156,1);
                buffers.endBatch(OUTLINE);
            } finally {poses.popPose();}
        }
    }
    private static void draw(VertexConsumer consumer,PoseStack.Pose pose,State state,int red,int green,int blue,float opacity) {
        var center=state.boundary.center();
        for(int i=0;i<state.surfaces.length-1;i++) {
            Vec3 from=state.surfaces[i],to=state.surfaces[i+1];
            if(from==null || to==null || Math.max(state.visible[i],state.visible[i+1])<=.002) continue;
            if ((i & 7)==0 && state.visible[i]>.002) {
                Vec3 inward=new Vec3(center.x-from.x,0,center.z-from.z).normalize();
                Vec3 end=from.add(inward.scale((i & 15)==0?.54:.30));
                int alpha=Math.round(220*opacity*state.visible[i]);
                PlatformVertexConsumer.addPositionColorNormal(consumer,pose,(float)(from.x-center.x),(float)(from.y-center.y),(float)(from.z-center.z),
                        red,green,blue,alpha,(float)inward.x,0,(float)inward.z);
                PlatformVertexConsumer.addPositionColorNormal(consumer,pose,(float)(end.x-center.x),(float)(end.y-center.y),(float)(end.z-center.z),
                        red,green,blue,alpha/2,(float)inward.x,0,(float)inward.z);
            }
            Vec3 direction=to.subtract(from).normalize();
            PlatformVertexConsumer.addPositionColorNormal(consumer,pose,(float)(from.x-center.x),(float)(from.y-center.y),(float)(from.z-center.z),
                    red,green,blue,Math.round(255*opacity*state.visible[i]),(float)direction.x,(float)direction.y,(float)direction.z);
            PlatformVertexConsumer.addPositionColorNormal(consumer,pose,(float)(to.x-center.x),(float)(to.y-center.y),(float)(to.z-center.z),
                    red,green,blue,Math.round(255*opacity*state.visible[i+1]),(float)direction.x,(float)direction.y,(float)direction.z);
        }
    }
    private static final class LineType extends RenderType {
        private LineType() {super("unused",DefaultVertexFormat.POSITION_COLOR_NORMAL,VertexFormat.Mode.LINES,4096,false,false,()->{},()->{});}
        static RenderType material(String layer,double width) {
            return create("elder_bosses_arena_"+layer,DefaultVertexFormat.POSITION_COLOR_NORMAL,VertexFormat.Mode.LINES,4096,false,false,
                    CompositeState.builder().setShaderState(RENDERTYPE_LINES_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE)
                            .setLineState(new LineStateShard(OptionalDouble.of(width))).createCompositeState(false));
        }
    }
}
