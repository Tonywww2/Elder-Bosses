import com.google.gson.*;
import com.tonywww.elder_bosses.animation.CompactAnimation;
import org.joml.*;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static org.lwjgl.opengl.GL11.*;

/** Offline pose preview. Uses GeckoLib's axis, pivot, ZYX and per-face UV conventions.
 * No Minecraft initialization, asset modification, entities or combat VFX. */
public final class AnimationComparisonRenderer {
    static final int W=1100,H=480;
    static final Path BASE=Path.of("src/main/resources/assets/elder_bosses");
    static final Vector3d ZERO=new Vector3d(),ONE=new Vector3d(1);
    static JsonObject json(Path p)throws Exception {try(var r=Files.newBufferedReader(p)){return JsonParser.parseReader(r).getAsJsonObject();}}
    static Vector3d vec(JsonElement e,Vector3d neutral) {
        if(e==null)return new Vector3d(neutral);
        var a=e.getAsJsonArray();return new Vector3d(a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble());
    }
    static final class Track {
        final double[] times;final Vector3d[] values;
        Track(JsonElement e,Vector3d neutral) {
            if(e==null || e.isJsonArray()) {times=new double[]{0};values=new Vector3d[]{vec(e,neutral)};return;}
            var entries=new ArrayList<>(e.getAsJsonObject().entrySet());
            entries.sort(Comparator.comparingDouble(a->Double.parseDouble(a.getKey())));
            times=new double[entries.size()];values=new Vector3d[entries.size()];
            for(int i=0;i<times.length;i++){times[i]=Double.parseDouble(entries.get(i).getKey());values[i]=vec(entries.get(i).getValue(),neutral);}
        }
        Track(CompactAnimation.Track source,Vector3d neutral) {
            if(source==null){times=new double[]{0};values=new Vector3d[]{new Vector3d(neutral)};return;}
            times=new double[source.size()];values=new Vector3d[source.size()];
            for(int i=0;i<times.length;i++){times[i]=source.time(i);values[i]=new Vector3d(source.value(i,0),source.value(i,1),source.value(i,2));}
        }
        Vector3d at(double t) {
            if(t<=times[0])return new Vector3d(values[0]);
            int hi=times.length-1;if(t>=times[hi])return new Vector3d(values[hi]);int lo=0;
            while(hi-lo>1){int mid=(hi+lo)>>>1;if(times[mid]<=t)lo=mid;else hi=mid;}
            return new Vector3d(values[lo]).lerp(values[hi],(t-times[lo])/(times[hi]-times[lo]));
        }
    }
    record Channels(Track rotation,Track position,Track scale) {}
    static final class Clip {
        final Map<String,Channels> channels=new HashMap<>();final double duration;
        Clip(Path path)throws Exception {
            if(path.toString().endsWith(".ebanim")) {
                CompactAnimation.Bank bank;try(var input=Files.newInputStream(path)){bank=CompactAnimation.read(input,b->true);}
                var animation=bank.clips().values().iterator().next();duration=animation.duration();
                animation.bones().forEach((name,b)->channels.put(name,new Channels(new Track(b.rotation(),ZERO),new Track(b.position(),ZERO),new Track(b.scale(),ONE))));
                return;
            }
            var a=json(path).getAsJsonObject("animations").entrySet().iterator().next().getValue().getAsJsonObject();
            duration=a.get("animation_length").getAsDouble();
            for(var e:a.getAsJsonObject("bones").entrySet()){
                var b=e.getValue().getAsJsonObject();channels.put(e.getKey(),new Channels(new Track(b.get("rotation"),ZERO),new Track(b.get("position"),ZERO),new Track(b.get("scale"),ONE)));
            }
        }
    }
    static final class Bone {
        final String name;final Vector3d pivot,rotation;final JsonArray cubes;
        Bone parent;boolean hidden;int displayList;final Matrix4d world=new Matrix4d();
        final List<Vector3d> corners=new ArrayList<>();
        Bone(JsonObject b){name=b.get("name").getAsString();pivot=vec(b.get("pivot"),ZERO).mul(-1,1,1);rotation=vec(b.get("rotation"),ZERO);cubes=b.has("cubes")?b.getAsJsonArray("cubes"):new JsonArray();}
    }
    static final String[] FACES={"west","east","north","south","up","down"};
    static final int[][] QUADS={{3,2,0,1},{4,5,7,6},{2,4,6,0},{5,3,1,7},{3,5,4,2},{0,6,7,1}};
    static final double[][] NORMALS={{-1,0,0},{1,0,0},{0,0,-1},{0,0,1},{0,1,0},{0,-1,0}};
    static Matrix4d rotation(Vector3d e) {return new Matrix4d().rotateZ(java.lang.Math.toRadians(e.z)).rotateY(java.lang.Math.toRadians(-e.y)).rotateX(java.lang.Math.toRadians(-e.x));}
    static final class Model {
        final List<Bone> bones=new ArrayList<>();final Map<String,Bone> names=new HashMap<>();final int texture;final boolean malenia;
        double restMasterY;
        Model(String geometry,String texturePath,boolean malenia)throws Exception {
            this.malenia=malenia;
            Path rest=BASE.resolve(malenia?"animations/malenia/source/source_0000020.animation.json":"animations/entity/promised_consort/source_000020.animation.json");
            if(Files.isRegularFile(rest)){var channel=new Clip(rest).channels.get("frame_000");if(channel!=null)restMasterY=channel.position.at(0).y;}
            var g=json(BASE.resolve(geometry)).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            var desc=g.getAsJsonObject("description");double tw=desc.get("texture_width").getAsDouble(),th=desc.get("texture_height").getAsDouble();
            for(var e:g.getAsJsonArray("bones")){var b=new Bone(e.getAsJsonObject());bones.add(b);names.put(b.name,b);}
            int i=0;for(var e:g.getAsJsonArray("bones")){var j=e.getAsJsonObject();var b=bones.get(i++);if(j.has("parent"))b.parent=names.get(j.get("parent").getAsString());}
            for(var b:bones){
                for(var p=b;p!=null;p=p.parent)if(p.name.equals("src_084_Miquella_Root")||p.name.equals("wing_root_l")||p.name.equals("wing_root_r"))b.hidden=true;
                b.displayList=glGenLists(1);glNewList(b.displayList,GL_COMPILE);
                for(var e:b.cubes){
                    var c=e.getAsJsonObject();Vector3d origin=vec(c.get("origin"),ZERO),size=vec(c.get("size"),ZERO),pivot=vec(c.get("pivot"),ZERO).mul(-1,1,1);
                    double x=-(origin.x+size.x),y=origin.y,z=origin.z,dx=size.x,dy=size.y,dz=size.z;
                    var cr=new Matrix4d().translate(pivot).mul(rotation(vec(c.get("rotation"),ZERO))).translate(new Vector3d(pivot).negate());
                    var v=new Vector3d[]{new Vector3d(x,y,z),new Vector3d(x,y,z+dz),new Vector3d(x,y+dy,z),new Vector3d(x,y+dy,z+dz),new Vector3d(x+dx,y+dy,z),new Vector3d(x+dx,y+dy,z+dz),new Vector3d(x+dx,y,z),new Vector3d(x+dx,y,z+dz)};
                    for(var point:v){cr.transformPosition(point);b.corners.add(new Vector3d(point));}
                    var uv=c.getAsJsonObject("uv");
                    glBegin(GL_QUADS);
                    for(int f=0;f<6;f++){
                        if(!uv.has(FACES[f]))continue;
                        var face=uv.getAsJsonObject(FACES[f]);var p=face.getAsJsonArray("uv");var s=face.getAsJsonArray("uv_size");
                        double u=p.get(0).getAsDouble()/tw,vv=p.get(1).getAsDouble()/th,u2=u+s.get(0).getAsDouble()/tw,v2=vv+s.get(1).getAsDouble()/th;
                        double[][] coords={{u2,vv},{u,vv},{u,v2},{u2,v2}};
                        var n=cr.transformDirection(new Vector3d(NORMALS[f])).normalize();glNormal3d(n.x,n.y,n.z);
                        for(int q=0;q<4;q++){var point=v[QUADS[f][q]];glTexCoord2d(coords[q][0],coords[q][1]);glVertex3d(point.x,point.y,point.z);}
                    }glEnd();
                }glEndList();
            }
            var image=ImageIO.read(BASE.resolve(texturePath).toFile());var data=BufferUtils.createByteBuffer(image.getWidth()*image.getHeight()*4);
            for(int yy=0;yy<image.getHeight();yy++)for(int xx=0;xx<image.getWidth();xx++){int c=image.getRGB(xx,yy);data.put((byte)(c>>16)).put((byte)(c>>8)).put((byte)c).put((byte)(c>>24));}data.flip();
            texture=glGenTextures();glBindTexture(GL_TEXTURE_2D,texture);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,image.getWidth(),image.getHeight(),0,GL_RGBA,GL_UNSIGNED_BYTE,data);
        }
        void pose(Clip clip,double t){for(var b:bones){
            var c=clip.channels.get(b.name);var r=new Vector3d(b.rotation).add(c==null?ZERO:c.rotation.at(t));var p=c==null?new Vector3d():c.position.at(t);var s=c==null?new Vector3d(ONE):c.scale.at(t);
            if(b.name.equals("frame_000")){double lift=p.y-restMasterY;p.set(0,0,0);if(malenia)p.set(-b.pivot.x,-b.pivot.y,-b.pivot.z);p.y+=lift;}
            p.mul(-1,1,1);var local=new Matrix4d().translate(p).translate(b.pivot).mul(rotation(r)).scale(s).translate(new Vector3d(b.pivot).negate());
            if(b.parent==null)b.world.set(local);else b.parent.world.mul(local,b.world);
        }}
        void dispose(){for(var b:bones)glDeleteLists(b.displayList,1);glDeleteTextures(texture);}
    }
    static final DoubleBuffer MATRIX=BufferUtils.createDoubleBuffer(16);
    static void load(Matrix4d m){MATRIX.clear();m.get(MATRIX);glLoadMatrixd(MATRIX);}
    static FloatBuffer floats(float...values){var b=BufferUtils.createFloatBuffer(values.length);return b.put(values).flip();}
    static Matrix4d view=new Matrix4d().lookAt(new Vector3d(140,85,-190),new Vector3d(0,32,0),new Vector3d(0,1,0));
    static double[] camera(Model model,Clip clip,int fps){
        double minx=Double.POSITIVE_INFINITY,miny=minx,maxx=-minx,maxy=-minx;var p=new Vector3d();
        for(int i=0;i<=java.lang.Math.ceil(clip.duration*fps);i++){model.pose(clip,java.lang.Math.min(i/(double)fps,clip.duration));for(var b:model.bones){if(b.hidden)continue;for(var corner:b.corners){b.world.transformPosition(corner,p);view.transformPosition(p);minx=java.lang.Math.min(minx,p.x);maxx=java.lang.Math.max(maxx,p.x);miny=java.lang.Math.min(miny,p.y);maxy=java.lang.Math.max(maxy,p.y);}}}
        double half=java.lang.Math.max((maxy-miny)/2,(maxx-minx)/2*H/(W/2.0))*1.12;
        return new double[]{(minx+maxx)/2,(miny+maxy)/2,half};
    }
    static void render(Model model,Clip clip,double t,int panel,double[] camera){
        glViewport(panel*W/2,0,W/2,H);glMatrixMode(GL_PROJECTION);glLoadIdentity();double half=camera[2],hw=half*(W/2.0)/H;
        glOrtho(camera[0]-hw,camera[0]+hw,camera[1]-half,camera[1]+half,-1000,1000);glMatrixMode(GL_MODELVIEW);load(view);
        glDisable(GL_LIGHTING);glDisable(GL_TEXTURE_2D);glColor3f(.105f,.12f,.14f);glBegin(GL_QUADS);glVertex3d(-220,-.3,-220);glVertex3d(220,-.3,-220);glVertex3d(220,-.3,220);glVertex3d(-220,-.3,220);glEnd();
        glColor3f(.16f,.18f,.205f);glBegin(GL_LINES);for(int i=-200;i<=200;i+=16){glVertex3d(i,-.2,-200);glVertex3d(i,-.2,200);glVertex3d(-200,-.2,i);glVertex3d(200,-.2,i);}glEnd();
        glEnable(GL_TEXTURE_2D);glBindTexture(GL_TEXTURE_2D,model.texture);glEnable(GL_LIGHTING);glEnable(GL_LIGHT0);glLightfv(GL_LIGHT0,GL_POSITION,floats(-.4f,.9f,-.65f,0));glColor4f(1,1,1,1);
        model.pose(clip,t);for(var b:model.bones){if(b.hidden||b.corners.isEmpty())continue;load(new Matrix4d(view).mul(b.world));glCallList(b.displayList);}
        glDisable(GL_LIGHTING);
    }
    static BufferedImage screenshot(){var buf=BufferUtils.createByteBuffer(W*H*4);glReadPixels(0,0,W,H,GL_RGBA,GL_UNSIGNED_BYTE,buf);var image=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){int i=(y*W+x)*4;image.setRGB(x,H-y-1,((buf.get(i)&255)<<16)|((buf.get(i+1)&255)<<8)|(buf.get(i+2)&255));}return image;
    }
    public static void main(String[] args)throws Exception {
        var config=json(Path.of(args[0]));Path output=Path.of(config.get("frames").getAsString());Files.createDirectories(output);int fps=config.get("fps").getAsInt();
        if(!GLFW.glfwInit())throw new IllegalStateException("GLFW init failed");GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE,GLFW.GLFW_FALSE);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR,2);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR,1);GLFW.glfwWindowHint(GLFW.GLFW_SAMPLES,4);
        long window=GLFW.glfwCreateWindow(W,H,"Animation comparison",0,0);if(window==0)throw new IllegalStateException("GL context failed");GLFW.glfwMakeContextCurrent(window);GL.createCapabilities();
        glEnable(GL_DEPTH_TEST);glEnable(GL_ALPHA_TEST);glAlphaFunc(GL_GREATER,.05f);glEnable(GL_NORMALIZE);glEnable(GL_COLOR_MATERIAL);glColorMaterial(GL_FRONT_AND_BACK,GL_AMBIENT_AND_DIFFUSE);glLightModelfv(GL_LIGHT_MODEL_AMBIENT,floats(.65f,.65f,.65f,1));glLightfv(GL_LIGHT0,GL_DIFFUSE,floats(.5f,.5f,.5f,1));glClearColor(.055f,.065f,.085f,1);
        var manifest=new JsonArray();int global=0;
        for(var e:config.getAsJsonArray("clips")){
            var row=e.getAsJsonObject();boolean malenia=config.get("boss").getAsString().equals("malenia");
            var model=new Model(row.get("geometry").getAsString(),row.get("texture").getAsString(),malenia);var before=new Clip(Path.of(row.get("before").getAsString()));var after=new Clip(Path.of(row.get("after").getAsString()));
            if(before.duration!=after.duration)throw new IllegalStateException("Clip durations differ");var cam=camera(model,before,fps);int count=(int)java.lang.Math.ceil(before.duration*fps)+1;
            double maxVertexError=0;
            for(int i=0;i<count;i++){
                double t=java.lang.Math.min(i/(double)fps,before.duration);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);render(model,before,t,0,cam);render(model,after,t,1,cam);glFinish();
                var original=new ArrayList<Vector3d>();model.pose(before,t);
                for(var bone:model.bones)if(!bone.hidden)for(var corner:bone.corners)original.add(bone.world.transformPosition(new Vector3d(corner)));
                model.pose(after,t);int vertex=0;
                for(var bone:model.bones)if(!bone.hidden)for(var corner:bone.corners)maxVertexError=java.lang.Math.max(maxVertexError,original.get(vertex++).distance(bone.world.transformPosition(new Vector3d(corner))));
                if(maxVertexError/16>1e-4)throw new AssertionError("Visible mesh drift exceeds0.0001 block");
                String file=String.format(Locale.ROOT,"%04d.png",global++);ImageIO.write(screenshot(),"png",output.resolve(file).toFile());var f=new JsonObject();f.addProperty("file",file);f.addProperty("clip",row.get("id").getAsInt());f.addProperty("time",t);f.addProperty("max_vertex_error_blocks",maxVertexError/16);manifest.add(f);
                if(i%40==0)System.out.println(row.get("id")+" "+i+"/"+count);
            }System.out.println("Maximum mesh error: "+maxVertexError/16+" blocks");model.dispose();
        }
        Files.writeString(output.resolve("frames.json"),new Gson().toJson(manifest));GLFW.glfwDestroyWindow(window);GLFW.glfwTerminate();System.out.println("Rendered "+global+" synchronized frames");
    }
}
