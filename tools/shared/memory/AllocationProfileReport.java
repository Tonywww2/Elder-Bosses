import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import jdk.jfr.consumer.*;

/** Streaming JFR analysis; sample weights describe cumulative allocations, never live retained heap. */
public final class AllocationProfileReport {
    private record Totals(long bytes,long samples){Totals add(long n){return new Totals(bytes+n,samples+1);}}
    public static void main(String[] args)throws Exception{
        for(String input:args)analyze(Path.of(input));
    }
    private static void analyze(Path file)throws Exception{
        var classes=new HashMap<String,Totals>();var stacks=new HashMap<String,Totals>();var categories=new HashMap<String,Totals>();var seconds=new TreeMap<Long,Map<String,Totals>>();
        Instant first=null,last=null;long samples=0,weight=0;var gcs=new ArrayList<String>();
        try(var reader=new RecordingFile(file)){
            while(reader.hasMoreEvents()){
                var event=reader.readEvent();var instant=event.getStartTime();if(first==null||instant.isBefore(first))first=instant;if(last==null||instant.isAfter(last))last=instant;
                String type=event.getEventType().getName();
                if(type.equals("jdk.GCHeapSummary"))gcs.add(event.getStartTime()+","+event.getInt("gcId")+","+event.getString("when")+","+event.getLong("heapUsed"));
                if(!type.equals("jdk.ObjectAllocationSample"))continue;
                long bytes=event.getLong("weight");weight+=bytes;samples++;String objectClass=event.getClass("objectClass").getName();
                var frames=new ArrayList<String>();if(event.getStackTrace()!=null)for(var frame:event.getStackTrace().getFrames())frames.add(frame.getMethod().getType().getName()+"."+frame.getMethod().getName()+":"+frame.getLineNumber());
                String category=category(frames);String stack=String.join(" <- ",frames);
                add(classes,objectClass,bytes);add(categories,category,bytes);add(stacks,stack,bytes);add(seconds.computeIfAbsent(instant.getEpochSecond(),k->new HashMap<>()),category,bytes);
            }
        }
        Path folder=file.getParent();write(folder.resolve("allocation-classes.csv"),classes);write(folder.resolve("allocation-categories.csv"),categories);write(folder.resolve("allocation-stacks.csv"),stacks);
        try(var out=Files.newBufferedWriter(folder.resolve("allocation-timeline.csv"))){out.write("epoch_second,category,sampled_weight_bytes,samples\n");for(var point:seconds.entrySet())for(var group:point.getValue().entrySet())out.write(point.getKey()+","+quote(group.getKey())+","+group.getValue().bytes+","+group.getValue().samples+"\n");}
        Files.write(folder.resolve("gc-heap-jfr.csv"),concat(List.of("time,gc_id,when,heap_used_bytes"),gcs));
        Files.writeString(folder.resolve("allocation-profile-metadata.txt"),"source="+file+"\nfirst="+first+"\nlast="+last+"\nsamples="+samples+"\nsampled_weight_bytes="+weight+"\nWeights are sampling estimates of cumulative allocated bytes across all four resource loads and fixture phases. They are not live heap sizes or exact allocation totals.\n");
        System.out.println(file+" samples="+samples+" estimated cumulative GiB="+weight/(double)(1L<<30));
    }
    private static String category(List<String> frames){
        String all=String.join(" ",frames);
        if(all.contains("com.tonywww.elder_bosses")&&all.contains("SourcePose"))return "project_source_pose";
        if(all.contains("software.bernie.geckolib"))return "geckolib";
        if(all.contains("com.tonywww.elder_bosses")&&all.contains("Arena"))return "project_arena";
        if(all.contains("com.tonywww.elder_bosses"))return "project_other";
        if(all.contains("com.google.gson"))return "other_json";
        if(all.contains("StructureTemplate"))return "structures";
        if(all.contains("org.spongepowered.asm")||all.contains("org.objectweb.asm")||all.contains("cpw.mods"))return "class_loading_and_transforms";
        if(all.contains("net.minecraft.client.renderer.texture")||all.contains("NativeImage"))return "texture_processing";
        if(all.contains("net.minecraft.world.level")||all.contains("net.minecraft.server"))return "world_and_server";
        return "other_or_truncated_stack";
    }
    private static void add(Map<String,Totals> map,String key,long bytes){map.put(key,map.getOrDefault(key,new Totals(0,0)).add(bytes));}
    private static void write(Path path,Map<String,Totals> values)throws Exception{var list=new ArrayList<>(values.entrySet());list.sort(Comparator.comparingLong(e->-e.getValue().bytes));try(var out=Files.newBufferedWriter(path)){out.write("name,sampled_weight_bytes,samples\n");for(var e:list)out.write(quote(e.getKey())+","+e.getValue().bytes+","+e.getValue().samples+"\n");}}
    private static String quote(String s){return '"'+s.replace("\"","\"\"")+'"';}
    private static <T> List<T> concat(List<T> a,List<T> b){var c=new ArrayList<>(a);c.addAll(b);return c;}
}
