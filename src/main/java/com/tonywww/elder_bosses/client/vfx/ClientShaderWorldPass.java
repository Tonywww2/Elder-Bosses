package com.tonywww.elder_bosses.client.vfx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tonywww.elder_bosses.platforms.client.ClientIndicatorEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import java.lang.reflect.Method;

/** Draw custom world effects after Iris/Oculus finishes its deferred world composite. */
public final class ClientShaderWorldPass {
    private record Frame(PoseStack poses,Camera camera,float partial,Object level,Matrix4f projection,Matrix4f modelView) {}
    private static Frame pending;
    private static Object iris;
    private static Method packActive,shadowPass;
    private static boolean discovered;
    private static boolean worldRendering;
    private static final int[] VIEWPORT = new int[4];
    private ClientShaderWorldPass() {}

    public static boolean shaderPackActive() {return irisFlag(false);}
    public static boolean renderingShadow() {return irisFlag(true);}
    public static boolean deferEntityEffects() {return worldRendering;}
    public static void beginWorld() {
        pending=null;worldRendering=true;
        com.tonywww.elder_bosses.platforms.client.GreatRuneHaloRenderer.clear();
    }
    public static void clear() {
        pending=null;worldRendering=false;
        com.tonywww.elder_bosses.platforms.client.GreatRuneHaloRenderer.clear();
    }
    private static boolean irisFlag(boolean shadow) {
        if(!discovered) {
            discovered=true;
            for(String name:new String[]{"net.irisshaders.iris.api.v0.IrisApi","net.coderbot.iris.api.v0.IrisApi"}) {
                try {
                    Class<?> api=Class.forName(name,false,ClientShaderWorldPass.class.getClassLoader());
                    iris=api.getMethod("getInstance").invoke(null);
                    packActive=api.getMethod("isShaderPackInUse");shadowPass=api.getMethod("isRenderingShadowPass");break;
                } catch(ClassNotFoundException ignored) {
                } catch(ReflectiveOperationException | LinkageError exception) {
                    com.mojang.logging.LogUtils.getLogger().warn("Unable to read the Iris/Oculus public API",exception);
                }
            }
        }
        if(iris==null) return false;
        try {return (boolean)(shadow?shadowPass:packActive).invoke(iris);}
        catch(ReflectiveOperationException exception) {return false;}
    }

    public static void submit(PoseStack poses,Camera camera,float partial,Matrix4f projection) {
        if(renderingShadow()) return;
        // Keep particle lifetime/expiry updates running even when there is no world draw.
        ClientBossVfxController.tick(Minecraft.getInstance());
        if(!shaderPackActive()) {
            pending=null;
            ClientIndicatorEvents.renderWorld(poses,camera,partial);return;
        }
        PoseStack copy=new PoseStack();copy.last().pose().set(poses.last().pose());copy.last().normal().set(poses.last().normal());
        pending=new Frame(copy,camera,partial,Minecraft.getInstance().level,
                new Matrix4f(projection),new Matrix4f(RenderSystem.getModelViewMatrix()));
    }

    /** Called after LevelRenderer returns, including every Iris/Oculus RETURN injection. */
    public static void finishWorld() {
        Frame frame=pending;pending=null;worldRendering=false;
        var minecraft=Minecraft.getInstance();
        if(frame==null || frame.level()!=minecraft.level || minecraft.level==null
                || !ClientIndicatorEvents.hasWorldEffects(frame.camera()) || renderingShadow()) {
            com.tonywww.elder_bosses.platforms.client.GreatRuneHaloRenderer.clear();return;
        }
        int read=GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING),draw=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        // Reuse storage, never state values: a shader pack can change these between frames.
        GL11.glGetIntegerv(GL11.GL_VIEWPORT,VIEWPORT);
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),blend=GL11.glIsEnabled(GL11.GL_BLEND),cull=GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc=GL11.glGetInteger(GL11.GL_DEPTH_FUNC),program=GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int srcRgb=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),dstRgb=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),dstAlpha=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        Matrix4f projection=new Matrix4f(RenderSystem.getProjectionMatrix());var sorting=RenderSystem.getVertexSorting();
        var shader=RenderSystem.getShader();float[] color=RenderSystem.getShaderColor().clone();
        var modelView=RenderSystem.getModelViewStack();
        //? if forge {
        modelView.pushPose();modelView.last().pose().set(frame.modelView());
        //?} else {
        /*modelView.pushMatrix();modelView.set(frame.modelView());
        *///?}
        try {
            minecraft.getMainRenderTarget().bindWrite(true);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(frame.projection(),sorting);
            RenderSystem.setShaderColor(1,1,1,1);
            ClientIndicatorEvents.renderWorld(frame.poses(),frame.camera(),frame.partial());
        } finally {
            com.tonywww.elder_bosses.platforms.client.GreatRuneHaloRenderer.clear();
            //? if forge {
            modelView.popPose();
            //?} else {
            /*modelView.popMatrix();
            *///?}
            RenderSystem.applyModelViewMatrix();RenderSystem.setProjectionMatrix(projection,sorting);
            RenderSystem.setShaderColor(color[0],color[1],color[2],color[3]);RenderSystem.setShader(()->shader);
            if(depth) RenderSystem.enableDepthTest();else RenderSystem.disableDepthTest();
            RenderSystem.depthFunc(depthFunc);RenderSystem.depthMask(depthMask);
            if(blend) RenderSystem.enableBlend();else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(srcRgb,dstRgb,srcAlpha,dstAlpha);
            if(cull) RenderSystem.enableCull();else RenderSystem.disableCull();
            GlStateManager._glUseProgram(program);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,read);GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,draw);
            RenderSystem.viewport(VIEWPORT[0],VIEWPORT[1],VIEWPORT[2],VIEWPORT[3]);
        }
    }
}
