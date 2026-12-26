package com.tonywww.elder_bosses.platforms.region;

import com.tonywww.elder_bosses.region.LegacyRegion;
import com.tonywww.elder_bosses.region.RegionPlot;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Lives on the overworld, so a portal, its destination and all return records save together.
 * Accessed only on the server thread. Removing an entrance never frees or aliases its city. */
public final class RegionLedger extends SavedData {
    public record Address(String dimension, BlockPos gate, LegacyRegion region) {}
    public record Visit(State state, BlockPos returnPos, float yaw, float pitch) {}
    private record Destination(LegacyRegion region, RegionPlot plot) {}
    private final Map<Address,State> towns=new HashMap<>();
    private final Map<Destination,State> destinations=new HashMap<>();
    private final Map<LegacyRegion,Integer> next=new EnumMap<>(LegacyRegion.class);
    private final Map<UUID,Visit> visits=new HashMap<>();
    final Set<State> lastActive=new HashSet<>();
    final Map<UUID,RegionEvents.Recall> returns=new HashMap<>();
    final Map<UUID,Integer> soaking=new HashMap<>();

    public final class State {
        public final Address source;
        public final RegionPlot plot;
        private final int index;
        private final Set<String> flags=new HashSet<>();
        private final Map<UUID,String> rests=new HashMap<>();
        private final Map<UUID,Set<String>> collected=new HashMap<>();
        private final Map<String,Long> casualties=new HashMap<>();
        // A cache of already projected gates. Recheck after a restart, including partial chunk saves.
        final Set<String> removedGates=new HashSet<>();
        final Map<String,UUID> postIds=new HashMap<>();

        private State(Address source,int index){
            this.source=source;
            this.index=index;
            this.plot=RegionPlot.numbered(index);
        }

        public int number(){return index+1;}
        public boolean has(String flag){return flags.contains(flag);}
        public boolean open(String flag){
            if(flag.isEmpty() || !flags.add(flag))return false;
            setDirty();
            return true;
        }
        public boolean ready(Iterable<String> required){
            for(String key:required)if(!has(key))return false;
            return true;
        }
        public String checkpoint(UUID player){return rests.get(player);}
        public void rest(UUID player,String id){
            if(!id.equals(rests.put(player,id)))setDirty();
        }
        public boolean claim(UUID player,String id){
            if(!collected.computeIfAbsent(player,key->new HashSet<>()).add(id))return false;
            setDirty();
            return true;
        }
        public void fallen(String post,boolean permanent,long time){
            casualties.put(post,permanent?Long.MAX_VALUE:time+1200);
            setDirty();
        }
        public boolean absent(String post){return casualties.containsKey(post);}
        /** Evaluate vacancy before spawning. Only transitions mark the save dirty. */
        public void observe(String post,boolean occupied,long time){
            Long until=casualties.get(post);
            if(until==null || until==Long.MAX_VALUE)return;
            if(until>0 && until<=time)casualties.remove(post);
            else if(occupied && until!=0)casualties.put(post,0L);
            else if(!occupied && until==0)casualties.put(post,time+1200);
            else return;
            setDirty();
        }
        public boolean needsObservation(){return casualties.containsValue(0L);}
    }

    public static RegionLedger get(MinecraftServer server){
        var storage=server.overworld().getDataStorage();
        //? if forge {
        return storage.computeIfAbsent(RegionLedger::load,RegionLedger::new,"elder_bosses_regions");
        //?} else {
        /*return storage.computeIfAbsent(new SavedData.Factory<>(RegionLedger::new,
                (data,registries)->load(data),null),"elder_bosses_regions");
        *///?}
    }

    public State at(LegacyRegion region,RegionPlot plot){return destinations.get(new Destination(region,plot));}
    public Visit visit(UUID player){return visits.get(player);}
    public void enter(UUID player,Visit visit){visits.put(player,visit);setDirty();}
    public void leave(UUID player){if(visits.remove(player)!=null)setDirty();}

    public State resolve(Address source){
        var state=towns.get(source);
        if(state!=null)return state;
        int index=next.getOrDefault(source.region(),0);
        if(index>=RegionPlot.CAPACITY)return null;
        var created=bind(source,index);
        setDirty();
        return created;
    }

    private State bind(Address source,int index){
        var state=new State(source,index);
        if(towns.putIfAbsent(source,state)!=null || destinations.putIfAbsent(new Destination(source.region(),state.plot),state)!=null)
            throw new IllegalArgumentException("Duplicate region address or plot "+source);
        next.merge(source.region(),index+1,Math::max);
        return state;
    }

    private static RegionLedger load(CompoundTag root){
        var data=new RegionLedger();
        for(Tag item:root.getList("Plots",Tag.TAG_COMPOUND)){
            var tag=(CompoundTag)item;
            var address=new Address(tag.getString("From"),BlockPos.of(tag.getLong("Gate")),LegacyRegion.named(tag.getString("Region")));
            var state=data.bind(address,tag.getInt("Index"));
            for(Tag flag:tag.getList("Open",Tag.TAG_STRING))state.flags.add(flag.getAsString());
            var dead=tag.getCompound("Dead");
            for(String key:dead.getAllKeys())state.casualties.put(key,dead.getLong(key));
            if(state.needsObservation())data.lastActive.add(state);
            for(Tag visitor:tag.getList("Visitors",Tag.TAG_COMPOUND)){
                var v=(CompoundTag)visitor;
                UUID id=v.getUUID("Player");
                if(v.contains("Rest"))state.rests.put(id,v.getString("Rest"));
                for(Tag gift:v.getList("Found",Tag.TAG_STRING))
                    state.collected.computeIfAbsent(id,key->new HashSet<>()).add(gift.getAsString());
                if(v.contains("Return"))data.visits.put(id,new Visit(state,BlockPos.of(v.getLong("Return")),
                        v.getFloat("Yaw"),v.getFloat("Pitch")));
            }
        }
        return data;
    }

    private static ListTag strings(Set<String> values){
        var result=new ListTag();
        for(String value:values)result.add(StringTag.valueOf(value));
        return result;
    }

    //? if forge {
    @Override public CompoundTag save(CompoundTag root){
    //?} else {
    /*@Override public CompoundTag save(CompoundTag root,net.minecraft.core.HolderLookup.Provider registries){
    *///?}
        var plots=new ListTag();
        var active=new HashMap<State,Set<UUID>>();
        visits.forEach((id,visit)->active.computeIfAbsent(visit.state(),key->new HashSet<>()).add(id));
        for(State state:towns.values()){
            var tag=new CompoundTag();
            tag.putString("From",state.source.dimension());
            tag.putLong("Gate",state.source.gate().asLong());
            tag.putString("Region",state.source.region().dimension.location().getPath());
            tag.putInt("Index",state.index);
            tag.put("Open",strings(state.flags));
            var dead=new CompoundTag();
            state.casualties.forEach(dead::putLong);
            tag.put("Dead",dead);
            var users=new HashSet<>(state.rests.keySet());
            users.addAll(state.collected.keySet());
            users.addAll(active.getOrDefault(state,Set.of()));
            var list=new ListTag();
            for(UUID id:users){
                var v=new CompoundTag();
                v.putUUID("Player",id);
                if(state.rests.containsKey(id))v.putString("Rest",state.rests.get(id));
                if(state.collected.containsKey(id))v.put("Found",strings(state.collected.get(id)));
                Visit visit=visits.get(id);
                if(visit!=null && visit.state()==state){
                    v.putLong("Return",visit.returnPos().asLong());
                    v.putFloat("Yaw",visit.yaw());
                    v.putFloat("Pitch",visit.pitch());
                }
                list.add(v);
            }
            tag.put("Visitors",list);
            plots.add(tag);
        }
        root.put("Plots",plots);
        return root;
    }
}
