package com.tonywww.elder_bosses.boss.malenia.source;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** c2120 evidence only. Minecraft balance and encounter policy live outside this bank. */
public final class MaleniaSourceBank {
    public record Event(int index, int type, double start, double end, JsonObject fields,
                        JsonObject attack, JsonObject bullet) {
        public int stateInfo() { return fields.has("State Info") ? fields.get("State Info").getAsInt() : 0; }
    }
    public record Clip(int id, int poseId, double duration, MaleniaSourceMotion motion, List<Event> events) {}
    public record Anchor(int bone, MaleniaSourcePose.Point point) {}
    private static final class Holder { static final MaleniaSourceBank BANK = new MaleniaSourceBank(); }
    public static MaleniaSourceBank instance() { return Holder.BANK; }
    private final Map<Integer, Clip> clips = new LinkedHashMap<>();
    private final Map<Integer, Anchor> anchors = new LinkedHashMap<>();
    private final Map<String, List<List<Integer>>> chains = new LinkedHashMap<>();
    private final Map<Integer, Integer> secondPhase = new LinkedHashMap<>();
    private final List<Double> phantomSpawnSeconds;
    private final Map<Integer, MaleniaSourcePose> poses = new LinkedHashMap<>(32, .75F, true);

    private MaleniaSourceBank() {
        var document = read("boss/malenia/source_bank.json");
        if (!document.get("character").getAsString().equals("c2120")) throw new IllegalStateException("Wrong source character");
        for (var entry : document.getAsJsonObject("clips").entrySet()) {
            int id = Integer.parseInt(entry.getKey()); var value = entry.getValue().getAsJsonObject();
            var events = new ArrayList<Event>();
            for (var e : value.getAsJsonArray("events")) {
                var event = e.getAsJsonObject();
                events.add(new Event(event.get("index").getAsInt(), event.get("type").getAsInt(),
                        event.get("start").getAsDouble(), event.get("end").getAsDouble(), event.getAsJsonObject("fields"),
                        optionalObject(event,"attack"), optionalObject(event,"bullet")));
            }
            var motion = value.get("root_motion"); var samples = new ArrayList<MaleniaSourceMotion.Sample>();
            long duration = 0;
            if (motion != null && !motion.isJsonNull()) {
                var m = motion.getAsJsonObject(); duration = Math.round(m.get("duration_seconds").getAsDouble()*1_000_000);
                for (var s : m.getAsJsonArray("samples_xyzw")) {
                    var a = s.getAsJsonArray(); samples.add(new MaleniaSourceMotion.Sample(a.get(0).getAsDouble(),
                            a.get(1).getAsDouble(),a.get(2).getAsDouble(),a.get(3).getAsDouble()));
                }
            }
            clips.put(id,new Clip(id,value.get("pose_id").getAsInt(),value.get("duration").getAsDouble(),new MaleniaSourceMotion(duration,samples),List.copyOf(events)));
        }
        for (var e : document.getAsJsonObject("attachments").entrySet()) {
            var a=e.getValue().getAsJsonObject();var p=a.getAsJsonArray("point");
            anchors.put(Integer.parseInt(e.getKey()),new Anchor(a.get("bone").getAsInt(),
                    new MaleniaSourcePose.Point(p.get(0).getAsDouble(),p.get(1).getAsDouble(),p.get(2).getAsDouble())));
        }
        for (var e : document.getAsJsonObject("chains").entrySet()) {
            var options=new ArrayList<List<Integer>>();
            for (var option : e.getValue().getAsJsonArray()) {
                var ids=new ArrayList<Integer>();for(var id : option.getAsJsonArray()) ids.add(id.getAsInt());
                ids.forEach(this::clip); options.add(List.copyOf(ids));
            }
            chains.put(e.getKey(),List.copyOf(options));
        }
        document.getAsJsonObject("phase_two_variants").entrySet().forEach(e -> secondPhase.put(Integer.parseInt(e.getKey()),e.getValue().getAsInt()));
        phantomSpawnSeconds=clip(3037).events().stream().filter(e->e.type()==67
                && e.fields().get("SpEffect ID").getAsInt()>=18451 && e.fields().get("SpEffect ID").getAsInt()<=18454)
                .map(Event::start).toList();
    }
    public double phantomSpawnSeconds(int index) {return phantomSpawnSeconds.get(index);}
    public Clip clip(int id) {
        var clip=clips.get(id);if(clip==null) throw new IllegalArgumentException("Missing Malenia source clip "+id);return clip;
    }
    public Anchor anchor(int id) {
        var anchor=anchors.get(id);if(anchor==null) throw new IllegalArgumentException("Missing Malenia dummy "+id);return anchor;
    }
    public List<List<Integer>> chains(String action) { return chains.get(action); }
    public int phaseTwo(int id) { return secondPhase.getOrDefault(id,id); }
    public synchronized MaleniaSourcePose pose(int id) {
        id=clip(id).poseId();
        var found=poses.get(id);if(found!=null)return found;
        try (var rig=reader("boss/malenia/source_rig.json");var geo=reader("geo/malenia/malenia.geo.json")) {
            var animation=com.tonywww.elder_bosses.animation.CompactAnimation.packaged(
                    "animations/malenia/source/"+clipName(id)+".animation.json",name->name.startsWith("frame_"))
                    .clip("animation.malenia."+clipName(id));
            found=MaleniaSourcePose.load(rig,geo,animation,id);poses.put(id,found);
            if(poses.size()>24)poses.remove(poses.keySet().iterator().next());return found;
        } catch(java.io.IOException e) {throw new IllegalStateException("Cannot load c2120 pose "+id,e);}
    }
    public int bladeWindow(int id,double seconds) {
        // Kicks, landing shocks and Waterfowl's radial damage do not sweep the sword.
        if (id==3022 || id==3019 || id==20002 || id==3015) return -1;
        for(var event:clip(id).events()) {
            if(event.type()!=1 || event.attack()==null || seconds<event.start() || seconds>=event.end()) continue;
            if ((id==3010 || id==3038 || id==1003010) && event.attack().get("hit0_Radius").getAsDouble()>=2) continue;
            return event.index();
        }
        return -1;
    }
    public static String clipName(int id) { return "source_"+String.format(java.util.Locale.ROOT,"%07d",id); }
    private static JsonObject read(String path) {
        try(var input=reader(path)) {return JsonParser.parseReader(input).getAsJsonObject();}
        catch(java.io.IOException e) {throw new IllegalStateException("Cannot load "+path,e);}
    }
    private static JsonObject optionalObject(JsonObject object,String key) {
        var value=object.get(key);return value==null || value.isJsonNull()?null:value.getAsJsonObject();
    }
    private static InputStreamReader reader(String path) {
        var input=MaleniaSourceBank.class.getClassLoader().getResourceAsStream("assets/elder_bosses/"+path);
        if(input==null)throw new IllegalStateException("Missing migration resource "+path);
        return new InputStreamReader(input,StandardCharsets.UTF_8);
    }
}
