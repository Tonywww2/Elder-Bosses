import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceAssets;

/** Offline, cross-loader verification of the complete HKX audit and live GeckoLib curves. */
public class HkxBlockAuditCheck {
    private static long checks;
    private static final Path ASSETS=Path.of("src/main/resources/assets/elder_bosses");
    private static void check(boolean passed,String message) {
        checks++;
        if(!passed)throw new AssertionError(message);
    }
    private static JsonObject read(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
    private static String sha(Path path) throws Exception {
        return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
    }
    private static Object field(Object value,String field) throws Exception {
        return value.getClass().getMethod(field).invoke(value);
    }
    private static double gecko(List<?> keys,double tick) throws Exception {
        double total=0;
        for(Object key:keys) {
            double length=((Number)field(key,"length")).doubleValue();total+=length;
            double end=((Number)field(field(key,"endValue"),"get")).doubleValue();
            if(total>tick) {
                double start=((Number)field(field(key,"startValue"),"get")).doubleValue();
                return start+(end-start)*(tick-total+length)/length;
            }
        }
        return ((Number)field(field(keys.getLast(),"endValue"),"get")).doubleValue();
    }
    private record Key(double time,JsonArray vector) {}
    private static List<Key> keys(JsonObject channel) {
        var keys=new ArrayList<Key>();
        for(var key:channel.entrySet())keys.add(new Key(Double.parseDouble(key.getKey()),key.getValue().getAsJsonArray()));
        keys.sort(Comparator.comparingDouble(Key::time));return keys;
    }
    private static double linear(List<Key> keys,double time,int axis) {
        if(time<=keys.getFirst().time())return keys.getFirst().vector().get(axis).getAsDouble();
        for(int i=1;i<keys.size();i++)if(time<keys.get(i).time()) {
            Key a=keys.get(i-1),b=keys.get(i);
            double fraction=(time-a.time())/(b.time()-a.time());
            return a.vector().get(axis).getAsDouble()+(b.vector().get(axis).getAsDouble()-a.vector().get(axis).getAsDouble())*fraction;
        }
        return keys.getLast().vector().get(axis).getAsDouble();
    }
    private static void curves(Path path,java.lang.reflect.Method bake,Object adapter) throws Exception {
        for(var entry:read(path).getAsJsonObject("animations").entrySet()) {
            var animation=entry.getValue().getAsJsonObject();double duration=animation.get("animation_length").getAsDouble();
            var times=new TreeSet<Double>();times.add(0.);times.add(duration);times.add(duration/2);
            for(double seam=4.25;seam<=duration;seam+=4.25)
                for(double offset:new double[]{-1./60,0,1./60})times.add(Math.max(0,Math.min(duration,seam+offset)));
            var raw=animation.getAsJsonObject("bones");Object[] baked=(Object[])bake.invoke(adapter,raw);
            for(Object bone:baked) {
                String name=(String)field(bone,"boneName");var channels=raw.getAsJsonObject(name);
                for(String kind:List.of("rotation","position","scale")) {
                    if(!channels.has(kind))continue;
                    var numeric=keys(channels.getAsJsonObject(kind));
                    Object stack=field(bone,kind+"KeyFrames");
                    for(int axis=0;axis<3;axis++) {
                        var frames=(List<?>)field(stack,"xyz".charAt(axis)+"Keyframes");
                        check(!frames.isEmpty(),"Present numeric channel has GeckoLib keys: "+path+" / "+name);
                        for(double t:times) {
                            double expected=linear(numeric,t,axis);
                            if(kind.equals("rotation"))expected=Math.toRadians(expected*(axis<2?-1:1));
                            double actual=gecko(frames,t*20);
                            check(Double.isFinite(actual) && Math.abs(actual-expected)<1e-7,
                                    "Actual GeckoLib sample matches audited curve: "+path+" / "+name+" / "+kind+" / "+axis+" / "+t);
                        }
                    }
                }
            }
        }
    }
    private static void nativeWitness(JsonObject entry,JsonArray indices) {
        int id=entry.get("id").getAsInt();var witness=entry.getAsJsonObject("witnesses");
        var times=witness.getAsJsonArray("times");var source=witness.getAsJsonArray("source");
        var pose=PromisedConsortSourceAssets.pose(id);
        for(int f=0;f<times.size();f++) {
            double time=times.get(f).getAsDouble();
            if(entry.has("native_comparison_ends_at_seconds") && time>=entry.get("native_comparison_ends_at_seconds").getAsDouble())continue;
            var sampled=pose.sample(Math.round(time*1_000_000));
            for(int b=0;b<indices.size();b++) {
                var actual=sampled.joint(indices.get(b).getAsInt());var expected=source.get(f).getAsJsonArray().get(b).getAsJsonArray();
                double dx=actual.x()-expected.get(0).getAsDouble(),dy=actual.y()-expected.get(1).getAsDouble(),dz=actual.z()-expected.get(2).getAsDouble();
                check(dx*dx+dy*dy+dz*dz<.0026*.0026,"Runtime FK matches independent native block witness: "+id+" / "+time+" / "+indices.get(b));
            }
        }
    }
    public static void main(String[] args) throws Exception {
        var report=read(Path.of("tools/consort/rig/hkx_block_audit.json"));
        check(report.get("complete").getAsBoolean(),"Audit completed including source and dependent resources");
        check(report.get("source_clips").getAsInt()==227,"All 80 Consort, 146 Malenia and paired player clips accounted for");
        check(!report.get("timing_changed").getAsBoolean() && !report.get("configuration_changed").getAsBoolean(),"Clocks and gameplay configuration preserved");
        for(var bank:report.getAsJsonObject("banks").entrySet()) {
            var entries=bank.getValue().getAsJsonObject();
            for(var value:entries.getAsJsonArray("clips")) {
                var entry=value.getAsJsonObject();
                check(entry.getAsJsonObject("after").get("passed").getAsBoolean(),"All-frame TRS/FK passed: "+entry.get("id"));
                check(sha(Path.of(entry.get("output").getAsString())).equals(entry.get("output_sha256").getAsString()),"Evidence identifies exact animation: "+entry.get("id"));
                if(entry.has("witnesses"))nativeWitness(entry,entries.getAsJsonArray("visible_bone_indices"));
            }
        }
        var paired=report.getAsJsonObject("player");
        check(sha(Path.of(paired.get("output").getAsString())).equals(paired.get("output_sha256").getAsString()),"Paired player matrices match native audit");
        var adapter=Class.forName("software.bernie.geckolib.loading.json.typeadapter.BakedAnimationsAdapter");
        var bake=adapter.getDeclaredMethod("bakeBoneAnimations",JsonObject.class);bake.setAccessible(true);
        Object instance=adapter.getConstructor().newInstance();int files=0;
        for(Path folder:List.of(ASSETS.resolve("animations/entity/promised_consort"),ASSETS.resolve("animations/malenia/source")))
            try(var paths=Files.list(folder)) {
                for(Path path:paths.filter(p->p.toString().endsWith(".animation.json")).sorted().toList()) {
                    curves(path,bake,instance);files++;
                }
            }
        check(files==137,"All 84 Consort and 53 Malenia live animation libraries parsed");
        System.out.println("Full HKX block audit: "+checks+" checks; "+files+" live libraries; actual GeckoLib parser; no world launched.");
    }
}
