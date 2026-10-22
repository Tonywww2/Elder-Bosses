package com.tonywww.elder_bosses.memorycheck;

import com.google.gson.*;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Same client fixture on both sides. Has no link to any Elder Bosses class. */
public final class MemoryClient {
    private static final MemoryMXBean MEMORY=ManagementFactory.getMemoryMXBean();
    private static final List<JsonObject> samples=new ArrayList<>();
    private static final List<java.lang.ref.WeakReference<Object>> oldWorlds=new ArrayList<>();
    private static final List<java.lang.ref.WeakReference<Object>> oldServers=new ArrayList<>();
    private static volatile String stage="title";
    private static volatile boolean reloadReady;
    private static volatile boolean sourceCachesReady;
    private static volatile RuntimeException sourceCachesFailure;
    private static boolean initialized,hasMod,configured;
    private static int ticks,worldIndex,reloads;
    private static long started=System.nanoTime();
    private static int actualFrames;
    private static final Path OUTPUT=Path.of("memory-results.json");
    private static final Path PROFILE_REQUEST=Path.of("snapshot-request.json");
    private static void init() {
        initialized=true;
        hasMod=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(id("elder_bosses:promised_consort"));
        boolean expected=!System.getProperty("elder.memory.case","with").equals("without");
        if(expected!=hasMod)throw new AssertionError("Wrong A/B installation: expected mod="+expected+" actual="+hasMod);
        try{Files.writeString(Path.of("client.pid"),Long.toString(ProcessHandle.current().pid()));}catch(Exception e){throw new IllegalStateException(e);}
        var executor=Executors.newSingleThreadScheduledExecutor(r->{var t=new Thread(r,"Memory sampler");t.setDaemon(true);return t;});
        executor.scheduleAtFixedRate(()->{
            try{var row=usage();row.addProperty("stage",stage);Files.writeString(Path.of("memory-timeline.jsonl"),row+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception e){e.printStackTrace();}
        },0,100,TimeUnit.MILLISECONDS);
        System.out.println("MEMORY_CHECK initialized mod="+hasMod+" pid="+ProcessHandle.current().pid());
    }
    private static net.minecraft.resources.ResourceLocation id(String text){
        // ResourceLocation's constructor became private in 1.21; parse exists in both versions.
        return net.minecraft.resources.ResourceLocation.tryParse(text);
    }
    private static JsonObject usage(){
        var row=new JsonObject();row.addProperty("seconds",(System.nanoTime()-started)/1e9);
        var heap=MEMORY.getHeapMemoryUsage();row.addProperty("heap_used",heap.getUsed());row.addProperty("heap_committed",heap.getCommitted());row.addProperty("heap_max",heap.getMax());
        row.addProperty("nonheap_used",MEMORY.getNonHeapMemoryUsage().getUsed());
        var buffers=new JsonObject();for(var b:ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class))buffers.addProperty(b.getName(),b.getMemoryUsed());row.add("buffers",buffers);
        long collections=0,time=0;for(var gc:ManagementFactory.getGarbageCollectorMXBeans()){collections+=gc.getCollectionCount();time+=gc.getCollectionTime();}
        row.addProperty("gc_count",collections);row.addProperty("gc_ms",time);return row;
    }
    private static JsonArray queryRoots(){
        var roots=new JsonArray();
        try{
            var parser=Class.forName("software.bernie.geckolib.core.molang.MolangParser");
            var variables=(Map<?,?>)parser.getField("VARIABLES").get(null);
            for(var e:variables.entrySet())walkQuery(e.getValue(),e.getKey().toString(),0,Collections.newSetFromMap(new IdentityHashMap<>()),roots);
        }catch(ClassNotFoundException ignored){}catch(Exception e){throw new IllegalStateException(e);}
        return roots;
    }
    private static void walkQuery(Object value,String path,int depth,Set<Object> seen,JsonArray roots)throws Exception{
        if(value==null||depth>6||!seen.add(value))return;
        if(value instanceof net.minecraft.client.multiplayer.ClientLevel){roots.add(path+" -> ClientLevel");return;}
        if(value instanceof net.minecraft.world.entity.Entity entity){roots.add(path+" -> "+entity.getType()+" removed="+entity.isRemoved());return;}
        String name=value.getClass().getName();
        if(!(name.contains("Lambda")||name.startsWith("software.bernie.geckolib")||name.contains("Supplier")))return;
        for(Class<?> cls=value.getClass();cls!=null&&cls!=Object.class;cls=cls.getSuperclass())for(var f:cls.getDeclaredFields()){
            if(java.lang.reflect.Modifier.isStatic(f.getModifiers())||f.getType().isPrimitive())continue;
            if(f.trySetAccessible())walkQuery(f.get(value),path+"."+f.getName(),depth+1,seen,roots);
        }
    }
    private static void checkpoint(String label){
        var mc=Minecraft.getInstance();var row=usage();row.addProperty("label",label);row.addProperty("world",worldIndex);row.addProperty("mod_present",hasMod);
        int retained=0;var indices=new JsonArray();for(int i=0;i<oldWorlds.size();i++)if(oldWorlds.get(i).get()!=null){retained++;indices.add(i+1);}row.addProperty("old_client_worlds_retained",retained);row.add("retained_world_indices",indices);
        int servers=0;for(var s:oldServers)if(s.get()!=null)servers++;row.addProperty("old_integrated_servers_retained",servers);
        if(hasMod)row.add("gecko_query_references",queryRoots());
        if(mc.level!=null)row.addProperty("entities",mc.level.getEntityCount());
        samples.add(row);System.out.println("MEMORY_CHECK "+row);write(false);
        if(label.equals("disconnect-final")&&hasMod&&row.getAsJsonArray("gecko_query_references").size()>0)throw new AssertionError("Gecko query still retains world/entity after disconnect");
    }
    private static void write(boolean complete){
        var out=new JsonObject();out.addProperty("complete",complete);out.addProperty("case",System.getProperty("elder.memory.case"));out.addProperty("mod_present",hasMod);out.addProperty("java",System.getProperty("java.runtime.version"));
        out.addProperty("jvm_args",ManagementFactory.getRuntimeMXBean().getInputArguments().toString());out.addProperty("client_ticks",actualFrames);
        out.add("checkpoints",new Gson().toJsonTree(samples));
        try{Files.writeString(OUTPUT,new GsonBuilder().setPrettyPrinting().create().toJson(out));}catch(Exception e){throw new IllegalStateException(e);}
    }
    private static void stage(String next){stage=next;ticks=0;System.out.println("MEMORY_CHECK stage="+next);}
    private static void createWorld(){
        worldIndex++;configured=false;stage("loading-world");var mc=Minecraft.getInstance();
        try{
            var settings=new LevelSettings("Memory comparison",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
            java.util.function.Function<net.minecraft.core.RegistryAccess,net.minecraft.world.level.levelgen.WorldDimensions> dimensions=
                registry->registry.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions();
            var flows=mc.createWorldOpenFlows();var method=Arrays.stream(flows.getClass().getMethods()).filter(m->m.getName().equals("createFreshLevel")).findFirst().orElseThrow();
            String name="memory-world-"+worldIndex+"-"+System.currentTimeMillis();
            if(method.getParameterCount()==4)method.invoke(flows,name,settings,new WorldOptions(7L,false,false),dimensions);
            else method.invoke(flows,name,settings,new WorldOptions(7L,false,false),dimensions,mc.screen);
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    private static void disconnect(){
        var mc=Minecraft.getInstance();oldWorlds.add(new java.lang.ref.WeakReference<>(mc.level));
        oldServers.add(new java.lang.ref.WeakReference<>(mc.getSingleplayerServer()));
        mc.level.disconnect();
        try{
            java.lang.reflect.Method method;
            try{method=mc.getClass().getMethod("disconnect",net.minecraft.client.gui.screens.Screen.class);}
            catch(NoSuchMethodException e){method=mc.getClass().getMethod("clearLevel",net.minecraft.client.gui.screens.Screen.class);}
            method.invoke(mc,new TitleScreen());
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        stage("disconnected");
    }
    private static void reload(){
        stage("reloading");reloadReady=false;
        Minecraft.getInstance().reloadResourcePacks().whenComplete((unused,error)->{
            if(error!=null)throw new IllegalStateException("Reload failed",error);reloadReady=true;
        });
    }
    private static void setup(){
        configured=true;var mc=Minecraft.getInstance();mc.setScreen(null);mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        mc.getSingleplayerServer().execute(()->{
            var s=mc.getSingleplayerServer();for(String command:List.of("time set noon","gamerule doDaylightCycle false","gamerule doMobSpawning false","weather clear","tp @p 0 -60 0 0 10"))s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),command);
        });stage("world-idle");
    }
    private static void equip(){
        if(!hasMod)return;var mc=Minecraft.getInstance();
        mc.getSingleplayerServer().execute(()->{
            try{
                var p=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id("elder_bosses:great_rune_arc"));
                var arc=new net.minecraft.world.item.ItemStack(item);var data=new net.minecraft.nbt.CompoundTag();data.putInt("MaxActiveRunes",3);
                var dataClass=Class.forName("com.tonywww.elder_bosses.platforms.item.PlatformRuneArcData");
                dataClass.getMethod("write",net.minecraft.world.item.ItemStack.class,net.minecraft.nbt.CompoundTag.class).invoke(null,arc,data);
                var runeClass=Class.forName("com.tonywww.elder_bosses.item.GreatRune");
                for(var rune:runeClass.getEnumConstants()){
                    var runeItem=(net.minecraft.world.item.Item)runeClass.getMethod("item").invoke(rune);
                    dataClass.getMethod("store",net.minecraft.world.item.ItemStack.class,net.minecraft.world.item.ItemStack.class,net.minecraft.world.entity.player.Player.class).invoke(null,arc,new net.minecraft.world.item.ItemStack(runeItem),p);
                    dataClass.getMethod("toggle",net.minecraft.world.item.ItemStack.class,runeClass).invoke(null,arc,rune);
                }
                boolean equipped=top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).map(inventory->{
                    var slot=inventory.getCurios().get("great_rune");if(slot==null)return false;
                    slot.getStacks().setStackInSlot(0,arc);return true;
                }).orElse(false);
                if(!equipped)throw new AssertionError("Missing rune slot");
            }catch(Exception e){throw new IllegalStateException("Rune fixture failed",e);}
        });
    }
    private static void bosses(boolean spawn){
        if(!hasMod)return;var mc=Minecraft.getInstance();mc.getSingleplayerServer().execute(()->{
            var s=mc.getSingleplayerServer();var source=s.createCommandSourceStack();
            if(spawn){
                var player=s.getPlayerList().getPlayers().get(0);
                for(String command:List.of("summon elder_bosses:promised_consort 3 -60 -8","summon elder_bosses:malenia -3 -60 -8"))s.getCommands().performPrefixedCommand(source,command);
                for(var entity:player.serverLevel().getAllEntities())if(entity instanceof net.minecraft.world.entity.Mob mob && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("elder_bosses"))mob.setTarget(player);
            } else {
                var level=s.getPlayerList().getPlayers().get(0).serverLevel();var remove=new ArrayList<net.minecraft.world.entity.Entity>();
                for(var entity:level.getAllEntities())if(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("elder_bosses"))remove.add(entity);
                remove.forEach(net.minecraft.world.entity.Entity::discard);
            }
        });
    }
    private static void haloBufferProbe(boolean legacy){
        if(!hasMod)return;
        try{
            var row=new JsonObject();
            // A fresh source avoids corrupting the game's real pending entity batch.
            Class<?> storage;
            try{storage=Class.forName("com.mojang.blaze3d.vertex.ByteBufferBuilder");}
            catch(ClassNotFoundException e){storage=Class.forName("com.mojang.blaze3d.vertex.BufferBuilder");}
            Object memory=storage.getConstructor(int.class).newInstance(65536);
            var source=(net.minecraft.client.renderer.MultiBufferSource.BufferSource)net.minecraft.client.renderer.MultiBufferSource.class.getMethod("immediate",storage).invoke(null,memory);
            var type=net.minecraft.client.renderer.RenderType.entityTranslucent(id("minecraft:textures/entity/player/wide/steve.png"));
            var retained=source.getBuffer(type);
            Object formatOwner=storage.getSimpleName().equals("BufferBuilder")?memory:retained;
            row.addProperty("consumer",retained.getClass().getName());
            java.lang.reflect.Field format=null;
            for(Class<?> cls=formatOwner.getClass();cls!=null;cls=cls.getSuperclass())for(var field:cls.getDeclaredFields())if(field.getType()==com.mojang.blaze3d.vertex.VertexFormat.class){format=field;break;}
            if(format==null)throw new AssertionError("Cannot inspect real entity vertex format");format.setAccessible(true);Object before=format.get(formatOwner);
            var halo=Class.forName("com.tonywww.elder_bosses.platforms.client.GreatRuneHaloRenderer");
            var rune=Class.forName("com.tonywww.elder_bosses.item.GreatRune").getEnumConstants()[0];
            var pose=new com.mojang.blaze3d.vertex.PoseStack().last();
            try{
                if(legacy)throw new NoSuchMethodException("Explicit legacy regression probe");
                halo.getMethod("drawDirect",com.mojang.blaze3d.vertex.PoseStack.Pose.class,List.class,float.class).invoke(null,pose,List.of(rune),20f);
                row.addProperty("path","isolated-direct");
            }catch(NoSuchMethodException e){
                halo.getMethod("draw",com.mojang.blaze3d.vertex.PoseStack.Pose.class,net.minecraft.client.renderer.MultiBufferSource.class,List.class,float.class).invoke(null,pose,source,List.of(rune),20f);
                row.addProperty("path","original-shared");
            }
            Object after=format.get(formatOwner);row.addProperty("entity_format_preserved",before.equals(after));row.addProperty("before",before.toString());row.addProperty("after",after.toString());
            // Forge's all-attributes fast entry point is used by entity renderers.
            try{
                var method=Arrays.stream(com.mojang.blaze3d.vertex.VertexConsumer.class.getMethods()).filter(m->m.getName().equals("vertex")&&m.getParameterCount()==14).findFirst();
                if(method.isPresent()){method.get().invoke(retained,0f,0f,0f,1f,1f,1f,1f,0f,0f,0,15728880,0f,1f,0f);row.addProperty("retained_consumer_write","completed");}
            }catch(Exception e){row.addProperty("retained_consumer_write",String.valueOf(e.getCause()==null?e:e.getCause()));}
            try{source.endBatch();}catch(Exception e){row.addProperty("flush",e.toString());}
            if(memory instanceof AutoCloseable closeable)closeable.close();
            Files.writeString(Path.of(legacy?"halo-buffer-probe-legacy.json":"halo-buffer-probe.json"),new GsonBuilder().setPrettyPrinting().create().toJson(row));
            System.out.println("MEMORY_CHECK halo buffer probe "+row);
            if(row.get("path").getAsString().equals("isolated-direct")&&!row.get("entity_format_preserved").getAsBoolean())throw new AssertionError("Halo changed caller's vertex format");
        }catch(Exception e){throw new IllegalStateException("Halo ownership probe failed",e);}
    }
    public static void tick(){
        var mc=Minecraft.getInstance();
        if(mc.screen!=null && mc.screen.getClass().getSimpleName().equals("LoadingErrorScreen")) {
            try{
                var f=mc.screen.getClass().getDeclaredField("modLoadErrors");f.setAccessible(true);
                if(!((List<?>)f.get(mc.screen)).isEmpty())throw new AssertionError("Client has mod loading errors: "+f.get(mc.screen));
                mc.setScreen(new TitleScreen());
            }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        }
        if(!initialized){if(!(mc.screen instanceof TitleScreen)&&!(mc.screen!=null&&mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen")))return;init();}
        if(Boolean.getBoolean("elder.memory.profile")&&Files.exists(PROFILE_REQUEST))return;
        actualFrames++;ticks++;
        if(mc.screen!=null&&mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen"))mc.setScreen(new TitleScreen());
        if(Boolean.getBoolean("elder.memory.profile")){profileTick();return;}
        switch(stage){
            case "title" -> {if(!(mc.screen instanceof TitleScreen))return;if(ticks==100)System.gc();if(ticks>=140){checkpoint("title");createWorld();}}
            case "loading-world" -> {if(mc.level!=null&&mc.player!=null&&mc.getSingleplayerServer()!=null&&!configured)setup();}
            case "world-idle" -> {
                if(worldIndex==1&&ticks==80){haloBufferProbe(false);if(System.getProperty("elder.memory.case").equals("compat"))haloBufferProbe(true);}
                if(ticks==180||ticks==580||ticks==1180)System.gc();
                if(ticks==200||ticks==600||ticks==1200)checkpoint("world-idle-"+ticks);
                if((Boolean.getBoolean("elder.memory.quick")||System.getProperty("elder.memory.case").equals("compat"))&&ticks==200){equip();stage("entity-cycles");break;}
                if(worldIndex==1&&ticks==1200)reload();
                else if(worldIndex>1&&ticks==600){if(worldIndex==3){equip();stage("entity-cycles");}else disconnect();}
            }
            case "reloading" -> {if(reloadReady)stage("reload-settle");}
            case "reload-settle" -> {if(ticks==60)System.gc();if(ticks==100){checkpoint("reload-"+(++reloads));if(reloads<3)reload();else disconnect();}}
            case "disconnected" -> {if(ticks==100)System.gc();if(ticks==140){checkpoint("disconnected-"+worldIndex);if(worldIndex<3&&!Boolean.getBoolean("elder.memory.quick")&&!System.getProperty("elder.memory.case").equals("compat"))createWorld();else stage("finish");}}
            case "finish" -> {if(ticks==120)System.gc();if(ticks==160)checkpoint("disconnect-final");if(ticks==320){write(true);System.out.println("MEMORY_CHECK PASS");mc.stop();}}
            case "entity-cycles" -> {
                int phase=ticks%400;
                if(phase==1)bosses(true);if(phase==280)bosses(false);if(phase==360)System.gc();
                if(phase==380)checkpoint("entity-cycle-"+(ticks/400+1));
                if(phase==100){
                    mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                    if(mc.screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen creative) {
                        try{
                            var tab=net.minecraft.world.item.CreativeModeTabs.tabs().stream().filter(t->t.getType()==net.minecraft.world.item.CreativeModeTab.Type.INVENTORY).findFirst().orElseThrow();
                            var select=creative.getClass().getDeclaredMethod("selectTab",net.minecraft.world.item.CreativeModeTab.class);select.setAccessible(true);select.invoke(creative,tab);
                        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
                    }
                }
                if(phase==140)mc.setScreen(null);
                if(phase==120||phase==180)net.minecraft.client.Screenshot.grab(mc.gameDirectory,"memory-cycle-"+(ticks/400+1)+"-"+phase+".png",mc.getMainRenderTarget(),text->System.out.println("MEMORY_CHECK screenshot "+text.getString()));
                if(ticks%200==100)mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                if(ticks%200==0)mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                if(ticks==1200)disconnect();
            }
        }
    }

    /** Opt-in profiler handshake; the observer removes the request after synchronous jcmd capture. */
    private static void profileSnapshot(String label){
        checkpoint(label);
        try{
            MemoryProfileResources.capture(label);
            Files.writeString(PROFILE_REQUEST,"{\"label\":\""+label+"\",\"pid\":"+ProcessHandle.current().pid()+"}");
        }catch(Exception e){throw new IllegalStateException("Cannot request heap snapshot",e);}
    }
    private static void profileTick(){
        if(sourceCachesFailure!=null)throw sourceCachesFailure;
        var mc=Minecraft.getInstance();
        switch(stage){
            case "title" -> {if(!(mc.screen instanceof TitleScreen))return;if(ticks==100)System.gc();if(ticks==140){if(Boolean.getBoolean("elder.memory.sourceCaches"))checkpoint("title");else profileSnapshot("title");stage("profile-title-wait");}}
            case "profile-title-wait" -> createWorld();
            case "loading-world" -> {if(mc.level!=null&&mc.player!=null&&mc.getSingleplayerServer()!=null&&!configured)setup();}
            case "world-idle" -> {if(ticks==180)System.gc();if(ticks==220){if(Boolean.getBoolean("elder.memory.sourceCaches")){checkpoint("world-idle");stage("profile-caches-warming");warmSourceCaches();}else{profileSnapshot("world-idle");stage("profile-idle-wait");}}}
            case "profile-caches-warming" -> {if(sourceCachesReady)stage("profile-caches-settle");}
            case "profile-caches-settle" -> {if(ticks==100)System.gc();if(ticks==140){profileSnapshot("source-caches-warm");stage("profile-caches-wait");}}
            case "profile-caches-wait" -> disconnect();
            case "profile-idle-wait" -> {equip();if(Boolean.getBoolean("elder.memory.actions")){stage("profile-actions");}else{bosses(true);stage("profile-bosses");}}
            case "profile-actions" -> {MemoryActionExercise.tick(ticks);if(ticks==1580)System.gc();if(ticks>=1620&&MemoryActionExercise.ready()){profileSnapshot("actions-warm");stage("profile-active-wait");}}
            case "profile-bosses" -> {if(ticks==400)System.gc();if(ticks==440){profileSnapshot("bosses-active");stage("profile-active-wait");}}
            case "profile-active-wait" -> {bosses(false);reload();}
            case "reloading" -> {if(reloadReady)stage("reload-settle");}
            case "reload-settle" -> {if(ticks==80)System.gc();if(ticks==120){reloads++;if(reloads==3)profileSnapshot("reload-3");else checkpoint("reload-"+reloads);stage("profile-reload-wait");}}
            case "profile-reload-wait" -> {if(reloads<3)reload();else disconnect();}
            case "disconnected" -> {if(ticks==100)System.gc();if(ticks==140){profileSnapshot("disconnected");stage("finish");}}
            case "finish" -> {if(ticks==160){write(true);System.out.println("MEMORY_CHECK PROFILE PASS");mc.stop();}}
        }
    }
    /** Controlled all-clip exercise of the existing caches, separate from natural combat claims. */
    private static void warmSourceCaches(){
        if(!hasMod)throw new IllegalStateException("Cache exercise requires the project");
        Minecraft.getInstance().getSingleplayerServer().execute(()->{
            try{
                var consort=Class.forName("com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceAssets");
                var bank=consort.getMethod("bank").invoke(null);var clips=(Map<Integer,?>)bank.getClass().getMethod("clips").invoke(bank);
                var poseIds=new TreeSet<Integer>();for(var clip:clips.values())poseIds.add((Integer)clip.getClass().getMethod("hkxId").invoke(clip));
                for(int id:poseIds){consort.getMethod("pose",int.class).invoke(null,id);consort.getMethod("modelPose",int.class).invoke(null,id);}
                var malenia=Class.forName("com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank");var data=malenia.getMethod("instance").invoke(null);
                var field=malenia.getDeclaredField("clips");field.setAccessible(true);var ids=(Map<Integer,?>)field.get(data);
                for(int id:new TreeSet<>(ids.keySet()))malenia.getMethod("pose",int.class).invoke(data,id);
                sourceCachesReady=true;System.out.println("MEMORY_CHECK source caches exercised clips="+clips.size()+"/"+ids.size());
            }catch(Exception e){sourceCachesFailure=new IllegalStateException("Source cache profiling failed",e);}
        });
    }
}
