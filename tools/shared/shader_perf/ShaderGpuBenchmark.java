import com.google.gson.*;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import com.tonywww.elder_bosses.client.vfx.GreatRuneEnergyMesh;

/** Real shader sources and wing grid; GPU elapsed queries, separate from Java submission time. */
public final class ShaderGpuBenchmark {
    private static Path SHADERS=Path.of("src/main/resources/assets/elder_bosses/shaders/core");
    private static final int WIDTH=1920,HEIGHT=1080,REPEATS=8;
    private static int SAMPLES=96;
    private static final float[] IDENTITY={1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};
    private record Case(String name,String program,int mode,float success) {}
    private record Program(int id,int vao,int vertices,JsonObject metadata) {}
    private static int glyph,scene,fbo,output;
    private static volatile float meshChecksum;
    private static int compile(String file,int type) throws Exception {
        int id=GL20.glCreateShader(type);GL20.glShaderSource(id,Files.readString(SHADERS.resolve(file)));GL20.glCompileShader(id);
        if(GL20.glGetShaderi(id,GL20.GL_COMPILE_STATUS)==0) throw new AssertionError(file+": "+GL20.glGetShaderInfoLog(id));
        return id;
    }
    private static Program program(String name) throws Exception {
        var json=JsonParser.parseString(Files.readString(SHADERS.resolve(name+".json"))).getAsJsonObject();
        int v=compile(json.get("vertex").getAsString().split(":")[1]+".vsh",GL20.GL_VERTEX_SHADER);
        int f=compile(json.get("fragment").getAsString().split(":")[1]+".fsh",GL20.GL_FRAGMENT_SHADER);
        int id=GL20.glCreateProgram();GL20.glAttachShader(id,v);GL20.glAttachShader(id,f);GL20.glLinkProgram(id);
        if(GL20.glGetProgrami(id,GL20.GL_LINK_STATUS)==0) throw new AssertionError(name+": "+GL20.glGetProgramInfoLog(id));
        GL20.glDeleteShader(v);GL20.glDeleteShader(f);
        float[] data=name.equals("great_rune_energy")?greatRuneEnergy():name.equals("malenia_wings")?wings():new float[]{
            -1,-1,0,1,.875f,.55f,.75f,0,0, 1,-1,0,1,.875f,.55f,.75f,1,0,
            -1,1,0,1,.875f,.55f,.75f,0,1, 1,1,0,1,.875f,.55f,.75f,1,1};
        return upload(id,json,data);
    }
    private static Program upload(int id,JsonObject json,float[] data) {
        int vao=GL30.glGenVertexArrays(),vbo=GL15.glGenBuffers();GL30.glBindVertexArray(vao);GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER,vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER,data,GL15.GL_STATIC_DRAW);
        for(var a:List.of("Position","Color","UV0")) {
            int loc=GL20.glGetAttribLocation(id,a);if(loc<0) continue;
            GL20.glEnableVertexAttribArray(loc);GL20.glVertexAttribPointer(loc,a.equals("Position")?3:a.equals("Color")?4:2,GL11.GL_FLOAT,false,36,a.equals("Position")?0:a.equals("Color")?12:28);
        }
        return new Program(id,vao,data.length/9,json);
    }
    private static float[] wings() {
        var data=new float[6*16*20*6*9];int n=0;
        for(int layer=2;layer>=0;layer--) for(int side:new int[]{-1,1}) for(int x=0;x<16;x++) for(int y=0;y<20;y++) {
            for(int[] p:new int[][]{{x,y},{x+1,y},{x+1,y+1},{x,y},{x+1,y+1},{x,y+1}}) {
                float u=p[0]*1.12f/16,v=p[1]/20f;
                for(float value:new float[]{u,v,layer,side<0?0:1,Math.round(layer*127.5f)/255f,93/255f,.75f,u,v}) data[n++]=value;
            }
        }
        return data;
    }
    private static float[] greatRuneEnergy() {
        var corners=new float[GreatRuneEnergyMesh.FLOATS];GreatRuneEnergyMesh.write(.78,0,corners);
        var data=new float[64*8*6*9];int at=0;
        for(int i=0;i<64;i++) for(int j=0;j<8;j++) {
            for(int[] corner:new int[][]{{i,j},{i+1,j},{i+1,j+1},{i,j},{i+1,j+1},{i,j+1}}) {
                int p=(corner[0]*9+corner[1])*5;
                for(float value:new float[]{corners[p],corners[p+1],corners[p+2],
                        1,1,1,160/255f,corners[p+3],corners[p+4]}) data[at++]=value;
            }
        }
        return data;
    }
    private static void uniform(Program p,String name,float... values) {
        int loc=GL20.glGetUniformLocation(p.id,name);if(loc<0) return;
        switch(values.length) {
            case 1->GL20.glUniform1f(loc,values[0]);case 2->GL20.glUniform2f(loc,values[0],values[1]);
            case 3->GL20.glUniform3f(loc,values[0],values[1],values[2]);case 4->GL20.glUniform4f(loc,values[0],values[1],values[2],values[3]);
            case 16->GL20.glUniformMatrix4fv(loc,false,values);default->throw new AssertionError(name);
        }
    }
    private static void setup(Program p,Case c,float time,int width,int height) {
        GL20.glUseProgram(p.id);GL30.glBindVertexArray(p.vao);
        for(var item:p.metadata.getAsJsonArray("uniforms")) {
            var u=item.getAsJsonObject();String name=u.get("name").getAsString();int loc=GL20.glGetUniformLocation(p.id,name);if(loc<0) continue;
            var arr=u.getAsJsonArray("values");int count=u.get("count").getAsInt();float[] values=new float[count];
            for(int i=0;i<count;i++) values[i]=arr.get(Math.min(i,arr.size()-1)).getAsFloat();
            if(u.get("type").getAsString().equals("int")) GL20.glUniform1i(loc,(int)values[0]);else uniform(p,name,values);
        }
        uniform(p,"EffectTime",time);uniform(p,"Progress",.37f);uniform(p,"InnerRatio",.42f);uniform(p,"Intensity",.45f);
        uniform(p,"GameTime",time/1200f);
        uniform(p,"ScreenSize",width,height);uniform(p,"Activity",c.name.endsWith("_idle")?.25f:c.name.endsWith("_folded")?1f:.65f);
        uniform(p,"Spread",c.name.endsWith("_folded")?.22f:1f);uniform(p,"Success",c.success);
        GL20.glUniform1i(GL20.glGetUniformLocation(p.id,"EffectMode"),c.mode);
        if(c.program.equals("malenia_wings")) {
            // Real 16x20, two-sided, three-layer production grid, fitted to the target.
            float[] projection={.24f,0,0,0,0,.35f,0,0,0,0,.1f,0,0,-.37f,0,1};uniform(p,"ProjMat",projection);uniform(p,"WingMatrix",IDENTITY);
        }
        if(c.program.equals("great_rune_energy")) {
            uniform(p,"ProjMat",new float[]{height/(float)width,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1});
            if(c.name.endsWith("_side")) {
                float a=(float)Math.toRadians(65),cos=(float)Math.cos(a),sin=(float)Math.sin(a);
                uniform(p,"ModelViewMat",new float[]{cos,0,-sin,0,0,1,0,0,sin,0,cos,0,0,0,0,1});
            }
        }
        GL13.glActiveTexture(GL13.GL_TEXTURE0);GL11.glBindTexture(GL11.GL_TEXTURE_2D,c.program.equals("consort_gravity")?scene:glyph);
        GL20.glUniform1i(GL20.glGetUniformLocation(p.id,"Sampler0"),0);GL20.glUniform1i(GL20.glGetUniformLocation(p.id,"SceneColor"),0);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA,c.program.equals("consort_source_add") || c.program.equals("great_rune_energy")?GL11.GL_ONE:GL11.GL_ONE_MINUS_SRC_ALPHA);
    }
    private static void draw(Program p,Case c) {
        GL11.glDrawArrays(p.vertices==4?GL11.GL_TRIANGLE_STRIP:GL11.GL_TRIANGLES,0,p.vertices);
    }
    private static int texture(int width,int height,ByteBuffer data) {
        int id=GL11.glGenTextures();GL11.glBindTexture(GL11.GL_TEXTURE_2D,id);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,width,height,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,data);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_LINEAR);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_S,GL12.GL_CLAMP_TO_EDGE);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_T,GL12.GL_CLAMP_TO_EDGE);
        return id;
    }
    private static BufferedImage capture(Program p,Case c,float time,float progress,Path target) throws Exception {
        int w=480,h=270;GL11.glViewport(0,0,w,h);GL11.glDisable(GL11.GL_BLEND);GL11.glClearColor(0,0,0,0);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        if(c.program.equals("great_rune_energy")) {
            GL11.glClearColor(0,0,0,1);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);GL11.glEnable(GL11.GL_BLEND);
        }
        setup(p,c,time,w,h);uniform(p,"Progress",progress);draw(p,c);var pixels=BufferUtils.createByteBuffer(w*h*4);GL11.glReadPixels(0,0,w,h,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,pixels);
        var image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {int n=(y*w+x)*4;image.setRGB(x,h-1-y,((pixels.get(n+3)&255)<<24)|((pixels.get(n)&255)<<16)|((pixels.get(n+1)&255)<<8)|(pixels.get(n+2)&255));}
        ImageIO.write(image,"png",target.toFile());GL11.glViewport(0,0,WIDTH,HEIGHT);GL11.glEnable(GL11.GL_BLEND);
        return image;
    }
    private static JsonObject difference(BufferedImage a,BufferedImage b,float time,float progress) {
        int max=0,changed=0;long total=0;
        for(int y=0;y<a.getHeight();y++) for(int x=0;x<a.getWidth();x++) {
            int ca=a.getRGB(x,y),cb=b.getRGB(x,y),pixelMax=0;
            for(int shift:new int[]{0,8,16,24}) {
                int d=Math.abs(((ca>>>shift)&255)-((cb>>>shift)&255));
                total+=d;pixelMax=Math.max(pixelMax,d);
            }
            if(pixelMax!=0) changed++;max=Math.max(max,pixelMax);
        }
        var result=new JsonObject();result.addProperty("time",time);result.addProperty("progress",progress);
        result.addProperty("max_channel_error",max);result.addProperty("changed_pixels",changed);
        result.addProperty("mean_channel_error",total/(a.getWidth()*a.getHeight()*4.0));
        return result;
    }
    /** Focused regression: actual petal mesh/material, then alternate the former shared mode. */
    private static void aeoniaCheck(Path folder,Path reference) throws Exception {
        if(reference==null) throw new IllegalArgumentException("Aeonia check needs the pre-fix shader directory");
        var mesh=JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/models/effect/malenia_aeonia.json"))).getAsJsonObject();
        var points=mesh.getAsJsonArray("frames").get(mesh.getAsJsonArray("frames").size()-1).getAsJsonArray();
        var uv=mesh.getAsJsonArray("uv");var faces=mesh.getAsJsonArray("quads");var colors=mesh.getAsJsonArray("colors");
        float[] data=new float[faces.size()*6*9];int at=0;
        for(int f=0;f<faces.size();f++) for(int corner:new int[]{0,1,2,0,2,3}) {
            int v=faces.get(f).getAsJsonArray().get(corner).getAsInt();
            for(int axis=0;axis<3;axis++) data[at++]=points.get(v*3+axis).getAsFloat();
            for(int axis=0;axis<3;axis++) data[at++]=Math.max(0,Math.min(255,colors.get(f).getAsJsonArray().get(axis).getAsInt()))/255f;
            data[at++]=.96f;data[at++]=uv.get(v).getAsJsonArray().get(0).getAsFloat();data[at++]=uv.get(v).getAsJsonArray().get(1).getAsFloat();
        }
        var current=program("malenia_petals");current=upload(current.id,current.metadata,data);
        var effect=program("malenia_effect");effect=upload(effect.id,effect.metadata,data);
        Path saved=SHADERS;Program original;
        try {SHADERS=reference;original=program("malenia_effect");original=upload(original.id,original.metadata,data);}finally {SHADERS=saved;}
        var input=ImageIO.read(Path.of("src/main/resources/assets/elder_bosses/textures/effect/malenia_aeonia_petal.png").toFile());
        var bytes=BufferUtils.createByteBuffer(input.getWidth()*input.getHeight()*4);
        for(int y=0;y<input.getHeight();y++) for(int x=0;x<input.getWidth();x++) {int c=input.getRGB(x,y);bytes.put((byte)(c>>16)).put((byte)(c>>8)).put((byte)c).put((byte)(c>>24));}
        bytes.flip();glyph=texture(input.getWidth(),input.getHeight(),bytes);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_NEAREST);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_NEAREST);
        var view=new org.joml.Matrix4f().lookAt(1.6f,1.15f,-2.2f,0,.25f,0,0,1,0);
        float minx=Float.POSITIVE_INFINITY,miny=minx,maxx=-minx,maxy=-minx;
        for(int p=0;p<points.size();p+=3) {
            var v=view.transformPosition(new org.joml.Vector3f(points.get(p).getAsFloat(),points.get(p+1).getAsFloat(),points.get(p+2).getAsFloat()));
            minx=Math.min(minx,v.x);maxx=Math.max(maxx,v.x);miny=Math.min(miny,v.y);maxy=Math.max(maxy,v.y);
        }
        float half=Math.max((maxy-miny)/2,(maxx-minx)/2*270/480)*1.08f,cx=(minx+maxx)/2,cy=(miny+maxy)/2;
        var projection=new org.joml.Matrix4f().ortho(cx-half*480/270,cx+half*480/270,cy-half,cy+half,.1f,10);
        var before=aeoniaCapture(original,1,1,view,projection,folder.resolve("images/original-textured.png"));
        var white=aeoniaCapture(original,0,1,view,projection,folder.resolve("images/original-untextured-mode.png"));
        var fixed=aeoniaCapture(current,0,1,view,projection,folder.resolve("images/fixed-petals.png"));
        if(difference(before,fixed,0,0).get("max_channel_error").getAsInt()!=0) throw new AssertionError("Correctly textured appearance changed");
        int warm=0,whiteWarm=0;
        for(int y=0;y<fixed.getHeight();y++) for(int x=0;x<fixed.getWidth();x++) {
            int c=fixed.getRGB(x,y),w=white.getRGB(x,y);
            if((c>>>24)>0 && ((c>>16)&255)>((c>>8)&255)*1.08 && ((c>>16)&255)>(c&255)*1.15) warm++;
            if((w>>>24)>0 && ((w>>16)&255)>((w>>8)&255)*1.08) whiteWarm++;
        }
        if(warm<500 || whiteWarm!=0) throw new AssertionError("Petal texture color was not verified");
        int sequences=0;
        for(int mode:new int[]{0,1,0,1}) {
            aeoniaCapture(original,mode,1,view,projection,folder.resolve("images/preceding-pass.png"));
            // Change texture/unit as a preceding effect might. Petal setup must select its own material.
            GL13.glActiveTexture(GL13.GL_TEXTURE3);GL11.glBindTexture(GL11.GL_TEXTURE_2D,scene);
            var after=aeoniaCapture(current,0,1,view,projection,folder.resolve("images/after-mode-"+sequences+".png"));
            if(difference(fixed,after,0,0).get("max_channel_error").getAsInt()!=0) throw new AssertionError("Preceding effect changed flower color");
            sequences++;
        }
        var groundBefore=aeoniaCapture(original,0,1,view,projection,folder.resolve("images/effect-before.png"));
        var groundAfter=aeoniaCapture(effect,0,1,view,projection,folder.resolve("images/effect-after.png"));
        if(difference(groundBefore,groundAfter,0,0).get("max_channel_error").getAsInt()!=0) throw new AssertionError("Blade/ground shader changed");
        var fades=new JsonArray();int previous=256;
        for(float alpha:new float[]{1,.3f,.01f}) {
            var image=aeoniaCapture(current,0,alpha,view,projection,folder.resolve("images/fade-"+alpha+".png"));int maximum=0;
            for(int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++) maximum=Math.max(maximum,image.getRGB(x,y)>>>24);
            if(maximum<=0 || maximum>=previous) throw new AssertionError("Petal fade was lost");previous=maximum;fades.add(maximum);
        }
        if(GL11.glGetError()!=GL11.GL_NO_ERROR) throw new AssertionError("Aeonia OpenGL error");
        var result=new JsonObject();result.addProperty("gpu",GL11.glGetString(GL11.GL_RENDERER));result.addProperty("exact_textured_pixels",true);result.addProperty("preceding_pass_sequences",sequences);result.addProperty("warm_petal_pixels",warm);result.addProperty("untextured_warm_pixels",whiteWarm);result.addProperty("exact_blade_ground_pixels",true);result.add("fade_max_alpha",fades);
        Files.writeString(folder.resolve("aeonia.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
        System.out.println("AEONIA_RENDER PASS: textured appearance unchanged; "+sequences+" preceding-pass sequences; blade/ground unchanged; fade preserved");
    }
    private static BufferedImage aeoniaCapture(Program p,int mode,float alpha,org.joml.Matrix4f view,org.joml.Matrix4f projection,Path path) throws Exception {
        GL11.glViewport(0,0,480,270);GL11.glDisable(GL11.GL_BLEND);GL11.glClearColor(0,0,0,0);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        var c=new Case("aeonia", "malenia_effect",mode,0);setup(p,c,0,480,270);
        uniform(p,"ModelViewMat",view.get(new float[16]));uniform(p,"ProjMat",projection.get(new float[16]));uniform(p,"ColorModulator",1,1,1,alpha);draw(p,c);
        var pixels=BufferUtils.createByteBuffer(480*270*4);GL11.glReadPixels(0,0,480,270,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,pixels);var image=new BufferedImage(480,270,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<270;y++) for(int x=0;x<480;x++){int n=(y*480+x)*4;image.setRGB(x,269-y,((pixels.get(n+3)&255)<<24)|((pixels.get(n)&255)<<16)|((pixels.get(n+1)&255)<<8)|(pixels.get(n+2)&255));}
        ImageIO.write(image,"png",path.toFile());return image;
    }
    private static void batch(Program p,Case c,int offset,double[] times) {
        setup(p,c,3.75f,WIDTH,HEIGHT);int count=12;int[] queries=new int[count];
        for(int i=0;i<count;i++) {
            float time=3.75f+(offset+i)*.0125f;uniform(p,"EffectTime",time);uniform(p,"GameTime",time/1200f);
            queries[i]=GL15.glGenQueries();GL15.glBeginQuery(GL33.GL_TIME_ELAPSED,queries[i]);
            for(int j=0;j<REPEATS;j++) draw(p,c);GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
        }
        for(int i=0;i<count;i++) {times[offset+i]=GL33.glGetQueryObjectui64(queries[i],GL15.GL_QUERY_RESULT)/1_000_000.0/REPEATS;GL15.glDeleteQueries(queries[i]);}
    }
    private static void oldMesh(double radius,float age,float[] target) {
        int at=0;
        for(int i=0;i<64;i++) for(int j=0;j<8;j++) {
            for(int corner=0;corner<4;corner++) {
                double a=(i+(corner==1 || corner==2?1:0))*Math.PI/32;
                double c=(j+(corner>=2?1:0))*Math.PI/4;
                double r=radius+.13*Math.cos(c)+.006*Math.sin(a*5-age*.04);
                target[at++]=(float)(Math.cos(a)*r);target[at++]=(float)(Math.sin(a)*r);
                target[at++]=(float)(.075*Math.sin(c));
                target[at++]=(float)((a-age*.018)/(Math.PI*2));target[at++]=(float)((Math.cos(c)+1)*.5);
            }
        }
    }
    private static void newMesh(double radius,float age,float[] corners,float[] target) {
        GreatRuneEnergyMesh.write(radius,age,corners);int at=0;
        for(int i=0;i<64;i++) for(int j=0;j<8;j++) for(int corner=0;corner<4;corner++) {
            int p=((i+(corner==1 || corner==2?1:0))*9+j+(corner>=2?1:0))*5;
            for(int n=0;n<5;n++) target[at++]=corners[p+n];
        }
    }
    private static double meshBatch(boolean cached,int batch,float[] corners,float[] target) {
        long start=System.nanoTime();
        for(int i=0;i<32;i++) {
            float age=75+(batch*32+i)*.375f;
            if(cached) newMesh(.91,age,corners,target);else oldMesh(.91,age,target);
            meshChecksum=target[(i*313)%target.length];
        }
        return (System.nanoTime()-start)/1_000_000.0/32;
    }
    private static JsonObject meshCheck() {
        var corners=new float[GreatRuneEnergyMesh.FLOATS];var old=new float[2048*5];var current=new float[old.length];
        int cases=0;
        for(double r:new double[]{.78,.91,1.04}) for(float age:new float[]{0,1,75,350,24000,1_000_000}) {
            oldMesh(r,age,old);newMesh(r,age,corners,current);
            if(!Arrays.equals(old,current)) throw new AssertionError("Rune mesh changed: radius="+r+", age="+age);
            cases++;
        }
        for(int i=0;i<64;i++) {meshBatch(false,i,corners,old);meshBatch(true,i,corners,current);}
        double[] before=new double[96],after=new double[96];
        for(int i=0;i<96;i++) {
            if(i%2==0) before[i]=meshBatch(false,i,corners,old);
            after[i]=meshBatch(true,i,corners,current);
            if(i%2!=0) before[i]=meshBatch(false,i,corners,old);
        }
        Arrays.sort(before);Arrays.sort(after);var result=new JsonObject();
        result.addProperty("exact_geometry_cases",cases);result.addProperty("submitted_quad_vertices",2048);
        result.addProperty("before_median_cpu_ms",before[48]);result.addProperty("after_median_cpu_ms",after[48]);
        result.addProperty("before_p95_cpu_ms",before[91]);result.addProperty("after_p95_cpu_ms",after[91]);
        result.addProperty("median_reduction_percent",(1-after[48]/before[48])*100);
        System.out.printf(Locale.ROOT,"RUNE_MESH PASS: %d exact cases, CPU %.4f -> %.4fms (geometry preparation only)%n",cases,before[48],after[48]);
        return result;
    }
    public static void main(String[] args) throws Exception {
        for(String arg:args) if(arg.startsWith("--samples=")) SAMPLES=Integer.parseInt(arg.substring(10));
        if(SAMPLES<24 || SAMPLES>1536 || SAMPLES%24!=0) throw new IllegalArgumentException("Samples must be a multiple of 24 in [24,1536]");
        boolean runeOnly=Arrays.asList(args).contains("--great-rune-energy");
        Path referenceDirectory=args.length>1 && !args[1].startsWith("--")?Path.of(args[1]):null;
        Path folder=Path.of(args.length==0?"build/shader-perf/baseline":args[0]);Files.createDirectories(folder.resolve("images"));
        if(!GLFW.glfwInit()) throw new AssertionError("No GLFW");GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE,GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR,3);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR,3);GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE,GLFW.GLFW_OPENGL_CORE_PROFILE);
        long window=GLFW.glfwCreateWindow(16,16,"Shader GPU benchmark",0,0);if(window==0) throw new AssertionError("No OpenGL 3.3");
        try {
            GLFW.glfwMakeContextCurrent(window);GL.createCapabilities();
            var result=new JsonObject();result.addProperty("gpu",GL11.glGetString(GL11.GL_RENDERER));result.addProperty("driver",GL11.glGetString(GL11.GL_VERSION));
            result.addProperty("width",WIDTH);result.addProperty("height",HEIGHT);result.addProperty("draws_per_query",REPEATS);result.addProperty("samples",SAMPLES);
            var input=ImageIO.read(Path.of("src/main/resources/assets/elder_bosses/textures/vfx/promised_consort/s60670_a.png").toFile());
            var pixels=BufferUtils.createByteBuffer(input.getWidth()*input.getHeight()*4);
            for(int y=0;y<input.getHeight();y++) for(int x=0;x<input.getWidth();x++) {int color=input.getRGB(x,y);pixels.put((byte)(color>>16)).put((byte)(color>>8)).put((byte)color).put((byte)(color>>24));}pixels.flip();glyph=texture(input.getWidth(),input.getHeight(),pixels);
            var gradient=BufferUtils.createByteBuffer(WIDTH*HEIGHT*4);
            for(int y=0;y<HEIGHT;y++) for(int x=0;x<WIDTH;x++) gradient.put((byte)(x*255/WIDTH)).put((byte)(y*255/HEIGHT)).put((byte)((x/24+y/24)%2*190)).put((byte)255);gradient.flip();scene=texture(WIDTH,HEIGHT,gradient);
            output=texture(WIDTH,HEIGHT,null);fbo=GL30.glGenFramebuffers();GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,fbo);GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,GL30.GL_COLOR_ATTACHMENT0,GL11.GL_TEXTURE_2D,output,0);
            if(GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER)!=GL30.GL_FRAMEBUFFER_COMPLETE) throw new AssertionError("FBO");
            GL11.glViewport(0,0,WIDTH,HEIGHT);GL11.glDisable(GL11.GL_DEPTH_TEST);GL11.glDisable(GL11.GL_CULL_FACE);GL11.glEnable(GL11.GL_BLEND);
            if(Arrays.asList(args).contains("--aeonia")) {aeoniaCheck(folder,referenceDirectory);return;}
            var programs=new LinkedHashMap<String,Program>();var cases=new ArrayList<Case>();
            for(String name:runeOnly?List.of("great_rune_energy"):List.of("consort_energy","consort_gravity","consort_source","consort_source_add","consort_source_mask","malenia_effect","malenia_petals","malenia_parry_cue","malenia_wings","great_rune_energy")) {
                programs.put(name,program(name));
                if(name.equals("consort_energy")) for(int i=0;i<=18;i++) cases.add(new Case(name+"_"+i,name,i,0));
                else if(name.equals("malenia_parry_cue")) for(int i=0;i<=1;i++) cases.add(new Case(name+"_"+i,name,i,i));
                else if(name.equals("malenia_wings")) for(String suffix:List.of("","_idle","_folded")) cases.add(new Case(name+suffix,name,0,0));
                else if(name.equals("great_rune_energy")) for(String suffix:List.of("","_side")) cases.add(new Case(name+suffix,name,0,0));
                else cases.add(new Case(name,name,0,0));
            }
            var reference=new LinkedHashMap<String,Program>();
            if(referenceDirectory!=null) {
                Path current=SHADERS;SHADERS=referenceDirectory;
                for(String name:programs.keySet()) reference.put(name,program(name));SHADERS=current;
                Files.createDirectories(folder.resolve("reference-images"));
            }
            // Deterministic shuffled order reduces bias from frequency/temperature ramping.
            Collections.shuffle(cases,new Random(17));var rows=new JsonArray();
            for(Case c:cases) {
                Program p=programs.get(c.program);setup(p,c,3.75f,WIDTH,HEIGHT);
                for(int warm=0;warm<96;warm++) draw(p,c);GL11.glFinish();
                double[] times=new double[SAMPLES],referenceTimes=new double[SAMPLES];Program old=reference.get(c.program);
                if(old!=null) {setup(old,c,3.75f,WIDTH,HEIGHT);for(int warm=0;warm<96;warm++) draw(old,c);GL11.glFinish();}
                // Interleave A/B batches in opposite orders; no timer readback in the measured GPU interval.
                for(int offset=0;offset<SAMPLES;offset+=12) {
                    if(old!=null && offset%24==0) batch(old,c,offset,referenceTimes);
                    batch(p,c,offset,times);
                    if(old!=null && offset%24!=0) batch(old,c,offset,referenceTimes);
                }
                var rawTimes=new Gson().toJsonTree(times);
                var rawReferenceTimes=new Gson().toJsonTree(referenceTimes);
                Arrays.sort(times);var row=new JsonObject();row.addProperty("case",c.name);row.addProperty("program",c.program);row.addProperty("median_gpu_ms",times[SAMPLES/2]);row.addProperty("p95_gpu_ms",times[(int)(SAMPLES*.95)]);row.addProperty("vertices",p.vertices);row.add("raw_gpu_ms",rawTimes);rows.add(row);
                System.out.printf(Locale.ROOT,"%s median=%.4fms p95=%.4fms%n",c.name,times[SAMPLES/2],times[(int)(SAMPLES*.95)]);
                if(old!=null) {
                    Arrays.sort(referenceTimes);row.addProperty("reference_median_gpu_ms",referenceTimes[SAMPLES/2]);row.addProperty("reference_p95_gpu_ms",referenceTimes[(int)(SAMPLES*.95)]);
                    row.add("reference_raw_gpu_ms",rawReferenceTimes);
                    row.addProperty("median_reduction_percent",(1-times[SAMPLES/2]/referenceTimes[SAMPLES/2])*100);
                }
                var images=new JsonArray();float[] timesToCapture={0,3.75f,17.5f},progressToCapture={.05f,.37f,.95f};
                for(int i=0;i<timesToCapture.length;i++) {
                    float time=timesToCapture[i],progress=progressToCapture[i];
                    var current=capture(p,c,time,progress,folder.resolve("images/"+c.name+"_"+time+".png"));
                    if(old!=null) {
                        var original=capture(old,c,time,progress,folder.resolve("reference-images/"+c.name+"_"+time+".png"));
                        images.add(difference(current,original,time,progress));
                    }
                }
                if(old!=null) row.add("image_comparisons",images);
                if(GL11.glGetError()!=GL11.GL_NO_ERROR) throw new AssertionError("GL error: "+c.name);
            }
            result.add("results",rows);result.add("rune_mesh_cpu",meshCheck());
            Files.writeString(folder.resolve("gpu.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
            System.out.println("SHADER_PERF PASS: "+cases.size()+" cases, "+programs.values().stream().map(p->p.id).distinct().count()+" production programs, real GPU timers");
        } finally {GLFW.glfwDestroyWindow(window);GLFW.glfwTerminate();}
    }
}
