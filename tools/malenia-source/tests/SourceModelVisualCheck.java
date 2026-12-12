import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tonywww.elder_bosses.client.vfx.ClientMaleniaAeonia;
import com.tonywww.elder_bosses.client.vfx.MaleniaEffectState;
import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;
import com.tonywww.elder_bosses.platforms.client.PlatformMaleniaPhantomRenderer;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.util.JsonUtil;
import software.bernie.geckolib.cache.object.GeoBone;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;
import org.joml.Matrix4f;
import java.nio.file.*;
import java.util.*;
import java.awt.image.BufferedImage;

/** Renders the actual projection bones and flower geometry in a hidden OpenGL context. Not an in-world test. */
public final class SourceModelVisualCheck {
    private static final int W = 512, H = 384;
    private static int vao, vbo;
    public static void main(String[] args) throws Exception {
        Path output = Path.of(System.getProperty("malenia.preview.output","build/malenia-source/previews")); Files.createDirectories(output);
        System.setProperty("org.lwjgl.system.SharedLibraryExtractPath", output.resolve("lwjgl").toAbsolutePath().toString());
        if (!GLFW.glfwInit()) throw new AssertionError("No GLFW context");
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3); GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 2);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        long window = GLFW.glfwCreateWindow(W, H, "Malenia offscreen check", 0, 0);
        if (window == 0) throw new AssertionError("No OpenGL 3.2 context");
        try {
            GLFW.glfwMakeContextCurrent(window); GL.createCapabilities();
            Path shaders = Path.of("src/main/resources/assets/elder_bosses/shaders/core");
            String vertex = Files.readString(shaders.resolve("malenia_effect.vsh"));
            int effect = program(vertex, Files.readString(shaders.resolve("malenia_effect.fsh")));
            int textured = program(vertex, "#version 150\nin vec4 vertexColor; in vec2 effectUv; uniform sampler2D Skin; out vec4 fragColor;\nvoid main(){fragColor=texture(Skin,effectUv)*vertexColor;if(fragColor.a<0.01)discard;}");
            vao = GL30.glGenVertexArrays(); GL30.glBindVertexArray(vao); vbo = GL15.glGenBuffers();
            GL11.glViewport(0,0,W,H); GL11.glEnable(GL11.GL_BLEND); GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glEnable(GL11.GL_DEPTH_TEST); GL11.glDepthFunc(GL11.GL_LEQUAL);
            if(args.length>0 && args[0].equals("--appearance")) {
                appearancePreview(output,textured);
                return;
            }
            if(args.length>0 && Set.of("--transition","--death","--deflect").contains(args[0])) {
                int clip=args[0].equals("--death")?9000:args[0].equals("--deflect")?3024:20001;
                presentationPreview(output,textured,shaders,clip);
                return;
            }
            Model raw = JsonUtil.GEO_GSON.fromJson(Files.readString(Path.of("src/main/resources/assets/elder_bosses/geo/malenia/malenia.geo.json")),Model.class);
            var baked = BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
            var initialized=software.bernie.geckolib.GeckoLib.class.getDeclaredField("hasInitialized"); initialized.setAccessible(true); initialized.setBoolean(null,true);
            var animationCache=software.bernie.geckolib.cache.GeckoLibCache.class.getDeclaredField("ANIMATIONS"); animationCache.setAccessible(true);
            var cache=new HashMap<net.minecraft.resources.ResourceLocation,software.bernie.geckolib.loading.object.BakedAnimations>();
            for(int id:new int[]{20,3000,3011,3010,3019,3037,4100,1003030}) {
                var library=com.google.gson.JsonParser.parseString(Files.readString(Path.of(String.format("src/main/resources/assets/elder_bosses/animations/malenia/source/source_%07d.animation.json",id)))).getAsJsonObject().getAsJsonObject("animations");
                cache.put(com.tonywww.elder_bosses.client.render.MaleniaModel.sourceAnimation(id),JsonUtil.GEO_GSON.fromJson(library,software.bernie.geckolib.loading.object.BakedAnimations.class));
            }
            animationCache.set(null,cache);
            var renderer = new PlatformMaleniaPhantomRenderer();
            int texture = texture(Path.of("src/main/resources/assets/elder_bosses/textures/entity/malenia/malenia.png"));
            renderer.preparePose(baked,0,0,true);
            var field=renderer.getClass().getDeclaredField("roots"); field.setAccessible(true);
            @SuppressWarnings("unchecked") List<GeoBone> roots=(List<GeoBone>)field.get(renderer);
            Map<String,GeoBone> bones=new HashMap<>(); for(var root:roots) collect(root,bones);
            String[] clips={"source_0000020","source_0003000","source_0003011","source_0003010","source_0003019","source_0003037","source_0004100"};
            double[][] times={{0,20,40,60,80,89},{12,22,23,24,50,62},{30,48,49,51,65,88},{34,47,59,73,105,150},
                {30,58,67,99,205,300},{32,52,74,85,141,174},{0,30,44,60,90,115}};
            Set<String> armor=Set.of("helm","armor_torso","armor_shoulder_l","armor_shoulder_r","armor_waist","cape_01","skirt_front","skirt_back","skirt_l","skirt_r");
            for(int c=0;c<(args.length==0?clips.length:0);c++) {
                boolean second=c==4||c==5;
                raw=JsonUtil.GEO_GSON.fromJson(Files.readString(Path.of("src/main/resources/assets/elder_bosses/geo/malenia/"+(second?"malenia_phase_two":"malenia")+".geo.json")),Model.class);
                baked=BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
                renderer.preparePose(baked,0,0,true);bones.clear();for(var root:roots)collect(root,bones);
                texture=texture(Path.of("src/main/resources/assets/elder_bosses/textures/entity/malenia/"+(second?"malenia_phase_two":"malenia")+".png"));

                BufferedImage sheet=new BufferedImage(W*3,H*((times[c].length+2)/3),BufferedImage.TYPE_INT_RGB);
                var labels=sheet.createGraphics(); labels.setFont(new java.awt.Font("SansSerif",java.awt.Font.PLAIN,18));
                for(int f=0;f<times[c].length;f++) {
                    boolean phaseTwo=clips[c].equals("source_0003019")||clips[c].equals("source_0003037");
                    int id=Integer.parseInt(clips[c].substring(7));
                    ((com.tonywww.elder_bosses.client.render.MaleniaModel)renderer.getGeoModel()).projectionClip(id);
                    for(var bone:bones.values()) {
                        var rest=bone.getInitialSnapshot();
                        bone.setRotX(rest.getRotX());bone.setRotY(rest.getRotY());bone.setRotZ(rest.getRotZ());
                        bone.setPosX(0);bone.setPosY(0);bone.setPosZ(0);bone.setScaleX(1);bone.setScaleY(1);bone.setScaleZ(1);
                        String n=bone.getName(); boolean hide=phaseTwo?armor.contains(n):n.startsWith("wing_root")||n.startsWith("phase_two");
                        if(n.equals("aeonia_core"))hide=!phaseTwo;
                        bone.setHidden(hide);bone.setChildrenHidden(hide);
                    }
                    apply(renderer.getGeoModel().getAnimation(null,"animation.malenia."+clips[c]),times[c][f],bones);
                    Capture capture=new Capture();PoseStack poses=new PoseStack();
                    for(var root:roots)renderer.renderRecursively(poses,null,root,null,null,capture,true,0,0xF000F0,0,1,1,1,1);
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D,texture);
                    Matrix4f view=new Matrix4f().lookAt(6,4,-8,0,2.5F,0,0,1,0);float size=phaseTwo?9.4F:4.8F;
                    draw(textured,capture,view,size,0);
                    labels.drawImage(readPixels(),f%3*W,f/3*H,null);label(labels,clips[c]+" / tick "+times[c][f],f%3*W,f/3*H);
                }
                labels.dispose();javax.imageio.ImageIO.write(sheet,"png",output.resolve(clips[c]+".png").toFile());
            }
            // Compare the production normalized projection with untouched source
            // vertices. Adding the server's sampled Master height must restore
            // those vertices, including a clip whose first frame is in mid-air.
            var bank=com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.instance();
            var neutral=bank.pose(20).masterTranslationDelta(0);double maxError=0;
            for(double seconds:new double[]{0,.3,1,2,3}) {
                renderer.preparePose(baked,seconds,0,true);bones.clear();for(var root:roots)collect(root,bones);
                Capture normalized=new Capture();PoseStack normalizedPoses=new PoseStack();
                float scale=com.tonywww.elder_bosses.boss.malenia.source.MaleniaSpatial.SCALE;
                normalizedPoses.scale(scale,scale,scale);
                for(var root:roots)renderer.renderRecursively(normalizedPoses,null,root,null,null,normalized,true,0,0xF000F0,0,1,1,1,1);
                apply(renderer.getGeoModel().getAnimation(null,"animation.malenia.source_1003030"),seconds*20,bones);
                Capture original=new Capture();PoseStack originalPoses=new PoseStack();
                originalPoses.scale(scale,scale,scale);
                for(var root:roots)renderer.renderRecursively(originalPoses,null,root,null,null,original,true,0,0xF000F0,0,1,1,1,1);
                double offset=(bank.pose(1003030).masterTranslationDelta(Math.round(seconds*1_000_000)).y()-neutral.y())*scale;
                require(normalized.vertices.size()==original.vertices.size(),"Root transfer changed mesh visibility");
                for(int i=0;i<original.vertices.size();i++)maxError=Math.max(maxError,
                        Math.abs(normalized.vertices.get(i)[1]+offset-original.vertices.get(i)[1]));
            }
            require(maxError<1e-4,"Master height duplicated: "+maxError);
            System.out.println("Production Master transfer matches untouched GeckoLib vertices; max Y error="+maxError);
            if(args.length==0)System.out.println("GeckoLib animation/model contact sheets rendered: "+output);
        } finally { GLFW.glfwDestroyWindow(window); GLFW.glfwTerminate(); }
    }
    private static void presentationPreview(Path output,int textured,Path shaders,int clip) throws Exception {
        seedProjectionPose();
        String clipName=String.format("source_%07d",clip);
        var initialized=software.bernie.geckolib.GeckoLib.class.getDeclaredField("hasInitialized");initialized.setAccessible(true);initialized.setBoolean(null,true);
        var animationCache=software.bernie.geckolib.cache.GeckoLibCache.class.getDeclaredField("ANIMATIONS");animationCache.setAccessible(true);
        var library=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/animations/malenia/source/"+clipName+".animation.json")))
                .getAsJsonObject().getAsJsonObject("animations");
        // The existing projection renderer initializes its copied bones through
        // the first phantom bank; only the transition is drawn or asserted.
        var initialLibrary=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/animations/malenia/source/source_1003030.animation.json")))
                .getAsJsonObject().getAsJsonObject("animations");
        animationCache.set(null,Map.of(com.tonywww.elder_bosses.client.render.MaleniaModel.sourceAnimation(clip),
                JsonUtil.GEO_GSON.fromJson(library,software.bernie.geckolib.loading.object.BakedAnimations.class),
                com.tonywww.elder_bosses.client.render.MaleniaModel.sourceAnimation(1003030),
                JsonUtil.GEO_GSON.fromJson(initialLibrary,software.bernie.geckolib.loading.object.BakedAnimations.class)));
        int wingProgram=program(Files.readString(shaders.resolve("malenia_wings.vsh")),Files.readString(shaders.resolve("malenia_wings.fsh")));
        var renderer=new PlatformMaleniaPhantomRenderer();((com.tonywww.elder_bosses.client.render.MaleniaModel)renderer.getGeoModel()).projectionClip(clip);
        var field=renderer.getClass().getDeclaredField("roots");field.setAccessible(true);
        @SuppressWarnings("unchecked") List<GeoBone> roots=(List<GeoBone>)field.get(renderer);
        double duration=com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.instance().clip(clip).duration()*20;
        double[] frames={0,.12,.24,.45,.60,.70,.86,.96,1};
        BufferedImage sheet=new BufferedImage(W*3,H*3,BufferedImage.TYPE_INT_RGB);var labels=sheet.createGraphics();
        labels.setFont(new java.awt.Font("SansSerif",java.awt.Font.PLAIN,18));
        for(int f=0;f<frames.length;f++) {
            boolean second=clip==9000 || clip==20001 && frames[f]>=.4733;
            String phase=second?"malenia_phase_two":"malenia";
            Model raw=JsonUtil.GEO_GSON.fromJson(Files.readString(Path.of("src/main/resources/assets/elder_bosses/geo/malenia/"+phase+".geo.json")),Model.class);
            var baked=BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
            renderer.preparePose(baked,0,0,true);Map<String,GeoBone> bones=new HashMap<>();for(var root:roots)collect(root,bones);
            ((com.tonywww.elder_bosses.client.render.MaleniaModel)renderer.getGeoModel()).projectionClip(clip);
            for(var bone:bones.values()) {
                var rest=bone.getInitialSnapshot();bone.setRotX(rest.getRotX());bone.setRotY(rest.getRotY());bone.setRotZ(rest.getRotZ());
                bone.setPosX(0);bone.setPosY(0);bone.setPosZ(0);bone.setScaleX(1);bone.setScaleY(1);bone.setScaleZ(1);
                boolean hidden=bone.getName().startsWith("wing_root");bone.setHidden(hidden);bone.setChildrenHidden(hidden);
            }
            apply(renderer.getGeoModel().getAnimation(null,"animation.malenia."+clipName),duration*frames[f],bones);
            Capture body=new Capture();PoseStack poses=new PoseStack();float scale=com.tonywww.elder_bosses.boss.malenia.source.MaleniaSpatial.SCALE;
            poses.scale(scale,scale,scale);
            for(var root:roots)renderer.renderRecursively(poses,null,root,null,null,body,true,0,0xF000F0,0,1,1,1,1);
            int skin=texture(Path.of("src/main/resources/assets/elder_bosses/textures/entity/malenia/"+phase+".png"));GL11.glBindTexture(GL11.GL_TEXTURE_2D,skin);
            Matrix4f view=new Matrix4f().lookAt(6,5,-8,0,3.8F,0,0,1,0);draw(textured,body,view,9.4F,0);
            float spread=clip==20001?com.tonywww.elder_bosses.client.vfx.MaleniaEffectTimeline.transitionWings(duration*frames[f]):0;
            if(spread>0) {
                Capture wings=new Capture();com.tonywww.elder_bosses.client.vfx.MaleniaWingGeometry.emit(wings,spread,.3F,false);
                Matrix4f anchor=new Matrix4f().scaling(scale).mul(com.tonywww.elder_bosses.client.vfx.MaleniaWingGeometry.anchor(bones.get("chest")));
                GL20.glUseProgram(wingProgram);GL20.glUniformMatrix4fv(GL20.glGetUniformLocation(wingProgram,"WingMatrix"),false,anchor.get(new float[16]));
                GL20.glUniform1f(GL20.glGetUniformLocation(wingProgram,"EffectTime"),(float)frames[f]*7.5F);
                GL20.glUniform1f(GL20.glGetUniformLocation(wingProgram,"Spread"),spread);GL20.glUniform1f(GL20.glGetUniformLocation(wingProgram,"Activity"),1);
                draw(wingProgram,wings,view,9.4F,0,false);
            }
            labels.drawImage(readPixels(),f%3*W,f/3*H,null);label(labels,clipName+" / "+Math.round(frames[f]*100)+"% / wings "+Math.round(spread*100)+"%",f%3*W,f/3*H);
            GL11.glDeleteTextures(skin);
        }
        String file=clip==9000?"death-collapse.png":clip==3024?"idle-deflection.png":"kneel-wing-transition.png";
        labels.dispose();javax.imageio.ImageIO.write(sheet,"png",output.resolve(file).toFile());
        System.out.println("Actual presentation model rendered at nine times: "+output.resolve(file));
    }

    private static void seedProjectionPose() throws ReflectiveOperationException {
        // The production projection initializes its copied hierarchy with this
        // compact clip. Seed only that cache entry for an offscreen run without
        // Minecraft's ResourceManager; runtime code and resources stay untouched.
        var compactCache=com.tonywww.elder_bosses.client.render.CompactModelPoses.class.getDeclaredField("CACHE");
        compactCache.setAccessible(true);
        @SuppressWarnings("unchecked") var compact=(Map<String,com.tonywww.elder_bosses.animation.CompactAnimation.Bank>)compactCache.get(null);
        String initial="animations/malenia/source/source_1003030.animation.json";
        compact.put(initial,com.tonywww.elder_bosses.animation.CompactAnimation.packaged(initial,b->true));
    }

    private static void appearancePreview(Path output,int textured) throws Exception {
        seedProjectionPose();
        var initialized=software.bernie.geckolib.GeckoLib.class.getDeclaredField("hasInitialized");initialized.setAccessible(true);initialized.setBoolean(null,true);
        var animationCache=software.bernie.geckolib.cache.GeckoLibCache.class.getDeclaredField("ANIMATIONS");animationCache.setAccessible(true);
        var cache=new HashMap<net.minecraft.resources.ResourceLocation,software.bernie.geckolib.loading.object.BakedAnimations>();
        for(int id:new int[]{20,3010,4100,20001,9000,1003030}) {
            var library=com.google.gson.JsonParser.parseString(Files.readString(Path.of(String.format("src/main/resources/assets/elder_bosses/animations/malenia/source/source_%07d.animation.json",id)))).getAsJsonObject().getAsJsonObject("animations");
            cache.put(com.tonywww.elder_bosses.client.render.MaleniaModel.sourceAnimation(id),JsonUtil.GEO_GSON.fromJson(library,software.bernie.geckolib.loading.object.BakedAnimations.class));
        }
        animationCache.set(null,cache);
        var renderer=new PlatformMaleniaPhantomRenderer();var field=renderer.getClass().getDeclaredField("roots");field.setAccessible(true);
        @SuppressWarnings("unchecked") List<GeoBone> roots=(List<GeoBone>)field.get(renderer);
        Path baseline=Path.of(System.getProperty("malenia.preview.baseline","build/malenia-source/model-redesign/before"));
        String candidate=System.getProperty("malenia.preview.candidate");
        boolean compare=java.util.stream.Stream.of("malenia.geo.json","malenia.png","malenia_phase_two.geo.json","malenia_phase_two.png")
                .allMatch(file->Files.isRegularFile(baseline.resolve(file)));
        var comparison=new BufferedImage(W*2,H*2,BufferedImage.TYPE_INT_RGB);var compareLabels=comparison.createGraphics();
        compareLabels.setFont(new java.awt.Font("SansSerif",java.awt.Font.PLAIN,18));
        for(int phase=0;phase<2;phase++) {
            String name=phase==0?"malenia":"malenia_phase_two";
            var sheet=new BufferedImage(W*3,H*2,BufferedImage.TYPE_INT_RGB);var labels=sheet.createGraphics();
            labels.setFont(new java.awt.Font("SansSerif",java.awt.Font.PLAIN,18));
            for(int frame=0;frame<(compare?8:6);frame++) {
                boolean before=frame==6;int id=frame<3||frame>=6?20:frame==3?3010:frame==4?(phase==0?4100:20001):9000;
                double tick=frame<3||frame>=6?20:frame==3?59:frame==4?(phase==0?60:100):125;
                Path geometry=before?baseline.resolve(name+".geo.json"):candidate==null?Path.of("src/main/resources/assets/elder_bosses/geo/malenia/"+name+".geo.json"):Path.of(candidate,"geo",name+".geo.json");
                Model raw=JsonUtil.GEO_GSON.fromJson(Files.readString(geometry),Model.class);
                var baked=BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
                renderer.preparePose(baked,0,0,true);Map<String,GeoBone> bones=new HashMap<>();for(var root:roots)collect(root,bones);
                ((com.tonywww.elder_bosses.client.render.MaleniaModel)renderer.getGeoModel()).projectionClip(id);
                for(var bone:bones.values()) {
                    var rest=bone.getInitialSnapshot();bone.setRotX(rest.getRotX());bone.setRotY(rest.getRotY());bone.setRotZ(rest.getRotZ());
                    bone.setPosX(0);bone.setPosY(0);bone.setPosZ(0);bone.setScaleX(1);bone.setScaleY(1);bone.setScaleZ(1);
                    boolean hidden=bone.getName().startsWith("wing_root");bone.setHidden(hidden);bone.setChildrenHidden(hidden);
                }
                apply(renderer.getGeoModel().getAnimation(null,"animation.malenia.source_"+String.format(java.util.Locale.ROOT,"%07d",id)),tick,bones);
                com.tonywww.elder_bosses.client.render.MaleniaModel.normalizeMaster(bones.get("frame_000"));
                Capture body=new Capture();PoseStack poses=new PoseStack();poses.scale(2,2,2);
                for(var root:roots)renderer.renderRecursively(poses,null,root,null,null,body,true,0,0xF000F0,0,1,1,1,1);
                if(frame==0) {
                    double low=body.vertices.stream().mapToDouble(v->v[1]).min().orElse(0);
                    double high=body.vertices.stream().mapToDouble(v->v[1]).max().orElse(0);
                    System.out.println(name+" idle bounds at render scale 2: Y="+low+".."+high+" blocks (includes equipment)");
                }
                int skin=texture(before?baseline.resolve(name+".png"):candidate==null?Path.of("src/main/resources/assets/elder_bosses/textures/entity/malenia/"+name+".png"):Path.of(candidate,"textures",name+".png"));
                GL11.glBindTexture(GL11.GL_TEXTURE_2D,skin);
                float x=frame==0?0:frame==1?9:frame==2?0:6,z=frame==1?0:frame==2?10:-10;
                Matrix4f view=new Matrix4f().lookAt(x,3.4F,z,0,2.7F,0,0,1,0);float extent=4.9F;
                if(Boolean.getBoolean("malenia.preview.hands")||System.getProperty("malenia.preview.part")!=null) {
                    float[] focus=handFocus(body,geometry);
                    view=new Matrix4f().lookAt(focus[0]+x,focus[1]+1.2F,focus[2]+z,focus[0],focus[1],focus[2],0,1,0);
                    String part=System.getProperty("malenia.preview.part","");
                    extent=part.equals("hair")?1.8F:part.equals("chains")?2.2F:part.equals("helmet")?1.65F:part.equals("shoulders")?2.0F:1.18F;
                }
                draw(textured,body,view,extent,0);
                if(Boolean.getBoolean("malenia.preview.player")&&(frame<3||frame>=6)) {
                    int white=GL11.glGenTextures();GL11.glBindTexture(GL11.GL_TEXTURE_2D,white);
                    var pixel=org.lwjgl.BufferUtils.createByteBuffer(4).put(new byte[]{-1,-1,-1,-1});pixel.flip();
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_NEAREST);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_NEAREST);
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA,1,1,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,pixel);
                    draw(textured,playerReference(),view,extent,0,false);GL11.glDeleteTextures(white);
                }
                BufferedImage image=readPixels();GL11.glDeleteTextures(skin);
                if(frame<6){labels.drawImage(image,frame%3*W,frame/3*H,null);label(labels,name+" / "+id+" / "+tick,frame%3*W,frame/3*H);}
                else {compareLabels.drawImage(image,(frame-6)*W,phase*H,null);label(compareLabels,(before?"BEFORE":"AFTER")+" / "+name,(frame-6)*W,phase*H);}
            }
            labels.dispose();javax.imageio.ImageIO.write(sheet,"png",output.resolve(name+"-appearance-poses.png").toFile());
        }
        compareLabels.dispose();
        if(compare)javax.imageio.ImageIO.write(comparison,"png",output.resolve("appearance-before-after.png").toFile());
        System.out.println("Both appearances rendered in three views and extreme poses; candidate="+candidate+"; comparison="+compare);
    }

    private static float[] handFocus(Capture body,Path geometry)throws Exception {
        var geo=com.google.gson.JsonParser.parseString(Files.readString(geometry)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        com.google.gson.JsonObject hand=null;String part=System.getProperty("malenia.preview.part","right_hand");
        for(var item:geo.getAsJsonArray("bones")) {
            var b=item.getAsJsonObject();String name=b.get("name").getAsString();
            boolean selected=(part.equals("hair")||part.equals("helmet")||part.equals("shoulders"))?name.equals("head"):
                    part.equals("chains")?name.equals("prosthetic_leg_l"):
                    part.equals("waist")?name.contains("__pelvis_00_01"):
                    part.equals("chest")?name.contains("__chest_00_05"):
                    part.equals("left_hand")?(name.equals("src_076_L_Hand")||name.equals("hand_l")):
                    (name.equals("src_114_R_Hand")||name.equals("prosthetic_hand_r"));
            if(selected&&b.has("cubes")&&!b.getAsJsonArray("cubes").isEmpty())hand=b;
        }
        require(hand!=null,"Missing visible detail: "+part);
        float[] focus=new float[3];int count=0;
        // The jaw stays unchanged when refitting the skull beneath the helmet.
        var faces=hand.getAsJsonArray("cubes").get(part.equals("helmet")||part.equals("shoulders")?1:0).getAsJsonObject().getAsJsonObject("uv");
        for(var face:faces.entrySet()) {
            var uv=face.getValue().getAsJsonObject().getAsJsonArray("uv");var size=face.getValue().getAsJsonObject().getAsJsonArray("uv_size");
            float u=uv.get(0).getAsFloat()/512,v=uv.get(1).getAsFloat()/512,w=size.get(0).getAsFloat()/512,h=size.get(1).getAsFloat()/512;
            for(var vertex:body.vertices)if(vertex[3]>=u-.00001F&&vertex[3]<=u+w+.00001F&&vertex[4]>=v-.00001F&&vertex[4]<=v+h+.00001F) {
                for(int axis=0;axis<3;axis++)focus[axis]+=vertex[axis];count++;
            }
        }
        require(count>0,"No hand vertices captured");for(int axis=0;axis<3;axis++)focus[axis]/=count;
        if(part.equals("hair"))focus[1]-=.35F;
        if(part.equals("helmet"))focus[1]+=.60F;
        if(part.equals("shoulders"))focus[1]-=.40F;
        if(part.equals("chains"))focus[1]-=.80F;
        return focus;
    }

    private static Capture playerReference() {
        Capture c=new Capture();
        // 32 model pixels scaled to the standing player's 1.8-block height.
        referenceBox(c,0,24,8,8,8,0xb68a6a);
        referenceBox(c,0,12,8,12,4,0x348e9c);
        referenceBox(c,-6,12,4,12,4,0xb68a6a);referenceBox(c,6,12,4,12,4,0xb68a6a);
        referenceBox(c,-2,0,4,12,4,0x3f456f);referenceBox(c,2,0,4,12,4,0x3f456f);
        return c;
    }
    private static void referenceBox(Capture c,float x,float y,float w,float h,float d,int rgb) {
        float s=1.8F/32,x0=-2.3F+(x-w/2)*s,x1=x0+w*s,y0=y*s,y1=y0+h*s,z0=-d/2*s,z1=d/2*s;
        float[][] v={{x0,y0,z0},{x1,y0,z0},{x1,y1,z0},{x0,y1,z0},{x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}};
        int[][] faces={{0,1,2,3},{5,4,7,6},{1,5,6,2},{4,0,3,7},{3,2,6,7},{4,5,1,0}};
        for(int f=0;f<6;f++)for(int i:faces[f]) {
            float light=f==0?1:f==4?1.05F:.8F;
            c.vertex(v[i][0],v[i][1],v[i][2]);c.uv(.5F,.5F);
            c.color(Math.min(255,(int)((rgb>>16&255)*light)),Math.min(255,(int)((rgb>>8&255)*light)),Math.min(255,(int)((rgb&255)*light)),255);c.endVertex();
        }
    }
    private static void collect(GeoBone bone,Map<String,GeoBone> bones){bones.put(bone.getName(),bone);for(var child:bone.getChildBones())collect(child,bones);}
    private static void apply(software.bernie.geckolib.core.animation.Animation animation,double tick,Map<String,GeoBone> bones) {
        for(var track:animation.boneAnimations()) {
            var bone=bones.get(track.boneName()); if(bone==null)continue;
            for(int channel=0;channel<3;channel++) {
                var stack=channel==0?track.rotationKeyFrames():channel==1?track.positionKeyFrames():track.scaleKeyFrames();
                var axes=List.of(stack.xKeyframes(),stack.yKeyframes(),stack.zKeyframes());float[] value=new float[3];boolean present=true;
                for(int axis=0;axis<3;axis++) {
                    var keys=axes.get(axis);if(keys.isEmpty()){present=false;break;}
                    value[axis]=(float)keys.get(keys.size()-1).endValue().get();double cursor=0;
                    for(var key:keys){if(tick<=cursor+key.length()){double t=key.length()==0?1:Math.max(0,Math.min(1,(tick-cursor)/key.length()));
                        value[axis]=(float)(key.startValue().get()+t*(key.endValue().get()-key.startValue().get()));break;}cursor+=key.length();}
                }
                if(!present)continue;
                if(channel==0){var rest=bone.getInitialSnapshot();bone.setRotX(rest.getRotX()+value[0]);bone.setRotY(rest.getRotY()+value[1]);bone.setRotZ(rest.getRotZ()+value[2]);}
                else if(channel==1){bone.setPosX(value[0]);bone.setPosY(value[1]);bone.setPosZ(value[2]);}
                else{bone.setScaleX(value[0]);bone.setScaleY(value[1]);bone.setScaleZ(value[2]);}
            }
        }
    }
    private static void draw(int program,Capture capture,Matrix4f view,float size,int mode) {
        draw(program,capture,view,size,mode,true);
    }
    private static void draw(int program,Capture capture,Matrix4f view,float size,int mode,boolean clear) {
        if (clear) { GL11.glClearColor(0.035F,0.045F,0.065F,1); GL11.glClear(GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT); }
        GL20.glUseProgram(program);
        GL20.glUniformMatrix4fv(GL20.glGetUniformLocation(program,"ModelViewMat"),false,view.get(new float[16]));
        GL20.glUniformMatrix4fv(GL20.glGetUniformLocation(program,"ProjMat"),false,new Matrix4f().ortho(-size,size,-size*H/W,size*H/W,0.1F,100).get(new float[16]));
        GL20.glUniform4f(GL20.glGetUniformLocation(program,"ColorModulator"),1,1,1,1);
        GL20.glUniform1i(GL20.glGetUniformLocation(program,"EffectMode"),mode);
        GL20.glUniform1i(GL20.glGetUniformLocation(program,"Skin"),0);
        List<float[]> triangles = new ArrayList<>();
        for(int i=0;i<capture.vertices.size();i+=4) for(int n:new int[]{0,1,2,0,2,3}) triangles.add(capture.vertices.get(i+n));
        float[] data=new float[triangles.size()*9]; int cursor=0;
        for(var v:triangles)for(float f:v){require(Float.isFinite(f),"Nonfinite render vertex");data[cursor++]=f;}
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER,vbo);GL15.glBufferData(GL15.GL_ARRAY_BUFFER,data,GL15.GL_STREAM_DRAW);
        attribute(program,"Position",3,0);attribute(program,"UV0",2,3);attribute(program,"Color",4,5);
        GL11.glDrawArrays(GL11.GL_TRIANGLES,0,triangles.size());
        require(GL11.glGetError()==GL11.GL_NO_ERROR,"OpenGL draw error");
    }
    private static void attribute(int p,String n,int count,int offset){int at=GL20.glGetAttribLocation(p,n);GL20.glEnableVertexAttribArray(at);GL20.glVertexAttribPointer(at,count,GL11.GL_FLOAT,false,9*4,(long)offset*4);}
    private static int program(String vertex,String fragment){int p=GL20.glCreateProgram();GL20.glAttachShader(p,compile(GL20.GL_VERTEX_SHADER,vertex));GL20.glAttachShader(p,compile(GL20.GL_FRAGMENT_SHADER,fragment));GL20.glLinkProgram(p);require(GL20.glGetProgrami(p,GL20.GL_LINK_STATUS)!=0,GL20.glGetProgramInfoLog(p));return p;}
    private static int compile(int kind,String source){int s=GL20.glCreateShader(kind);GL20.glShaderSource(s,source);GL20.glCompileShader(s);require(GL20.glGetShaderi(s,GL20.GL_COMPILE_STATUS)!=0,GL20.glGetShaderInfoLog(s));return s;}
    private static BufferedImage readPixels(){var b=MemoryUtil.memAlloc(W*H*4);try{GL11.glReadPixels(0,0,W,H,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,b);BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);int visible=0;for(int y=0;y<H;y++)for(int x=0;x<W;x++){int at=(y*W+x)*4,r=b.get(at)&255,g=b.get(at+1)&255,blue=b.get(at+2)&255;if(r>25||g>25||blue>25)visible++;image.setRGB(x,H-1-y,(r<<16)|(g<<8)|blue);}require(visible>100,"Invisible rendered effect");return image;}finally{MemoryUtil.memFree(b);}}
    private static int texture(Path path)throws Exception{var image=javax.imageio.ImageIO.read(path.toFile());var b=MemoryUtil.memAlloc(image.getWidth()*image.getHeight()*4);try{for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){int c=image.getRGB(x,y);b.put((byte)(c>>16)).put((byte)(c>>8)).put((byte)c).put((byte)(c>>24));}b.flip();int id=GL11.glGenTextures();GL11.glBindTexture(GL11.GL_TEXTURE_2D,id);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_NEAREST);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_NEAREST);GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA,image.getWidth(),image.getHeight(),0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,b);return id;}finally{MemoryUtil.memFree(b);}}
    private static void label(java.awt.Graphics2D g,String text,int x,int y){g.setColor(java.awt.Color.WHITE);g.drawString(text,x+14,y+26);}
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static final class Capture implements VertexConsumer {
        private final List<float[]> vertices=new ArrayList<>(); private final float[] current=new float[9];
        public VertexConsumer vertex(double x,double y,double z){current[0]=(float)x;current[1]=(float)y;current[2]=(float)z;return this;}
        public VertexConsumer uv(float u,float v){current[3]=u;current[4]=v;return this;}
        public VertexConsumer color(int r,int g,int b,int a){current[5]=r/255F;current[6]=g/255F;current[7]=b/255F;current[8]=a/255F;return this;}
        public VertexConsumer overlayCoords(int u,int v){return this;}public VertexConsumer uv2(int u,int v){return this;}
        public VertexConsumer normal(float x,float y,float z){return this;}public void endVertex(){vertices.add(current.clone());}
        public void defaultColor(int r,int g,int b,int a){color(r,g,b,a);}public void unsetDefaultColor(){}
    }
}
