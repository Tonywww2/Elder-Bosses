package com.tonywww.elder_bosses.checks;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortPhase;
import com.tonywww.elder_bosses.client.state.ClientIndicatorStateStore;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import com.tonywww.elder_bosses.platforms.registry.ModEntities;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;
import java.util.*;

/** Automated client fixture: fresh flat world, wall, source great light, persistent flat indicator and all shader programs. */
public final class ShaderCompatibilityClient {
    private static boolean starting,setup,linked,columnsDrawn,distortionDrawn;
    private static int ticks,frames,bossId=-1;
    private static int haloCaptures,haloDraws,haloRestores,guiHaloDraws;
    private static boolean haloReplaying;
    private static long epoch;
    private static final List<ShaderInstance> programs=new ArrayList<>();
    private static final List<RenderType> types=new ArrayList<>();
    private static void require(boolean pass,String message) {if(!pass) throw new AssertionError(message);}
    public static void tick() {
        var mc=Minecraft.getInstance();
        if(mc.screen!=null && mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen")) mc.setScreen(new TitleScreen());
        if(mc.screen instanceof TitleScreen && !starting) {
            starting=true;
            System.out.println("SHADER_CHECK starting fresh isolated world");
            try {
                var settings=new LevelSettings("Shader compatibility",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
                java.util.function.Function<net.minecraft.core.RegistryAccess,net.minecraft.world.level.levelgen.WorldDimensions> dimensions=
                        registry->registry.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions();
                var flows=mc.createWorldOpenFlows();
                var method=Arrays.stream(flows.getClass().getMethods()).filter(m->m.getName().equals("createFreshLevel")).findFirst().orElseThrow();
                String world="shader-check-"+System.currentTimeMillis();
                if(method.getParameterCount()==4) method.invoke(flows,world,settings,new WorldOptions(7L,false,false),dimensions);
                else method.invoke(flows,world,settings,new WorldOptions(7L,false,false),dimensions,mc.screen);
            } catch(Exception e) {throw new IllegalStateException("Cannot start isolated shader check",e);}
        }
        if(mc.level==null || mc.player==null || mc.getSingleplayerServer()==null) return;
        if(!setup) {
            setup=true;epoch=mc.level.getGameTime();mc.setScreen(null);
            if(!ShaderPerformanceClient.enabled()) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            if(ShaderPerformanceClient.enabled()) org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(),1920,1080);
            mc.getSingleplayerServer().execute(()-> {
                var server=mc.getSingleplayerServer();var player=server.getPlayerList().getPlayers().get(0);var level=player.serverLevel();
                var source=server.createCommandSourceStack();
                for(String command:List.of("time set noon","gamerule doDaylightCycle false","gamerule doMobSpawning false",
                        "fill -15 99 -15 15 99 25 minecraft:quartz_block","fill -1 100 8 1 104 8 minecraft:stone",
                        "tp @p 0 103 22 180 12")) server.getCommands().performPrefixedCommand(source,command);
                if(!ShaderPerformanceClient.enabled()) {
                    var arc=new net.minecraft.world.item.ItemStack(com.tonywww.elder_bosses.platforms.registry.ModItems.GREAT_RUNE_ARC.get());
                    var arcState=new net.minecraft.nbt.CompoundTag();arcState.putInt("MaxActiveRunes",3);
                    com.tonywww.elder_bosses.platforms.item.PlatformRuneArcData.write(arc,arcState);
                    for(var rune:com.tonywww.elder_bosses.item.GreatRune.values()) {
                        require(com.tonywww.elder_bosses.platforms.item.PlatformRuneArcData.store(arc,new net.minecraft.world.item.ItemStack(rune.item()),player),"Cannot store fixture rune");
                        require(com.tonywww.elder_bosses.platforms.item.PlatformRuneArcData.toggle(arc,rune),"Cannot activate fixture rune");
                    }
                    require(top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).map(inventory->{
                        var slot=inventory.getCurios().get("great_rune");
                        if(slot==null) return false;slot.getStacks().setStackInSlot(0,arc);return true;
                    }).orElse(false),"Missing fixture Curios rune slot");
                }
                var boss=ModEntities.PROMISED_CONSORT.get().create(level);
                require(boss!=null,"Missing boss");boss.setPos(4,100,0);boss.setYRot(0);
                level.addFreshEntity(boss);bossId=boss.getId();boss.beginSourceAcceptance(player,14,PromisedConsortPhase.PHASE_TWO);
            });
        }
        ticks++;
        if(!ShaderPerformanceClient.enabled()) {
            if(ticks==120) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            if(ticks==180) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            if(ticks==205) {
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                // Creative mode redirects InventoryScreen; explicitly show its player inventory tab.
                if(mc.screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen creative) {
                    try {
                        var tab=net.minecraft.world.item.CreativeModeTabs.tabs().stream()
                                .filter(t->t.getType()==net.minecraft.world.item.CreativeModeTab.Type.INVENTORY).findFirst().orElseThrow();
                        var select=creative.getClass().getDeclaredMethod("selectTab",net.minecraft.world.item.CreativeModeTab.class);
                        select.setAccessible(true);select.invoke(creative,tab);
                    } catch(ReflectiveOperationException e) {throw new IllegalStateException("Cannot open fixture player preview",e);}
                }
            }
            if(ticks==215) mc.setScreen(null);
        }
        if(bossId>=0) {
            long now=mc.level.getGameTime();
            int markers=ShaderPerformanceClient.enabled()?16:1;
            for(int i=0;i<markers;i++) ClientIndicatorStateStore.update(new IndicatorSnapshotPacket(bossId,"shader_check:circle"+i,IndicatorSnapshotPacket.SegmentSlot.CURRENT,
                    IndicatorSnapshotPacket.StyleRole.HOLY_IVORY,IndicatorSnapshotPacket.Semantic.values()[0],IndicatorSnapshotPacket.IndicatorState.LOCKED,
                    IndicatorSnapshotPacket.ShapeType.CIRCLE,new IndicatorSnapshotPacket.Point(markers==1?0:(i%4-1.5)*3,100.03,2+(i/4)*2),0,List.of(6f),List.of(),epoch,epoch,epoch+600,epoch+700,false),now);
        }
        if(ticks==50 || ticks==100 || ticks==160 || ticks==210 || ticks==220)
            Screenshot.grab(mc.gameDirectory,"shader-check-"+ticks+".png",mc.getMainRenderTarget(),c->System.out.println("SHADER_CHECK screenshot: "+c.getString()));
        if(ticks==240) {
            ShaderPerformanceClient.finish();
            require(linked && frames>0 && columnsDrawn && distortionDrawn,"Missing verified shader/column/distortion frames");
            if(!ShaderPerformanceClient.enabled()) require(haloCaptures>20 && haloDraws>=haloCaptures && haloRestores>20 && guiHaloDraws>0,"Missing actual Curios halo replay/matrix/GUI checks");
            System.out.println("SHADER_CHECK PASS: all "+programs.size()+" custom programs linked"+(ShaderPerformanceClient.enabled()?"; performance scene timed":"/drawn")+"; production holy columns, scene distortion and through-wall indicator rendered; frames="+frames+"; halo captures/draws/restores/gui="+haloCaptures+"/"+haloDraws+"/"+haloRestores+"/"+guiHaloDraws);
            mc.stop();
        }
    }
    public static void haloCapture() {
        require(!ClientShaderWorldPass.renderingShadow(),"Shadow pose entered rune halo capture");
        require(ClientShaderWorldPass.deferEntityEffects(),"Rune halo captured outside the world pass");
        haloCaptures++;
    }
    public static void haloDraw() {
        var mc=Minecraft.getInstance();
        require(!ClientShaderWorldPass.renderingShadow(),"Rune halo drew in shadow pass");
        require(!ClientShaderWorldPass.shaderPackActive() || !ClientShaderWorldPass.deferEntityEffects(),"Rune halo drew before final composite");
        require(GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)==mc.getMainRenderTarget().frameBufferId,"Rune halo drew into shader G-buffer");
        haloDraws++;
        if(!haloReplaying && mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) guiHaloDraws++;
    }
    public static void haloReplayBegin() {haloReplaying=true;}
    public static void haloRestore(Matrix4f before) {
        require(before.equals(RenderSystem.getModelViewMatrix()),"Rune halo leaked its model-view matrix");
        haloRestores++;
        haloReplaying=false;
    }
    public static void prepare() {
        var mc=Minecraft.getInstance();if(!setup || mc.level==null || bossId<0) return;
        if(!(mc.level.getEntity(bossId) instanceof com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity boss)) return;
        long now=mc.level.getGameTime()*50_000L,cycle=Math.max(0,(mc.level.getGameTime()-epoch)/40),born=(epoch+cycle*40)*50_000L;
        var state=boss.sourceVisuals().copy();var list=state.getList("Instances",net.minecraft.nbt.Tag.TAG_COMPOUND);
        // Replace the fixture's own instances. Appending once per render frame would accumulate duplicates.
        for(int i=list.size()-1;i>=0;i--) if(list.getCompound(i).getLong("VisualId")>=900_000) list.remove(i);
        boolean perf=ShaderPerformanceClient.enabled();int sources=perf?44:3;
        for(int i=0;i<sources;i++) {
            int id=perf?(i<32?652254:652285):i==2?652285:652254;
            var tag=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceVisuals.tag(id,born,born+2_000_000,
                    perf?new net.minecraft.world.phys.Vec3((i%8-3.5)*3,100,(i/8)*3-6):new net.minecraft.world.phys.Vec3(i==0?0:i==1?7:-7,100,i==0?2:1),new net.minecraft.world.phys.Vec3(0,1,0),net.minecraft.world.phys.Vec3.ZERO,now);
            tag.putLong("VisualId",900_000+cycle*sources+i);list.add(tag);
        }
        state.put("Instances",list);boss.setSourceVisuals(state);
    }
    public static void render(PoseStack poses,Camera camera,float partial) {
        if(!setup) return;
        var mc=Minecraft.getInstance();
        require(ClientShaderWorldPass.shaderPackActive(),"Requested shader pack not active");
        require(!ClientShaderWorldPass.renderingShadow(),"Custom effects ran in shadow pass");
        require(GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)==mc.getMainRenderTarget().frameBufferId,"Custom effects drew into shader G-buffer");
        require(!GameRenderer.getPositionColorShader().getClass().getName().contains("ExtendedShader"),"Vanilla color shader still overridden");
        try {
            var columns=Class.forName("com.tonywww.elder_bosses.client.vfx.ClientConsortHolyColumns").getDeclaredField("BOSSES");columns.setAccessible(true);
            for(Object effects:((Map<?,?>)columns.get(null)).values()) {
                var active=effects.getClass().getDeclaredField("columns");active.setAccessible(true);
                columnsDrawn|=!((Collection<?>)active.get(effects)).isEmpty();
            }
            var scene=Class.forName("com.tonywww.elder_bosses.client.vfx.ClientConsortGravityDistortion").getDeclaredField("scene");scene.setAccessible(true);
            distortionDrawn|=scene.get(null)!=null;
        } catch(Exception exception) {throw new IllegalStateException(exception);}
        if(!linked) {
            try {
                for(String spec:List.of("MaleniaParryCueShader:shader","MaleniaWingShader:shader","MaleniaEffectShader:shader","MaleniaEffectShader:petalsShader","ConsortEnergyShader:shader",
                        "ConsortSourceShader:normal","ConsortSourceShader:add","ConsortSourceShader:mask","ClientConsortGravityDistortion:shader","platforms.client.GreatRuneHaloRenderType:energyShader")) {
                    String[] parts=spec.split(":");var field=Class.forName("com.tonywww.elder_bosses."+(parts[0].startsWith("platforms.")?"":"client.vfx.")+parts[0]).getDeclaredField(parts[1]);field.setAccessible(true);
                    var shader=(ShaderInstance)field.get(null);require(shader!=null,"Uninstalled "+spec);
                    require(GL20.glGetProgrami(shader.getId(),GL20.GL_LINK_STATUS)==GL11.GL_TRUE,"Unlinked "+spec);
                    programs.add(shader);types.add(ProbeType.make(shader));
                    System.out.println("SHADER_CHECK linked: "+shader.getName()+" GPU="+GL11.glGetString(GL11.GL_RENDERER));
                }
                linked=true;
            } catch(Exception exception) {throw new IllegalStateException(exception);}
        }
        // GPU microbenchmarks cover the shader samples separately; exclude them from production timings.
        if(ShaderPerformanceClient.enabled()) {require(GL11.glGetError()==GL11.GL_NO_ERROR,"OpenGL error in production pass");frames++;return;}
        var buffers=mc.renderBuffers().bufferSource();poses.pushPose();var view=camera.getPosition();poses.translate(-view.x,-view.y,-view.z);
        try {
            for(int i=0;i<programs.size();i++) {
                var shader=programs.get(i);shader.safeGetUniform("Progress").set(.3f);shader.safeGetUniform("EffectTime").set(ticks/20f);
                shader.safeGetUniform("ScreenSize").set((float)mc.getMainRenderTarget().width,(float)mc.getMainRenderTarget().height);
                shader.safeGetUniform("Intensity").set(.1f);shader.safeGetUniform("WingMatrix").set(new Matrix4f().translation(-8+i*2,101,3));
                shader.safeGetUniform("Spread").set(1f);shader.safeGetUniform("Activity").set(.5f);
                shader.setSampler("SceneColor",mc.getTextureManager().getTexture(PlatformResourceLocation.id("textures/entity/promised_consort/promised_consort.png")).getId());
                var type=types.get(i);var out=buffers.getBuffer(type);
                poses.pushPose();if(i!=1) poses.translate(-8+i*2,101,3);
                for(int p=0;p<4;p++) PlatformVertexConsumer.addPositionColorUv(out,poses.last(),p==1||p==2?1:0,p>=2?1:0,0,255,240,200,100,p==1||p==2?1:0,p>=2?1:0);
                poses.popPose();buffers.endBatch(type);
            }
        } finally {poses.popPose();}
        int error=GL11.glGetError();require(error==GL11.GL_NO_ERROR,"OpenGL error in custom world pass: "+error);frames++;
    }
    private static final class ProbeType extends RenderType {
        private ProbeType() {super("unused",DefaultVertexFormat.POSITION_TEX_COLOR,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
        static RenderType make(ShaderInstance shader) {
            return create("elder_bosses_check_"+shader.getName(),DefaultVertexFormat.POSITION_TEX_COLOR,VertexFormat.Mode.QUADS,256,false,false,
                    CompositeState.builder().setShaderState(new ShaderStateShard(()->shader))
                            .setTextureState(new TextureStateShard(PlatformResourceLocation.id("textures/entity/promised_consort/promised_consort.png"),false,false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
    }
}
