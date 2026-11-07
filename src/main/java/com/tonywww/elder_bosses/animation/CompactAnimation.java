package com.tonywww.elder_bosses.animation;

import java.io.*;
import java.util.*;
import java.util.function.Predicate;
import com.google.gson.JsonParser;

/** Immutable curves: exact float64 clocks and float32 TRS values, widened for the existing interpolator. */
public final class CompactAnimation {
    public record Vector(double x,double y,double z) {}
    public static final class Track {
        private final double[] keys; // interleaved time, x, y, z
        private Track(double[] keys){this.keys=keys;}
        public int size(){return keys.length/4;}
        public double time(int index){return keys[index*4];}
        public double value(int index,int axis){return keys[index*4+1+axis];}
        public double at(double seconds,int axis){
            int count=size();if(count==0)throw new IllegalStateException("Empty authored track");
            if(seconds<=time(0))return value(0,axis);
            int lo=0,hi=count-1;if(seconds>=time(hi))return value(hi,axis);
            while(hi-lo>1){int mid=(lo+hi)>>>1;if(time(mid)<=seconds)lo=mid;else hi=mid;}
            double first=value(lo,axis);return first+(value(hi,axis)-first)*((seconds-time(lo))/(time(hi)-time(lo)));
        }
        public Vector at(double seconds){return new Vector(at(seconds,0),at(seconds,1),at(seconds,2));}
    }
    public record Bone(Track rotation,Track position,Track scale) {
        public Track channel(int index){return index==0?rotation:index==1?position:scale;}
    }
    public record Clip(String name,double duration,int loop,Map<String,Bone> bones) {
        public Clip{bones=Map.copyOf(bones);}
    }
    public record Bank(Map<String,Clip> clips,long estimatedBytes) {
        public Bank{clips=Map.copyOf(clips);}
        public Clip clip(String name){Clip clip=clips.get(name);if(clip==null)throw new IllegalArgumentException("Missing compact animation "+name);return clip;}
    }
    private record Pending(String name,double duration,int loop,Map<String,int[]> bones) {}
    private CompactAnimation(){}
    public static String resource(String json){
        if(!json.startsWith("animations/")||!json.endsWith(".animation.json"))throw new IllegalArgumentException("Invalid animation resource "+json);
        return "animation_curves/"+json.substring(11,json.length()-15)+".ebanim";
    }
    public static Bank packaged(String json,Predicate<String> bones){
        String path="/assets/elder_bosses/"+resource(json);
        try(var input=CompactAnimation.class.getResourceAsStream(path)){
            if(input==null)throw new IOException("Missing "+path);return read(input,bones);
        }catch(IOException e){throw new IllegalStateException("Cannot load compact animation "+path,e);}
    }
    public static Bank read(InputStream input,Predicate<String> include)throws IOException{
        var in=new DataInputStream(new BufferedInputStream(input,65536));
        if(in.readInt()!=0x45424132)throw new IOException("Invalid compact animation header");
        in.skipNBytes(32);int count=bounded(in.readInt(),1,128,"clip count");var pending=new ArrayList<Pending>();var wanted=new BitSet();long bytes=1024;
        for(int i=0;i<count;i++){
            String name=in.readUTF();double duration=in.readDouble();int loop=in.readUnsignedByte();
            if(!Double.isFinite(duration)||duration<0||loop>2)throw new IOException("Invalid animation clock");
            int boneCount=bounded(in.readInt(),0,32768,"bone count");var bones=new LinkedHashMap<String,int[]>();
            for(int b=0;b<boneCount;b++){
                String bone=in.readUTF();int[] ids={in.readInt(),in.readInt(),in.readInt()};
                if(include.test(bone)){bones.put(bone,ids);bytes+=192+bone.length()*2L;for(int id:ids){if(id< -1||id>2_000_000)throw new IOException("Invalid track index");if(id>=0)wanted.set(id);}}
            }pending.add(new Pending(name,duration,loop,bones));
        }
        int tracks=bounded(in.readInt(),0,2_000_000,"track count");if(wanted.length()>tracks)throw new IOException("Missing track");
        Track[] values=new Track[tracks];
        for(int i=0;i<tracks;i++){
            int keys=bounded(in.readInt(),1,1_000_000,"key count");
            if(!wanted.get(i)){in.skipNBytes(keys*20L);continue;}
            double[] data=new double[keys*4];double previous=-1;
            for(int k=0;k<keys;k++){
                for(int axis=0;axis<4;axis++){double n=axis==0?in.readDouble():in.readFloat();if(!Double.isFinite(n))throw new IOException("Nonfinite key");data[k*4+axis]=n;}
                if(data[k*4]<0||data[k*4]<=previous)throw new IOException("Invalid key order");previous=data[k*4];
            }values[i]=new Track(data);bytes+=48+data.length*8L;
        }
        if(in.read()!=-1)throw new IOException("Trailing animation data");var clips=new LinkedHashMap<String,Clip>();
        for(var clip:pending){var bones=new LinkedHashMap<String,Bone>();for(var bone:clip.bones().entrySet()){int[] ids=bone.getValue();bones.put(bone.getKey(),new Bone(ids[0]<0?null:values[ids[0]],ids[1]<0?null:values[ids[1]],ids[2]<0?null:values[ids[2]]));}clips.put(clip.name(),new Clip(clip.name(),clip.duration(),clip.loop(),bones));}
        return new Bank(clips,bytes);
    }
    /** Authoring/validation only. Runtime always reads the numeric format. */
    public static Bank json(Reader input){
        var clips=new LinkedHashMap<String,Clip>();long bytes=1024;
        for(var item:JsonParser.parseReader(input).getAsJsonObject().getAsJsonObject("animations").entrySet()){
            var animation=item.getValue().getAsJsonObject();var bones=new LinkedHashMap<String,Bone>();
            for(var bone:animation.getAsJsonObject("bones").entrySet()){
                Track[] tracks=new Track[3];var channels=bone.getValue().getAsJsonObject();int index=0;
                for(String channel:List.of("rotation","position","scale")){
                    var value=channels.getAsJsonObject(channel);
                    if(value!=null){var entries=new ArrayList<>(value.entrySet());entries.sort(Comparator.comparingDouble(e->Double.parseDouble(e.getKey())));double[] keys=new double[entries.size()*4];int k=0;
                        for(var entry:entries){keys[k++]=Double.parseDouble(entry.getKey());var xyz=entry.getValue().getAsJsonArray();for(int axis=0;axis<3;axis++)keys[k++]=xyz.get(axis).getAsDouble();}
                        tracks[index]=new Track(keys);bytes+=48+keys.length*8L;
                    }index++;
                }bones.put(bone.getKey(),new Bone(tracks[0],tracks[1],tracks[2]));
            }
            var loop=animation.get("loop");int mode=loop==null?0:loop.isJsonPrimitive()&&loop.getAsJsonPrimitive().isBoolean()?(loop.getAsBoolean()?1:0):2;
            clips.put(item.getKey(),new Clip(item.getKey(),animation.get("animation_length").getAsDouble(),mode,bones));
        }return new Bank(clips,bytes);
    }
    private static int bounded(int n,int low,int high,String label)throws IOException{if(n<low||n>high)throw new IOException("Invalid "+label+": "+n);return n;}
}
