import com.google.gson.*;
import com.tonywww.elder_bosses.animation.CompactAnimation;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceAssets;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Exact key verification, independent Gecko channel sampling and FK against the immutable pre-change JAR. */
public final class CompactAnimationValidation {
    static final Path BASE=Path.of("src/main/resources/assets/elder_bosses");
    static long keys,channels,samples;static double rotationError,positionError,scaleError,jointError,attachmentError;
    static Object call(Object o,String name,Object... args)throws Exception{
        for(var method:o.getClass().getMethods())if(method.getName().equals(name)&&method.getParameterCount()==args.length)return method.invoke(o,args);
        throw new NoSuchMethodException(name);
    }
    static double scalar(Object value)throws Exception{return ((Number)call(value,"get")).doubleValue();}
    static final class Axis {
        final double[] ends,starts,values;final boolean rotation;final int axis;
        Axis(List<?> frames,boolean rotation,int axis)throws Exception{
            this.rotation=rotation;this.axis=axis;ends=new double[frames.size()];starts=new double[frames.size()];values=new double[frames.size()];double time=0;
            for(int i=0;i<frames.size();i++){
                Object frame=frames.get(i),a=call(frame,"startValue"),b=call(frame,"endValue");time+=((Number)call(frame,"length")).doubleValue();ends[i]=time;
                starts[i]=convert(a);values[i]=convert(b);
            }
        }
        double convert(Object value)throws Exception{
            double n=scalar(value);if(rotation&&!value.getClass().getSimpleName().equals("Constant"))n=Math.toRadians(n)*(axis==2?1:-1);return n;
        }
        double at(double tick){
            if(ends.length==0)throw new IllegalStateException();int i=Arrays.binarySearch(ends,tick);
            if(i>=0)i++;else i=-i-1;if(i>=ends.length)return values[ends.length-1];
            double previous=i==0?0:ends[i-1],length=ends[i]-previous;double fraction=length==0?1:Math.max(0,Math.min(1,(tick-previous)/length));
            return starts[i]+fraction*(values[i]-starts[i]);
        }
    }
    static void compare(Path path,Gson gson)throws Exception{
        JsonObject source;try(var reader=Files.newBufferedReader(path)){source=JsonParser.parseReader(reader).getAsJsonObject();}
        CompactAnimation.Bank reference;try(var reader=Files.newBufferedReader(path)){reference=CompactAnimation.json(reader);}
        String json="animations/"+BASE.resolve("animations").relativize(path).toString().replace('\\','/');
        var bank=CompactAnimation.packaged(json,b->true);if(!bank.clips().keySet().equals(reference.clips().keySet()))throw new AssertionError("Clip IDs differ");
        Object baked=gson.fromJson(source.getAsJsonObject("animations"),Class.forName("software.bernie.geckolib.loading.object.BakedAnimations"));
        for(var item:reference.clips().entrySet()){
            var ref=item.getValue();var compact=bank.clip(item.getKey());if(Double.doubleToRawLongBits(ref.duration())!=Double.doubleToRawLongBits(compact.duration())||ref.loop()!=compact.loop()||!ref.bones().keySet().equals(compact.bones().keySet()))throw new AssertionError("Clip metadata changed");
            for(var bone:ref.bones().entrySet())for(int channel=0;channel<3;channel++){
                var a=bone.getValue().channel(channel);var b=compact.bones().get(bone.getKey()).channel(channel);
                if(a==null){if(b!=null)throw new AssertionError("New channel");continue;}channels++;if(a.size()!=b.size())throw new AssertionError("Key count differs");
                for(int k=0;k<a.size();k++){if(Double.doubleToRawLongBits(a.time(k))!=Double.doubleToRawLongBits(b.time(k)))throw new AssertionError("Key time differs");for(int axis=0;axis<3;axis++)if(Double.doubleToRawLongBits(a.value(k,axis))!=Double.doubleToRawLongBits(b.value(k,axis)))throw new AssertionError("Key bits differ");keys++;}
            }
            Object animation=((Map<?,?>)call(baked,"animations")).get(item.getKey());
            for(Object bone:(Object[])call(animation,"boneAnimations")){
                String name=(String)call(bone,"boneName");var target=compact.bones().get(name);int channel=0;
                for(String field:List.of("rotationKeyFrames","positionKeyFrames","scaleKeyFrames")){
                    Object stack=call(bone,field);int axis=0;
                    for(String fieldAxis:List.of("xKeyframes","yKeyframes","zKeyframes")){
                        var frames=(List<?>)call(stack,fieldAxis);if(frames.isEmpty()){axis++;continue;}Axis old=new Axis(frames,channel==0,axis);
                        for(int step=0;step<=20;step++){
                            double seconds=compact.duration()*step/20;double expected=old.at(seconds*20);double actual=target.channel(channel).at(seconds,axis);
                            if(channel==0)actual=Math.toRadians(actual)*(axis==2?1:-1);
                            double error=Math.abs((float)expected-(float)actual);samples++;
                            if(channel==0)rotationError=Math.max(rotationError,error);else if(channel==1)positionError=Math.max(positionError,error);else scaleError=Math.max(scaleError,error);
                        }axis++;
                    }channel++;
                }
            }
        }
    }
    static double distance(Object a,Object b)throws Exception{
        double sum=0;for(String axis:List.of("x","y","z")){double delta=((Number)call(a,axis)).doubleValue()-((Number)call(b,axis)).doubleValue();sum+=delta*delta;}return Math.sqrt(sum);
    }
    static void fk(ClassLoader oldLoader,String boss,int id)throws Exception{
        boolean consort=boss.equals("promisedconsort");String prefix=consort?"PromisedConsort":"Malenia";
        Class<?> old=oldLoader.loadClass("com.tonywww.elder_bosses.boss."+boss+".source."+prefix+"SourcePose");
        String rig=consort?"boss/promised_consort/rig/source_bone_map.json":"boss/malenia/source_rig.json";
        String geo=consort?"geo/entity/promised_consort.geo.json":"geo/malenia/malenia.geo.json";
        String animation=consort?PromisedConsortSourceAssets.animationResource(id):"animations/malenia/source/"+MaleniaSourceBank.clipName(id)+".animation.json";
        Object original;try(var r=Files.newBufferedReader(BASE.resolve(rig));var g=Files.newBufferedReader(BASE.resolve(geo));var a=Files.newBufferedReader(BASE.resolve(animation))){original=old.getMethod("load",Reader.class,Reader.class,Reader.class,int.class).invoke(null,r,g,a,id);}
        Object candidate=consort?PromisedConsortSourceAssets.pose(id):MaleniaSourceBank.instance().pose(id);
        Class<?> originalPoint=oldLoader.loadClass(old.getName()+"$Point");Class<?> newPoint=Class.forName(old.getName()+"$Point");var anchors=new ArrayList<Object[]>();
        JsonObject document;try(var reader=Files.newBufferedReader(BASE.resolve(consort?"boss/promised_consort/rig/attachments.json":"boss/malenia/source_bank.json"))){document=JsonParser.parseReader(reader).getAsJsonObject();}
        if(consort){
            JsonObject map;try(var reader=Files.newBufferedReader(BASE.resolve(rig))){map=JsonParser.parseReader(reader).getAsJsonObject();}
            var indices=new HashMap<String,Integer>();for(var v:map.getAsJsonArray("bones")){var b=v.getAsJsonObject();indices.put(b.get("target_name").getAsString(),b.get("source_index").getAsInt());}
            for(var value:document.getAsJsonArray("anchors")){var row=value.getAsJsonObject();if(row.get("target_bone").isJsonNull()||row.get("bind_point_source_world").isJsonNull())continue;anchors.add(new Object[]{indices.get(row.get("target_bone").getAsString()),row.getAsJsonArray("bind_point_source_world")});}
        }else for(var value:document.getAsJsonObject("attachments").entrySet()){var row=value.getValue().getAsJsonObject();anchors.add(new Object[]{row.get("bone").getAsInt(),row.getAsJsonArray("point")});}
        long duration=((Number)call(original,"durationMicros")).longValue();
        for(int sample=0;sample<=100;sample++){
            long time=Math.round(duration*sample/100.0);Object a=call(original,"sample",time),b=call(candidate,"sample",time);
            for(int bone=0;bone<(consort?379:337);bone++)jointError=Math.max(jointError,distance(call(a,"joint",bone),call(b,"joint",bone)));
            for(var anchor:anchors){var vector=(JsonArray)anchor[1];Object pa=originalPoint.getConstructor(double.class,double.class,double.class).newInstance(vector.get(0).getAsDouble(),vector.get(1).getAsDouble(),vector.get(2).getAsDouble());Object pb=newPoint.getConstructor(double.class,double.class,double.class).newInstance(vector.get(0).getAsDouble(),vector.get(1).getAsDouble(),vector.get(2).getAsDouble());attachmentError=Math.max(attachmentError,distance(call(a,"bindPoint",anchor[0],pa),call(b,"bindPoint",anchor[0],pb)));}
        }
    }
    public static void main(String[] args)throws Exception{
        Gson gson;try{gson=(Gson)Class.forName("software.bernie.geckolib.util.JsonUtil").getField("GEO_GSON").get(null);}catch(NoSuchFieldException e){gson=(Gson)Class.forName("software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter").getField("GEO_GSON").get(null);}
        var files=new ArrayList<Path>();for(var row:JsonParser.parseString(Files.readString(Path.of("artifacts/memory-optimization-20261013/curve-compilation.json"))).getAsJsonArray())files.add(Path.of(row.getAsJsonObject().get("source").getAsString()));
        for(int i=0;i<files.size();i++){compare(files.get(i),gson);if(i%20==0)System.out.println("Validated "+(i+1)+"/"+files.size());}
        var urls=new ArrayList<URL>();urls.add(Path.of(args[0]).toUri().toURL());for(String path:Files.readString(Path.of(args[1])).split(java.util.regex.Pattern.quote(File.pathSeparator)))urls.add(Path.of(path).toUri().toURL());
        try(var old=new URLClassLoader(urls.toArray(URL[]::new),ClassLoader.getPlatformClassLoader())){for(int id:new int[]{3015,3017,3020,3024})fk(old,"promisedconsort",id);for(int id:new int[]{3019,3038})fk(old,"malenia",id);}
        var result=new JsonObject();result.addProperty("files",files.size());result.addProperty("exact_keys",keys);result.addProperty("channels",channels);result.addProperty("render_samples",samples);result.addProperty("max_rotation_error_radians",rotationError);result.addProperty("max_position_error_model_units",positionError);result.addProperty("max_scale_error",scaleError);result.addProperty("max_fk_joint_error_blocks",jointError);result.addProperty("max_fk_attachment_error_blocks",attachmentError);
        Files.writeString(Path.of(args[2]),new GsonBuilder().setPrettyPrinting().create().toJson(result));System.out.println(result);
        if(rotationError>1e-5||positionError>1e-4||scaleError>1e-5||jointError>1e-9||attachmentError>1e-9)throw new AssertionError("Pose equivalence exceeded tolerance");
    }
}
