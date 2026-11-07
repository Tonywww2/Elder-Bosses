package com.tonywww.elder_bosses.platforms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.client.vfx.GreatRuneEnergyMesh;
import com.tonywww.elder_bosses.item.GreatRune;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Rune geometry and one-frame world captures, with no Curios class dependency. */
public final class GreatRuneHaloRenderer {
    private static final int BASE_COLOR=0xF4CE66,GLOW_COLOR=0xDAAA3C,HIGHLIGHT_COLOR=0xFFF0B8;
    private static final float[] ENERGY_CORNERS = new float[GreatRuneEnergyMesh.FLOATS];
    private static final Map<Integer,Frame> FRAMES = new LinkedHashMap<>();
    private static final Deque<List<GuiFrame>> GUI_FRAMES = new ArrayDeque<>();
    private record Frame(LivingEntity owner, Matrix4f viewPose, List<GreatRune> active, float age) {}
    private record GuiFrame(Matrix4f viewPose, List<GreatRune> active, float age) {}
    private GreatRuneHaloRenderer() {}

    /** A layer's caller may still hold an entity-format consumer. Never change its fallback builder. */
    private static final class DirectBuffers {
        static final MultiBufferSource.BufferSource SOURCE=create();
        static final MultiBufferSource GUI_SOURCE=type->SOURCE.getBuffer(type==GreatRuneHaloRenderType.HALO
                ?GreatRuneHaloRenderType.GUI_HALO:type==GreatRuneHaloRenderType.ENERGY
                ?GreatRuneHaloRenderType.GUI_ENERGY:type);
        private static MultiBufferSource.BufferSource create() {
            //? if forge {
            var fixed=new LinkedHashMap<net.minecraft.client.renderer.RenderType,com.mojang.blaze3d.vertex.BufferBuilder>();
            fixed.put(GreatRuneHaloRenderType.HALO,new com.mojang.blaze3d.vertex.BufferBuilder(65536));
            fixed.put(GreatRuneHaloRenderType.ENERGY,new com.mojang.blaze3d.vertex.BufferBuilder(65536));
            fixed.put(GreatRuneHaloRenderType.GUI_HALO,new com.mojang.blaze3d.vertex.BufferBuilder(65536));
            fixed.put(GreatRuneHaloRenderType.GUI_ENERGY,new com.mojang.blaze3d.vertex.BufferBuilder(65536));
            return MultiBufferSource.immediateWithBuffers(fixed,new com.mojang.blaze3d.vertex.BufferBuilder(256));
            //?} else {
            /*var fixed=new LinkedHashMap<net.minecraft.client.renderer.RenderType,com.mojang.blaze3d.vertex.ByteBufferBuilder>();
            fixed.put(GreatRuneHaloRenderType.HALO,new com.mojang.blaze3d.vertex.ByteBufferBuilder(65536));
            fixed.put(GreatRuneHaloRenderType.ENERGY,new com.mojang.blaze3d.vertex.ByteBufferBuilder(65536));
            fixed.put(GreatRuneHaloRenderType.GUI_HALO,new com.mojang.blaze3d.vertex.ByteBufferBuilder(65536));
            fixed.put(GreatRuneHaloRenderType.GUI_ENERGY,new com.mojang.blaze3d.vertex.ByteBufferBuilder(65536));
            return MultiBufferSource.immediateWithBuffers(fixed,new com.mojang.blaze3d.vertex.ByteBufferBuilder(256));
            *///?}
        }
    }

    public static void drawDirect(PoseStack.Pose pose,List<GreatRune> active,float age) {
        var frame=new GuiFrame(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.pose()),active,age);
        if(!GUI_FRAMES.isEmpty()) GUI_FRAMES.peek().add(frame);
        else renderGuiFrames(List.of(frame));
    }

    public static void clear() { FRAMES.clear();GUI_FRAMES.clear(); }

    public static boolean hasCaptured() { return !FRAMES.isEmpty(); }

    public static void beginGui() { GUI_FRAMES.push(new ArrayList<>()); }
    public static void endGui() { if(!GUI_FRAMES.isEmpty()) GUI_FRAMES.pop(); }

    /** InventoryScreen has now submitted the skin, armor and other entity layers to depth. */
    public static void renderGui() {
        if(GUI_FRAMES.isEmpty()) return;
        var frames=GUI_FRAMES.peek();
        try {if(!frames.isEmpty()) renderGuiFrames(frames);}
        finally {frames.clear();}
    }

    private static void renderGuiFrames(List<GuiFrame> frames) {
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),write=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int function=GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        var modelView=RenderSystem.getModelViewStack();
        //? if forge {
        modelView.pushPose();modelView.setIdentity();
        //?} else {
        /*modelView.pushMatrix();modelView.identity();
        *///?}
        RenderSystem.applyModelViewMatrix();
        var poses=new PoseStack();var buffers=DirectBuffers.SOURCE;
        try {
            for(var frame:frames) {
                poses.last().pose().set(frame.viewPose());
                draw(poses.last(),DirectBuffers.GUI_SOURCE,frame.active(),frame.age());
            }
        } finally {
            // Keep the captured matrix active until our own batches are submitted.
            // Never flush the caller's entity buffers from inside a Curios layer.
            try {
                buffers.endBatch(GreatRuneHaloRenderType.GUI_HALO);
                buffers.endBatch(GreatRuneHaloRenderType.GUI_ENERGY);
            } finally {
                //? if forge {
                modelView.popPose();
                //?} else {
                /*modelView.popMatrix();
                *///?}
                RenderSystem.applyModelViewMatrix();
                RenderSystem.depthFunc(function);RenderSystem.depthMask(write);
                if(depth) RenderSystem.enableDepthTest();else RenderSystem.disableDepthTest();
            }
        }
    }

    public static void capture(LivingEntity owner, PoseStack.Pose pose, List<GreatRune> active, float age) {
        // Forge stores camera rotation in the pose; NeoForge also uses RenderSystem's model-view.
        // Combining the actual matrices here preserves either layout and the animated torso pose.
        FRAMES.put(owner.getId(),new Frame(owner,new Matrix4f(RenderSystem.getModelViewMatrix())
                .mul(pose.pose()),active,age));
    }

    public static void renderCaptured() {
        if (FRAMES.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || ClientShaderWorldPass.renderingShadow()) { clear(); return; }
        var modelView=RenderSystem.getModelViewStack();
        // Captures already include the original model-view, so replay with an identity uniform.
        //? if forge {
        modelView.pushPose();modelView.setIdentity();
        //?} else {
        /*modelView.pushMatrix();modelView.identity();
        *///?}
        RenderSystem.applyModelViewMatrix();
        var poses=new PoseStack();var buffers=DirectBuffers.SOURCE;
        try {
            for (var frame:FRAMES.values()) {
                if (frame.owner().isRemoved() || frame.owner().level()!=mc.level || frame.owner().isInvisible()) continue;
                poses.last().pose().set(frame.viewPose());
                draw(poses.last(),buffers,frame.active(),frame.age());
            }
            // Flush only these materials, while the captured matrix space is still active.
            buffers.endBatch(GreatRuneHaloRenderType.HALO);
            buffers.endBatch(GreatRuneHaloRenderType.ENERGY);
        } finally {
            clear();
            //? if forge {
            modelView.popPose();
            //?} else {
            /*modelView.popMatrix();
            *///?}
            RenderSystem.applyModelViewMatrix();
        }
    }

    public static void draw(PoseStack.Pose pose, MultiBufferSource buffers, List<GreatRune> active, float age) {
        var vertices = buffers.getBuffer(GreatRuneHaloRenderType.HALO);
        int index = 0;
        for (var rune : active) {
            double r = .58 + index * .13;
            int alpha = (int) (150 + 45 * Math.sin(age * .04 + index));
            ring(vertices, pose, r, .011, age * .004 * (index % 2 == 0 ? 1 : -1), BASE_COLOR, alpha);
            ring(vertices, pose, r, .038, 0, GLOW_COLOR, 26);
            ring(vertices, pose, r - .05, .003, 0, HIGHLIGHT_COLOR, 100);
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6 + age * .002;
                line(vertices, pose, Math.cos(a) * (r - .03), Math.sin(a) * (r - .03), Math.cos(a) * (r + .03), Math.sin(a) * (r + .03), .006, BASE_COLOR, 180);
            }
            sigil(vertices, pose, rune, alpha);
            for (int i = 0; i < 6; i++) {
                double a = age * .014 + i * Math.PI / 3 + index;
                double px = Math.cos(a) * r, py = Math.sin(a) * r;
                line(vertices, pose, px - .012, py, px + .012, py, .012, HIGHLIGHT_COLOR, 170);
            }
            index++;
        }
        if (GreatRuneHaloRenderType.energyReady()) energyRing(buffers.getBuffer(GreatRuneHaloRenderType.ENERGY),
                pose, .78 + (active.size() - 1) * .13, age);
    }
    /** A soft, volumetric envelope for shader-drawn plasma; it has no solid outline. */
    private static void energyRing(VertexConsumer v, PoseStack.Pose p, double radius, float age) {
        GreatRuneEnergyMesh.write(radius, age, ENERGY_CORNERS);
        for(int i=0;i<GreatRuneEnergyMesh.SEGMENTS;i++) {
            for(int side=0;side<GreatRuneEnergyMesh.SIDES;side++) {
                int a=(i*(GreatRuneEnergyMesh.SIDES+1)+side)*GreatRuneEnergyMesh.STRIDE;
                int b=a+(GreatRuneEnergyMesh.SIDES+1)*GreatRuneEnergyMesh.STRIDE;
                energyVertex(v,p,a);energyVertex(v,p,b);
                energyVertex(v,p,b+GreatRuneEnergyMesh.STRIDE);energyVertex(v,p,a+GreatRuneEnergyMesh.STRIDE);
            }
        }
    }
    private static void energyVertex(VertexConsumer v,PoseStack.Pose p,int at) {
        PlatformVertexConsumer.addPositionColorUv(v,p,ENERGY_CORNERS[at],ENERGY_CORNERS[at+1],
                ENERGY_CORNERS[at+2],255,255,255,160,ENERGY_CORNERS[at+3],ENERGY_CORNERS[at+4]);
    }
    private static void sigil(VertexConsumer v, PoseStack.Pose p, GreatRune rune, int alpha) {
        int c = BASE_COLOR;
        line(v, p, 0, -.42, 0, .40, .01, c, alpha);
        if (rune == GreatRune.MIQUELLA) {
            line(v,p,-.22,-.28,.22,-.28,.01,c,alpha); line(v,p,0,.1,-.2,.32,.01,c,alpha); line(v,p,0,.1,.2,.32,.01,c,alpha);
        } else if (rune == GreatRune.RADAHN) {
            ring(v,p,.27,.006,0,c,alpha); line(v,p,-.25,.33,.25,.33,.01,c,alpha);
        } else {
            for (int side : new int[]{-1,1}) {
                line(v,p,0,.05,side*.31,-.18,.009,c,alpha); line(v,p,side*.31,-.18,side*.37,.17,.009,c,alpha);
                line(v,p,side*.37,.17,0,.33,.009,c,alpha);
            }
        }
    }
    private static void ring(VertexConsumer v, PoseStack.Pose p, double r, double thickness, double rotation, int c, int alpha) {
        for (int i=0;i<96;i++) {
            double a=rotation+i*Math.PI/48,b=rotation+(i+1)*Math.PI/48;
            line(v,p,Math.cos(a)*r,Math.sin(a)*r,Math.cos(b)*r,Math.sin(b)*r,thickness,c,alpha);
        }
    }
    private static void line(VertexConsumer v, PoseStack.Pose p, double x1,double y1,double x2,double y2,double thickness,int c,int alpha) {
        double length=Math.hypot(x2-x1,y2-y1); if(length<1e-6)return;
        double dx=-(y2-y1)/length*thickness,dy=(x2-x1)/length*thickness;
        // A closed prism keeps an actual luminous silhouette when the halo is viewed edge-on.
        double depth = Math.max(.012, thickness);
        double ax=x1+dx, ay=y1+dy, bx=x2+dx, by=y2+dy;
        double cx=x2-dx, cy=y2-dy, ex=x1-dx, ey=y1-dy;
        quad(v,p,ax,ay,-depth,bx,by,-depth,cx,cy,-depth,ex,ey,-depth,c,alpha);
        quad(v,p,ex,ey,depth,cx,cy,depth,bx,by,depth,ax,ay,depth,c,alpha);
        quad(v,p,ax,ay,depth,bx,by,depth,bx,by,-depth,ax,ay,-depth,c,alpha);
        quad(v,p,ex,ey,-depth,cx,cy,-depth,cx,cy,depth,ex,ey,depth,c,alpha);
        quad(v,p,ax,ay,-depth,ex,ey,-depth,ex,ey,depth,ax,ay,depth,c,alpha);
        quad(v,p,bx,by,depth,cx,cy,depth,cx,cy,-depth,bx,by,-depth,c,alpha);
    }
    private static void quad(VertexConsumer v, PoseStack.Pose p,
            double ax,double ay,double az,double bx,double by,double bz,
            double cx,double cy,double cz,double dx,double dy,double dz,int c,int alpha) {
        vertex(v,p,ax,ay,az,c,alpha); vertex(v,p,bx,by,bz,c,alpha);
        vertex(v,p,cx,cy,cz,c,alpha); vertex(v,p,dx,dy,dz,c,alpha);
    }
    private static void vertex(VertexConsumer v,PoseStack.Pose p,double x,double y,double z,int c,int alpha) {
        PlatformVertexConsumer.addPositionColor(v,p,(float)x,(float)y,(float)z,(c>>16)&255,(c>>8)&255,c&255,alpha);
    }
}
