package com.tonywww.elder_bosses.memorycheck;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.GameType;

/** Opt-in actual source execution and separate phantom renderer checks, isolated from release code. */
final class MemoryActionExercise {
    private static volatile RuntimeException failure;
    private static volatile boolean ready;
    private static int observedClones,observedSourceFrames,phantomSamples;
    private static final JsonArray observations=new JsonArray();
    static boolean ready(){if(failure!=null)throw failure;return ready;}
    static void tick(int ticks){
        if(failure!=null)throw failure;var mc=Minecraft.getInstance();
        if(ticks==1||ticks==321||ticks==641||ticks==961){
            int act=ticks==1?18:ticks==321?14:ticks==641?20:0;
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            mc.getSingleplayerServer().execute(()->{
                try{
                    var server=mc.getSingleplayerServer();var player=server.getPlayerList().getPlayers().get(0);var level=player.serverLevel();
                    var discard=new ArrayList<Entity>();for(var entity:level.getAllEntities())if(entity.getType().toString().contains("elder_bosses"))discard.add(entity);discard.forEach(Entity::discard);
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp @p 0 -60 12 180 0");
                    player.setGameMode(GameType.SURVIVAL);player.getAbilities().invulnerable=true;player.onUpdateAbilities();
                    String id=act==0?"elder_bosses:malenia":"elder_bosses:promised_consort";
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"summon "+id+" 0 -60 0");
                    for(var entity:level.getAllEntities())if(entity instanceof Mob mob&&entity.getType().toString().equals("entity."+id.replace(':','.'))){
                        mob.setTarget(player);
                        if(act==0){if(!(Boolean)entity.getClass().getMethod("beginEncounter",int.class).invoke(entity,1))throw new AssertionError("Malenia did not start");}
                        else{
                            var phase=Class.forName("com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortPhase");
                            Object second=Arrays.stream(phase.getEnumConstants()).filter(x->x.toString().equals("PHASE_TWO")).findFirst().orElseThrow();
                            entity.getClass().getMethod("beginSourceAcceptance",net.minecraft.server.level.ServerPlayer.class,int.class,phase).invoke(entity,player,act,second);
                        }
                    }
                }catch(Exception e){failure=new IllegalStateException("Action exercise failed",e);}
            });
        }
        if(ticks==1200)mc.getSingleplayerServer().execute(()->{
            try{for(var entity:mc.getSingleplayerServer().overworld().getAllEntities())if(entity.getType().toString().equals("entity.elder_bosses.malenia")){
                entity.getClass().getMethod("setHealth",float.class).invoke(entity,0f);
            }}catch(Exception e){failure=new IllegalStateException(e);}
        });
        if(ticks%20==0&&mc.level!=null){
            for(var entity:mc.level.entitiesForRendering())if(entity.getType().toString().contains("elder_bosses")){
                if(entity.getType().toString().contains("clone"))observedClones++;
                var row=new JsonObject();row.addProperty("tick",ticks);row.addProperty("type",entity.getType().toString());
                for(String method:List.of("animationClip","sourcePoseId","animationTime"))try{String value=String.valueOf(entity.getClass().getMethod(method).invoke(entity));row.addProperty(method,value);if(method.equals("animationClip")&&value.startsWith("source_"))observedSourceFrames++;}catch(NoSuchMethodException ignored){}catch(Exception e){throw new IllegalStateException(e);}
                observations.add(row);
                if(entity.getType().toString().equals("entity.elder_bosses.malenia")&&ticks%100==0)phantoms(entity);
            }
        }
        if(ticks==180||ticks==500||ticks==820||ticks==1140||ticks==1460){
            net.minecraft.client.Screenshot.grab(mc.gameDirectory,"action-"+ticks+".png",mc.getMainRenderTarget(),c->System.out.println("ACTION_CHECK screenshot "+c.getString()));
            try{MemoryProfileResources.capture("action-"+ticks);}catch(Exception e){throw new IllegalStateException(e);}
        }
        if(ticks==1600){
            try{
                // Force first-use arena definitions and a server datapack reload; validation and resource ownership must survive both.
                mc.getSingleplayerServer().execute(()->{
                    try{var server=mc.getSingleplayerServer();var previous=new HashMap<Class<?>,Object>();for(String cls:List.of("PlatformArenaWorldgen","PlatformMaleniaArenaWorldgen")){
                        var type=Class.forName("com.tonywww.elder_bosses.platforms.arena."+cls);
                        var first=(Optional<?>)type.getMethod("definition",net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager.class).invoke(null,server.getStructureManager());
                        var again=(Optional<?>)type.getMethod("definition",net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager.class).invoke(null,server.getStructureManager());
                        if(first.isEmpty()||first.get()!=again.orElse(null))throw new AssertionError("Arena lazy definition was not shared");
                        previous.put(type,first.get());
                    }
                    server.reloadResources(server.getPackRepository().getSelectedIds()).whenComplete((unused,error)->{
                        if(error!=null){failure=new IllegalStateException("Arena datapack reload failed",error);return;}
                        server.execute(()->{
                            try{
                                for(var entry:previous.entrySet()){
                                    var result=(Optional<?>)entry.getKey().getMethod("definition",net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager.class).invoke(null,server.getStructureManager());
                                    if(result.isEmpty()||result.get()==entry.getValue())throw new AssertionError("Arena definition did not refresh");
                                }
                                Files.writeString(Path.of("arena-lazy-validation.json"),"{\"first_use_shared\":true,\"datapack_reload_refreshed\":true}");ready=true;
                            }catch(Exception e){failure=new IllegalStateException("Arena reload validation failed",e);}
                        });
                    });
                    }catch(Exception e){failure=new IllegalStateException("Lazy arena first-use failed",e);}
                });
                var result=new JsonObject();result.addProperty("observed_clone_samples",observedClones);result.addProperty("source_animation_samples",observedSourceFrames);result.addProperty("phantom_pose_samples",phantomSamples);result.add("observations",observations);
                Files.writeString(Path.of("action-exercise.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
                if(observedClones==0||observedSourceFrames<20||phantomSamples<4)throw new AssertionError("Action fixture did not exercise clones/source poses/phantoms");
            }catch(Exception e){throw new IllegalStateException(e);}
        }
    }
    private static void phantoms(Entity boss){
        try{
            var rendererType=Class.forName("com.tonywww.elder_bosses.platforms.client.PlatformMaleniaPhantomRenderer");var renderer=rendererType.getConstructor().newInstance();var model=rendererType.getMethod("getGeoModel").invoke(renderer);
            Method resource=Arrays.stream(model.getClass().getMethods()).filter(m->m.getName().equals("getModelResource")&&!m.isBridge()).findFirst().orElseThrow();
            Object baked=model.getClass().getMethod("getBakedModel",net.minecraft.resources.ResourceLocation.class).invoke(model,resource.invoke(model,boss));
            Method prepare=rendererType.getMethod("preparePose",Class.forName("software.bernie.geckolib.cache.object.BakedGeoModel"),double.class,int.class,boolean.class);
            for(int i=0;i<4;i++){prepare.invoke(renderer,baked,.45,i,true);Object anchor=rendererType.getMethod("wingAnchor").invoke(renderer);if(anchor==null)throw new AssertionError("Missing phantom wing anchor");phantomSamples++;}
        }catch(Exception e){throw new IllegalStateException("Phantom compact pose failed",e);}
    }
}
