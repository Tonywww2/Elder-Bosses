package elder.memory.mat;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import org.eclipse.equinox.app.*;
import org.eclipse.mat.inspections.collectionextract.*;
import org.eclipse.mat.snapshot.*;
import org.eclipse.mat.snapshot.model.*;
import org.eclipse.mat.util.*;

/** Headless MAT application. Uses MAT's real dominator/retained-set indexes, not class-name size estimates. */
public final class HeapCompositionReport implements IApplication {
    private ISnapshot heap;
    private final IProgressListener progress=new ConsoleProgressListener(System.out);
    public Object start(IApplicationContext context)throws Exception{
        String[] args=(String[])context.getArguments().get(IApplicationContext.APPLICATION_ARGS);
        for(String arg:args){
            Path dump=Path.of(arg);System.out.println("ANALYZE "+dump);
            heap=SnapshotFactory.openSnapshot(dump.toFile(),Map.of(),progress);
            try{report(dump);}finally{SnapshotFactory.dispose(heap);heap=null;System.gc();}
        }
        return EXIT_OK;
    }
    public void stop(){}
    private void report(Path dump)throws Exception{
        var result=new LinkedHashMap<String,Object>();var info=heap.getSnapshotInfo();
        result.put("dump",dump.toString());result.put("heap_bytes",info.getUsedHeapSize());result.put("objects",info.getNumberOfObjects());result.put("classes",info.getNumberOfClasses());
        result.put("top_dominators",dominators(-1,30,2));
        var histogram=new ArrayList<Map<String,Object>>();
        var records=new ArrayList<>(heap.getHistogram(progress).getClassHistogramRecords());records.sort(Comparator.comparingLong(ClassHistogramRecord::getUsedHeapSize).reversed());
        for(var record:records)histogram.add(map("class",record.getLabel(),"count",record.getNumberOfObjects(),"shallow_bytes",record.getUsedHeapSize()));
        result.put("class_histogram",histogram);
        var owners=new ArrayList<Map<String,Object>>();
        for(var cls:heap.getClasses()){
            String name=cls.getName();boolean gecko=name.endsWith("GeckoLibCache");
            if(!gecko&&!name.startsWith("com.tonywww.elder_bosses."))continue;
            for(var field:cls.getStaticFields()){
                IObject value=object(field.getValue());if(value==null||(value.getRetainedHeapSize()<16384&&!name.endsWith("ArenaWorldgen")))continue;
                var row=describe(value);row.put("owner",name);row.put("field",field.getName());row.put("children",dominators(value.getObjectId(),12,1));
                if(field.getName().equals("POSES")||field.getName().equals("MODEL_POSES")||name.endsWith("CompactModelPoses")&&field.getName().equals("CACHE"))row.put("entries",entries(value));
                if(gecko||name.endsWith("ArenaWorldgen")){
                    var entries=entries(value);row.put("entries",entries);
                    if(!gecko){owners.add(row);continue;}
                    if(field.getName().equals("ANIMATIONS")&&dump.getFileName().toString().equals("world-idle.hprof")){
                        int[] set=heap.getRetainedSet(new int[]{value.getObjectId()},progress);var allocationClasses=new ArrayList<Map<String,Object>>();
                        for(var record:heap.getHistogram(set,progress).getClassHistogramRecords())if(record.getNumberOfObjects()>0)allocationClasses.add(map("class",record.getLabel(),"count",record.getNumberOfObjects(),"shallow_bytes",record.getUsedHeapSize()));
                        allocationClasses.sort(Comparator.comparingLong(item->-((Number)item.get("shallow_bytes")).longValue()));row.put("retained_histogram",allocationClasses);
                        row.put("paths",paths(value.getObjectId()));
                    }
                    var groups=new TreeMap<String,List<Integer>>();
                    for(var entry:entries){String key=String.valueOf(entry.get("key"));String group=key.contains("promised_consort")?"promised_consort":key.contains("malenia")?"malenia":"other";groups.computeIfAbsent(group,k->new ArrayList<>()).add((Integer)entry.get("value_id"));}
                    var retained=new TreeMap<String,Object>();
                    for(var group:groups.entrySet()){
                        int[] ids=group.getValue().stream().mapToInt(Integer::intValue).toArray();int[] set=heap.getRetainedSet(ids,progress);
                        retained.put(group.getKey(),map("entries",ids.length,"retained_bytes",heap.getHeapSize(set),"retained_objects",set.length));
                    }row.put("resource_groups_exact_retained",retained);
                }
                owners.add(row);
            }
        }
        owners.sort(Comparator.comparingLong(row->-((Number)row.get("retained_bytes")).longValue()));result.put("static_owners",owners);
        var poseGroups=new LinkedHashMap<String,Object>();
        for(String type:List.of("com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourcePose","com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourcePose$ModelPose","com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourcePose","com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank")){
            var ids=new ArrayList<Integer>();for(var cls:classes(type,false))for(int id:cls.getObjectIds())ids.add(id);
            int[] retained=heap.getRetainedSet(ids.stream().mapToInt(Integer::intValue).toArray(),progress);
            var row=map("instances",ids.size(),"retained_bytes",heap.getHeapSize(retained),"retained_objects",retained.length);
            if(type.endsWith("MaleniaSourceBank")&&!ids.isEmpty()){IObject map=object(heap.getObject(ids.get(0)).resolveValue("poses"));if(map!=null)row.put("pose_entries",entries(map));}
            poseGroups.put(type,row);
        }result.put("source_pose_instance_groups",poseGroups);
        var samples=new ArrayList<Map<String,Object>>();
        for(String type:List.of("software.bernie.geckolib.core.keyframe.Keyframe","com.eliotlash.mclib.math.Constant","software.bernie.geckolib.core.molang.expressions.MolangValue","software.bernie.geckolib.loading.math.value.Constant","it.unimi.dsi.fastutil.objects.ObjectArrayList"))for(var cls:classes(type,false)){
            int[] ids=cls.getObjectIds();for(int sample=0;sample<Math.min(5,ids.length);sample++){
                IObject item=heap.getObject(ids[(int)((long)sample*ids.length/5)]);var row=describe(item);var fields=new LinkedHashMap<String,Object>();
                if(item instanceof IInstance instance)for(var field:instance.getFields()){IObject ref=object(field.getValue());fields.put(field.getName(),ref==null?field.getValue():describe(ref));}
                row.put("fields",fields);samples.add(row);
            }
        }result.put("object_field_samples",samples);
        var managers=new ArrayList<Map<String,Object>>();
        for(var cls:classes("net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager",false))for(int id:cls.getObjectIds()){
            var instance=(IInstance)heap.getObject(id);var row=describe(instance);var fields=new ArrayList<Map<String,Object>>();
            for(var field:instance.getFields()){
                IObject value=object(field.getValue());if(value==null||value.getRetainedHeapSize()<16384)continue;
                var item=describe(value);item.put("field",field.getName());item.put("entries",entries(value));fields.add(item);
            }row.put("fields",fields);row.put("paths",paths(id));managers.add(row);
        }result.put("structure_managers",managers);
        var templateIds=new ArrayList<Integer>();var templates=new ArrayList<Map<String,Object>>();
        for(var cls:classes("net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate",false))for(int id:cls.getObjectIds()){
            templateIds.add(id);var row=describe(heap.getObject(id));row.put("paths",paths(id));templates.add(row);
        }
        templates.sort(Comparator.comparingLong(row->-((Number)row.get("retained_bytes")).longValue()));
        int[] templateSet=heap.getRetainedSet(templateIds.stream().mapToInt(Integer::intValue).toArray(),progress);
        result.put("structure_templates",map("retained_bytes",heap.getHeapSize(templateSet),"retained_objects",templateSet.length,"templates",templates));
        var worlds=new ArrayList<Map<String,Object>>();
        for(String name:List.of("net.minecraft.client.multiplayer.ClientLevel","net.minecraft.server.level.ServerLevel","net.minecraft.server.MinecraftServer"))for(var cls:classes(name,true))for(int id:cls.getObjectIds()){
            var row=describe(heap.getObject(id));row.put("paths",paths(id));worlds.add(row);
        }result.put("worlds_and_servers",worlds);
        var nativeImages=new ArrayList<Map<String,Object>>();long bytes=0;int live=0,closed=0;var pointers=new HashSet<Long>();
        for(var cls:classes("com.mojang.blaze3d.platform.NativeImage",false))for(int id:cls.getObjectIds()){
            var image=heap.getObject(id);Object pointer=image.resolveValue("pixels"),size=image.resolveValue("size");
            if(!(pointer instanceof Number)||((Number)pointer).longValue()==0){closed++;continue;}
            long address=((Number)pointer).longValue(),length=((Number)size).longValue();live++;if(pointers.add(address))bytes+=length;
            if(length>=1048576){var row=describe(image);row.put("native_bytes",length);row.put("width",image.resolveValue("width"));row.put("height",image.resolveValue("height"));row.put("paths",paths(id));nativeImages.add(row);}
        }result.put("native_images",map("live",live,"closed",closed,"unique_pixel_allocations",pointers.size(),"native_bytes",bytes,"large_images",nativeImages));
        var sprites=new ArrayList<Map<String,Object>>();
        for(var cls:classes("net.minecraft.client.renderer.texture.SpriteContents",false))for(int id:cls.getObjectIds()){
            var sprite=(IInstance)heap.getObject(id);var used=new HashSet<Long>();long size=0;
            for(var field:sprite.getFields()){
                IObject value=object(field.getValue());if(value==null)continue;var images=new ArrayList<IObject>();
                if(value.getClazz().getName().equals("com.mojang.blaze3d.platform.NativeImage"))images.add(value);
                if(value instanceof IObjectArray array&&value.getClazz().getName().contains("NativeImage"))for(long address:array.getReferenceArray())if(address!=0)images.add(heap.getObject(heap.mapAddressToId(address)));
                for(var image:images){long address=((Number)image.resolveValue("pixels")).longValue();if(address!=0&&used.add(address))size+=((Number)image.resolveValue("size")).longValue();}
            }
            if(size>0)sprites.add(map("resource",text(sprite.resolveValue("name")),"native_bytes",size,"images",used.size()));
        }sprites.sort(Comparator.comparingLong(row->-((Number)row.get("native_bytes")).longValue()));result.put("sprite_native_pixels",sprites);
        Path output=Path.of(dump.toString().replaceFirst("\\.hprof$","")+"-composition.json");Files.writeString(output,json(result));System.out.println("WROTE "+output+" heap="+info.getUsedHeapSize());
    }
    private Collection<IClass> classes(String name,boolean subclasses)throws Exception{var found=heap.getClassesByName(name,subclasses);return found==null?List.of():found;}
    private IObject object(Object value)throws Exception{if(value instanceof IObject o)return o;if(value instanceof ObjectReference r)return r.getObject();return null;}
    private Map<String,Object> describe(IObject object){return map("id",object.getObjectId(),"address","0x"+Long.toHexString(object.getObjectAddress()),"class",object.getClazz().getName(),"name",object instanceof IClass cls?cls.getName():object.getClassSpecificName(),"shallow_bytes",object.getUsedHeapSize(),"retained_bytes",object.getRetainedHeapSize());}
    private List<Map<String,Object>> dominators(int parent,int limit,int depth)throws Exception{
        var queue=new PriorityQueue<Integer>(Comparator.comparingLong(id->{try{return heap.getRetainedHeapSize(id);}catch(Exception e){throw new RuntimeException(e);}}));
        for(int id:heap.getImmediateDominatedIds(parent)){queue.add(id);if(queue.size()>limit)queue.remove();}
        var ids=new ArrayList<>(queue);ids.sort(Comparator.comparingLong(id->{try{return -heap.getRetainedHeapSize(id);}catch(Exception e){throw new RuntimeException(e);}}));
        var rows=new ArrayList<Map<String,Object>>();for(int id:ids){var row=describe(heap.getObject(id));if(depth>0)row.put("children",dominators(id,8,depth-1));rows.add(row);}return rows;
    }
    private String name(IObject object)throws Exception{
        if(object==null)return "null";String name=object.getClassSpecificName();if(name!=null)return name;
        if(object.getClazz().getName().equals("net.minecraft.resources.ResourceLocation"))return text(object.resolveValue("namespace"))+":"+text(object.resolveValue("path"));
        return object.getTechnicalName();
    }
    private String text(Object value)throws Exception{IObject o=object(value);return o==null?String.valueOf(value):name(o);}
    private List<Map<String,Object>> entries(IObject value)throws Exception{
        var rows=new ArrayList<Map<String,Object>>();ExtractedMap extracted;
        if(value.getClazz().getName().startsWith("java.util.Collections$Synchronized")){IObject nested=object(value.resolveValue("m"));if(nested!=null)return entries(nested);}
        if(value.getClazz().getName().startsWith("it.unimi.dsi.fastutil.")&&value.getClazz().getName().contains("OpenHashMap")){
            IObject keys=object(value.resolveValue("key")),values=object(value.resolveValue("value"));
            if(keys instanceof IObjectArray k&&values instanceof IObjectArray v){long[] ka=k.getReferenceArray(),va=v.getReferenceArray();for(int i=0;i<ka.length;i++)if(ka[i]!=0&&va[i]!=0)rows.add(entry(heap.getObject(heap.mapAddressToId(ka[i])),heap.getObject(heap.mapAddressToId(va[i]))));}
            rows.sort(Comparator.comparingLong(row->-((Number)row.get("retained_bytes")).longValue()));return rows;
        }
        try{extracted=CollectionExtractionUtils.extractMap(value);}catch(Exception e){return List.of(map("error",e.toString()));}
        if(extracted==null)return rows;
        for(var item:extracted)if(item.getValue()!=null)rows.add(entry(item.getKey(),item.getValue()));
        rows.sort(Comparator.comparingLong(row->-((Number)row.get("retained_bytes")).longValue()));return rows;
    }
    private Map<String,Object> entry(IObject key,IObject target)throws Exception{var row=describe(target);row.put("key",name(key));row.put("value_id",target.getObjectId());if(target.getClazz().getName().equals("java.util.Optional")){IObject content=object(target.resolveValue("value"));if(content!=null)row.put("content",describe(content));}return row;}
    private List<Object> paths(int id)throws Exception{
        var excluded=new HashMap<IClass,Set<String>>();for(var cls:classes("java.lang.ref.Reference",true))excluded.put(cls,Set.of("referent"));
        var paths=heap.getPathsFromGCRoots(id,excluded);var rows=new ArrayList<Object>();
        for(int n=0;n<2;n++){int[] path=paths.getNextShortestPath();if(path==null)break;var chain=new ArrayList<Object>();
            for(int i=0;i<path.length;i++){IObject node=heap.getObject(path[i]);var row=describe(node);
                if(i>0){var edges=new ArrayList<String>();for(var reference:node.getOutboundReferences())if(reference.getObjectId()==path[i-1])edges.add(reference.getName());row.put("holds_previous_via",edges);}
                if(heap.isGCRoot(path[i]))row.put("gc_root",GCRootInfo.getTypeSetAsString(heap.getGCRootInfo(path[i])));chain.add(row);
            }rows.add(chain);
        }return rows;
    }
    private static Map<String,Object> map(Object... pairs){var result=new LinkedHashMap<String,Object>();for(int i=0;i<pairs.length;i+=2)result.put((String)pairs[i],pairs[i+1]);return result;}
    private static String json(Object value){
        if(value==null)return "null";if(value instanceof Number||value instanceof Boolean)return value.toString();
        if(value instanceof Map<?,?> map){var join=new StringJoiner(",","{","}");for(var entry:map.entrySet())join.add(json(entry.getKey().toString())+":"+json(entry.getValue()));return join.toString();}
        if(value instanceof Iterable<?> list){var join=new StringJoiner(",","[","]");for(var item:list)join.add(json(item));return join.toString();}
        String s=value.toString();var out=new StringBuilder("\"");for(int i=0;i<s.length();i++){char c=s.charAt(i);switch(c){case '\\'->out.append("\\\\");case '"'->out.append("\\\"");case '\n'->out.append("\\n");case '\r'->out.append("\\r");case '\t'->out.append("\\t");default->{if(c<32)out.append(String.format("\\u%04x",(int)c));else out.append(c);}}}return out.append('"').toString();
    }
}
