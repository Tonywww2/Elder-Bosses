package com.tonywww.elder_bosses.boss.promisedconsort.config;

import com.google.gson.*;
import com.tonywww.elder_bosses.boss.promisedconsort.source.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Current original-only skill configuration. No legacy field aliases or migrations. */
public record PromisedConsortSourceConfigSnapshot(Map<String,Double> numbers,Map<String,Boolean> flags,int transitionDurationTicks) {
    public PromisedConsortSourceConfigSnapshot(Map<String,Double> numbers,Map<String,Boolean> flags) {this(numbers,flags,140);}
    public static final String RESOURCE="/assets/elder_bosses/boss/promised_consort/source_config_defaults.json";
    public PromisedConsortSourceConfigSnapshot {
        if(transitionDurationTicks<1 || transitionDurationTicks>com.tonywww.elder_bosses.network.NetworkLimits.MAX_TICKS)
            throw new IllegalArgumentException("Invalid phase transition duration");
        numbers=Map.copyOf(numbers);flags=Map.copyOf(flags);
        var numericKeys=new HashSet<String>();var flagKeys=new HashSet<String>();
        for(var field:definition().getAsJsonArray("fields")) {
            var row=field.getAsJsonObject();String key=row.get("path").getAsString(),type=row.get("type").getAsString();
            if(type.equals("boolean")) {flagKeys.add(key);continue;}
            numericKeys.add(key);Double value=numbers.get(key);
            if(value==null || !Double.isFinite(value) || value<row.get("min").getAsDouble() || value>row.get("max").getAsDouble()
                    || type.equals("integer") && value!=Math.rint(value)) throw new IllegalArgumentException("Invalid source config: "+key);
        }
        if(!numericKeys.equals(numbers.keySet()) || !flagKeys.equals(flags.keySet())) throw new IllegalArgumentException("Incomplete original skill config snapshot");
    }
    private static final class Definition {
        static final JsonObject VALUE=loadDefinition();
        static final Map<String,Double> CONSTANTS=constants();
        static final Map<String,Boolean> FLAGS=flags();
        private static Map<String,Double> constants() {
            var values=new LinkedHashMap<String,Double>();
            VALUE.getAsJsonObject("constants").entrySet().forEach(e->values.put(e.getKey(),e.getValue().getAsDouble()));
            return Map.copyOf(values);
        }
        private static Map<String,Boolean> flags() {
            var values=new LinkedHashMap<String,Boolean>();
            VALUE.getAsJsonObject("constant_flags").entrySet().forEach(e->values.put(e.getKey(),e.getValue().getAsBoolean()));
            return Map.copyOf(values);
        }
    }
    public static JsonObject definition() {return Definition.VALUE;}
    private static JsonObject loadDefinition() {
        var stream=PromisedConsortSourceConfigSnapshot.class.getResourceAsStream(RESOURCE);
        if(stream==null) throw new IllegalStateException("Missing original skill config definition");
        try(var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)) {return JsonParser.parseReader(reader).getAsJsonObject();}
        catch(java.io.IOException e) {throw new IllegalStateException(e);}
    }
    public double number(String key) {
        var value=numbers.get(key);
        if(value==null) value=Definition.CONSTANTS.get(key);
        if(value==null) throw new IllegalArgumentException("Missing skill parameter: "+key);
        return value;
    }
    public boolean enabled(int act) {return flags.getOrDefault("entries.act"+act+".enabled",false);}
    public boolean flag(String key) {return flags.getOrDefault(key,Definition.FLAGS.getOrDefault(key,false));}
    public double optional(String key,double fallback) {return numbers.getOrDefault(key,Definition.CONSTANTS.getOrDefault(key,fallback));}
    public String segment(int tae) {return "animations.a"+tae+".";}
    public double rangeFactor() {return number("range_percent")/100;}
    public double motionScale(int tae) {return number(segment(tae)+"range_multiplier");}
    public double range(int tae) {return motionScale(tae)*rangeFactor();}
    public PromisedConsortSourceTimeWarp warp(int tae) {
        var phases=definition().getAsJsonObject("source_phases").getAsJsonArray(Integer.toString(tae));
        // The entire cinematic has one public duration, shared with the common combat snapshot.
        if(tae==20011) return new PromisedConsortSourceTimeWarp(0,phases.get(0).getAsLong()+phases.get(1).getAsLong()+phases.get(2).getAsLong(),0,
                0,transitionDurationTicks*50_000L,0);
        String prefix=segment(tae);
        return new PromisedConsortSourceTimeWarp(phases.get(0).getAsLong(),phases.get(1).getAsLong(),phases.get(2).getAsLong(),
                Math.round(number(prefix+"windup_ticks")*50_000),Math.round(number(prefix+"active_ticks")*50_000),Math.round(number(prefix+"recovery_ticks")*50_000));
    }
    public PromisedConsortSourceBank configure(PromisedConsortSourceBank bank) {
        var warps=new LinkedHashMap<Integer,PromisedConsortSourceTimeWarp>();bank.clips().keySet().forEach(id->warps.put(id,warp(id)));
        var clips=new LinkedHashMap<>(bank.clips());var meteor=bank.requireClip(3024);
        // MC charge contact lasts through the source charge/invulnerability gate.
        // Keep the original evidence, event identity, damage and animation untouched.
        long chargeEnd=meteor.events().stream().filter(e->e.type()==0 && bank.jumpTables().get(3024).get(e.index()).id()==39)
                .mapToLong(e->e.endMicros()).filter(t->t>=0).max().orElseThrow();
        var events=meteor.events().stream().map(e->e.type()==1
                ?new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeline.Event(
                    e.index(),e.type(),e.startMicros(),Math.max(e.endMicros(),chargeEnd),e.stateInfo(),e.referenceId()):e).toList();
        clips.put(3024,new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeline.Clip(
                meteor.taeId(),meteor.hkxId(),meteor.durationMicros(),events));
        for(int id:new int[]{3031,3033,3034}) {
            var dash=bank.requireClip(id);
            long dashBegin=dash.events().stream().filter(e->e.type()==760).mapToLong(e->e.startMicros()).min().orElseThrow();
            var dashEvents=dash.events().stream().map(e->e.type()==1
                    ?new PromisedConsortSourceTimeline.Event(e.index(),e.type(),dashBegin,e.endMicros(),e.stateInfo(),e.referenceId()):e).toList();
            clips.put(id,new PromisedConsortSourceTimeline.Clip(dash.taeId(),dash.hkxId(),dash.durationMicros(),dashEvents));
        }
        return new PromisedConsortSourceBank(clips,bank.cloneChains(),bank.motions(),bank.jumpTables(),warps);
    }
    public JsonObject override(String kind,int id,JsonObject original) {
        var result=original.deepCopy();String prefix=kind+".a"+id+".";
        Definition.CONSTANTS.forEach((key,value)->{if(key.startsWith(prefix) && original.has(key.substring(prefix.length()))) result.addProperty(key.substring(prefix.length()),value);});
        numbers.forEach((key,value)->{if(key.startsWith(prefix) && original.has(key.substring(prefix.length()))) result.addProperty(key.substring(prefix.length()),value);});
        if(kind.equals("projectiles") && result.has("dist")) result.addProperty("dist",result.get("dist").getAsDouble()*rangeFactor());
        return result;
    }
    public static PromisedConsortSourceConfigSnapshot defaults() {
        var n=new LinkedHashMap<String,Double>();var f=new LinkedHashMap<String,Boolean>();
        for(var v:definition().getAsJsonArray("fields")) {var row=v.getAsJsonObject();String path=row.get("path").getAsString();
            if(row.get("type").getAsString().equals("boolean")) f.put(path,row.get("default").getAsBoolean());else n.put(path,row.get("default").getAsDouble());}
        return new PromisedConsortSourceConfigSnapshot(n,f);
    }
}
