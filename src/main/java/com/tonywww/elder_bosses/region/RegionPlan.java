package com.tonywww.elder_bosses.region;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

/** Immutable local-coordinate gameplay plan shared by every copy. Never holds a server or a level. */
public final class RegionPlan {
    public record Gift(Item item, int count) {}
    public record Marker(String id, String block, BlockPos pos, BlockPos target, float yaw, String flag,
                         List<String> requires, List<Gift> reward, boolean titled) {
        public boolean rest() { return "legacy_rest".equals(block); }
    }
    public record Gate(String id, List<String> requires, BlockPos a, BlockPos b) {}
    public record Seam(BlockPos min, BlockPos max, BlockState state) {}
    public record Post(String id, String kind, String encounter, BlockPos home, AABB bounds, float yaw,
                       BlockPos patrol, BlockPos tether, boolean once) {}
    public final LegacyRegion region;
    public final BlockPos entry;
    public final float yaw;
    public final List<BlockState> palette;
    public final Map<BlockPos, Marker> markers;
    public final Map<String, Marker> byId;
    public final List<Gate> gates;
    public final List<Seam> seams;
    public final Map<String, Post> posts;
    public final List<AABB> safe;
    public final List<AABB> rot;
    private static final class Tower { static final RegionPlan PLAN = new RegionPlan(LegacyRegion.TOWER); }
    private static final class Tree { static final RegionPlan PLAN = new RegionPlan(LegacyRegion.TREE); }

    public static RegionPlan of(LegacyRegion region) {
        return region==LegacyRegion.TOWER ? Tower.PLAN : Tree.PLAN;
    }

    public static InputStream resource(LegacyRegion region, String extension) throws IOException {
        String path = "/data/elder_bosses/legacy_regions/" + region.dimension.location().getPath() + "." + extension;
        InputStream stream = RegionPlan.class.getResourceAsStream(path);
        if (stream==null) throw new IOException("Missing region template " + path);
        return stream;
    }

    private RegionPlan(LegacyRegion region) {
        this.region = region;
        JsonObject root;
        try (var reader = new InputStreamReader(resource(region, "json"), StandardCharsets.UTF_8)) {
            root = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException ex) { throw new IllegalStateException(ex); }
        if (root.get("format").getAsInt()!=1) throw new IllegalArgumentException("Invalid region plan");
        entry = point(root, "entry");
        yaw = root.get("yaw").getAsFloat();
        palette = strings(root, "palette").stream().map(RegionPlan::parse).toList();
        var finishes = new ArrayList<Seam>();
        for (var element : root.getAsJsonArray("seams")) {
            var a = element.getAsJsonArray();
            finishes.add(new Seam(pos(a, 0), pos(a, 3), palette.get(a.get(6).getAsInt())));
        }
        seams = List.copyOf(finishes);
        var positions = new HashMap<BlockPos, Marker>();
        var identifiers = new HashMap<String, Marker>();
        for (var element : root.getAsJsonArray("markers")) {
            var m=element.getAsJsonObject();
            var gifts=new ArrayList<Gift>();
            if (m.has("reward")) for(var reward:m.getAsJsonArray("reward")) {
                var r=reward.getAsJsonObject();
                Item item=BuiltInRegistries.ITEM.getOptional(PlatformResourceLocation.parse(string(r,"item"))).orElseThrow();
                gifts.add(new Gift(item,r.get("count").getAsInt()));
            }
            var marker=new Marker(string(m,"id"),string(m,"block"),point(m,"pos"),point(m,"target"),
                    m.has("yaw")?m.get("yaw").getAsFloat():0, string(m,"flag"),
                    strings(m,"requires"),List.copyOf(gifts), m.has("title") && m.get("title").getAsBoolean());
            if (positions.put(marker.pos(),marker)!=null || identifiers.put(marker.id(),marker)!=null)
                throw new IllegalArgumentException("Duplicate mechanism "+marker);
        }
        markers = Map.copyOf(positions);
        byId = Map.copyOf(identifiers);
        var barriers=new ArrayList<Gate>();
        for(var element:root.getAsJsonArray("gates")) {
            var g=element.getAsJsonObject();
            var b=g.getAsJsonArray("bounds");
            barriers.add(new Gate(string(g,"id"),strings(g,"requires"),pos(b,0),pos(b,3)));
        }
        gates=List.copyOf(barriers);
        var garrison=new HashMap<String, Post>();
        for(var element:root.getAsJsonArray("posts")) {
            var g=element.getAsJsonObject();
            var post=new Post(string(g,"id"),string(g,"kind"),string(g,"encounter"),point(g,"home"),
                    box(g.getAsJsonArray("bounds")),g.get("yaw").getAsFloat(),point(g,"patrol"),
                    point(g,"tether"),g.get("once").getAsBoolean());
            if(garrison.put(post.id(),post)!=null) throw new IllegalArgumentException("Duplicate guard "+post.id());
        }
        posts=Map.copyOf(garrison);
        safe=boxes(root,"safe");
        rot=boxes(root,"rot");
    }

    private static List<AABB> boxes(JsonObject root, String key) {
        var boxes=new ArrayList<AABB>();
        for(var a:root.getAsJsonArray(key)) boxes.add(box(a.getAsJsonArray()));
        return List.copyOf(boxes);
    }

    private static AABB box(JsonArray a) {
        var lo=pos(a,0);
        var hi=pos(a,3);
        return new AABB(lo.getX(),lo.getY(),lo.getZ(),hi.getX()+1,hi.getY()+1,hi.getZ()+1);
    }

    private static String string(JsonObject m, String key) {
        return m.has(key)?m.get(key).getAsString():"";
    }

    private static List<String> strings(JsonObject root, String key) {
        var result=new ArrayList<String>();
        for(var e:root.getAsJsonArray(key)) result.add(e.getAsString());
        return List.copyOf(result);
    }

    private static BlockPos point(JsonObject m, String key) { return m.has(key) ? pos(m.getAsJsonArray(key),0) : null; }
    private static BlockPos pos(JsonArray a, int i) {
        return new BlockPos(a.get(i).getAsInt(),a.get(i+1).getAsInt(),a.get(i+2).getAsInt());
    }

    private static BlockState parse(String text) {
        int bracket=text.indexOf('[');
        String name=bracket<0?text:text.substring(0,bracket);
        var block=BuiltInRegistries.BLOCK.getOptional(PlatformResourceLocation.parse(name))
                .orElseThrow(()->new IllegalArgumentException("Unknown region block "+name));
        BlockState state=block.defaultBlockState();
        if(bracket<0) return state;
        for(String pair:text.substring(bracket+1,text.length()-1).split(",")) {
            var kv=pair.split("=",2);
            var property=block.getStateDefinition().getProperty(kv[0]);
            if(property==null)throw new IllegalArgumentException("Unknown property in "+text);
            state=set(state,property,kv[1]);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String value) {
        return state.setValue(property,property.getValue(value).orElseThrow(
                ()->new IllegalArgumentException("Invalid "+property+"="+value)));
    }
}
