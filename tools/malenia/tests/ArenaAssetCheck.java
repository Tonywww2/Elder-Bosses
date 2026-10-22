import com.tonywww.elder_bosses.arena.MaleniaArenaLayout;
import com.tonywww.elder_bosses.platforms.arena.PlatformArenaTemplates;
import net.minecraft.nbt.*;
import net.minecraft.core.BlockPos;
import java.nio.file.*;
import java.util.*;

/** Contract regressions for the published two-version NBT and malformed overrides. */
public final class ArenaAssetCheck {
    static int checks;
    static CompoundTag read(Path p)throws Exception{try(var in=Files.newInputStream(p)){return PlatformArenaTemplates.readCompressed(in,64L*1024*1024);}}
    public static void main(String[] args)throws Exception{
        if (Arrays.asList(args).contains("--summoning")) {
            verifySummonSpace();
            System.out.println("Summon space checks passed: " + checks);
            return;
        }
        verifyMaterials();
        for(String rootName:List.of("root","worldgen_root"))verify(rootName);
        System.out.println("Malenia arena asset checks passed: "+checks+"; both roots, exact dual-version parity, complete seams, four rotations and malformed resources");
    }
    static void verify(String rootName)throws Exception{
        boolean natural=rootName.equals("worldgen_root");
        Path root=Path.of("src/main/resources/data/elder_bosses");
        CompoundTag manifest=read(root.resolve("structures/arena/malenia/"+rootName+".nbt"));
        Map<String,CompoundTag> parts=new LinkedHashMap<>();
        List<String> names=new ArrayList<>(MaleniaArenaLayout.partNames(manifest));names.add(rootName);
        for(String name:names){
            CompoundTag forge=read(root.resolve("structures/arena/malenia/"+name+".nbt"));
            CompoundTag neo=read(root.resolve("structure/arena/malenia/"+name+".nbt"));
            check(forge.getInt("DataVersion")==3465 && neo.getInt("DataVersion")==3955,"Wrong target DataVersion");
            neo.putInt("DataVersion",3465);check(forge.equals(neo),"Cross-version geometry drift: "+name);
            if(!name.equals(rootName))parts.put(name,forge);
        }
        var layout=MaleniaArenaLayout.read(manifest,parts);
        check(layout.parts().size()==(natural?19:18),"Wrong part count");
        Map<BlockPos,String> blocks=new HashMap<>();
        for(var part:layout.parts()){
            var data=parts.get(part.name());var palette=data.getList("palette",10);
            for(var entry:data.getList("blocks",10)){
                var b=(CompoundTag)entry;var pos=b.getList("pos",3);
                BlockPos p=part.offset().offset(pos.getInt(0),pos.getInt(1),pos.getInt(2));
                var state=palette.getCompound(b.getInt("state"));
                check(blocks.put(p,state.getString("Name"))==null,"Part seam overlaps");
                if(state.getString("Name").endsWith("haligtree_silt_slab")) {
                    check(state.getCompound("Properties").getString("waterlogged").equals("true"),"Dry slab in pool");
                    check(state.getCompound("Properties").getString("type").equals("bottom"),"Wrong pool slab half");
                }
            }
        }
        check(blocks.size()==73*42*83+(natural?15*27*17:0),"Incomplete explicit-air volume");
        if(natural){
            check(layout.anchors().get("surface_entry").equals(new BlockPos(3,58,46)),"Surface entry moved");
            check(blocks.values().stream().filter(s->s.equals("minecraft:stone_brick_stairs")).count()>=156,"Stair flights lost");
        }
        check(blocks.values().stream().filter(s->s.endsWith("haligtree_white_petals")).count()>650,"Flower banks lost");
        check(blocks.values().stream().noneMatch(s->s.equals("minecraft:water")||s.equals("minecraft:lava")||s.endsWith("haligtree_shallow_water")),"Uncontained fluid or legacy film in arena");
        check(blocks.values().stream().filter(s->s.endsWith("haligtree_silt_slab")).count()==273,"Central pool footprint changed");
        verifyFloor(blocks,layout,natural);
        for(var rotation:net.minecraft.world.level.block.Rotation.values()){
            BlockPos origin=new BlockPos(172,80,-256);
            Set<BlockPos> rotated=new HashSet<>();
            for(BlockPos p:blocks.keySet())check(rotated.add(origin.offset(p.rotate(rotation))),"Rotation collapses voxels");
            check(layout.worldAnchor("boss_spawn",origin,rotation).equals(origin.offset(new BlockPos(0,4,-11).rotate(rotation))),"Spawn rotation wrong");
        }
        var missing=new LinkedHashMap<>(parts);missing.remove(layout.parts().get(0).name());
        reject(()->MaleniaArenaLayout.read(manifest,missing),"Missing part accepted");
        CompoundTag duplicate=manifest.copy();var marks=duplicate.getList("blocks",10);marks.add(marks.getCompound(0).copy());
        reject(()->MaleniaArenaLayout.read(duplicate,parts),"Duplicate marker accepted");
        CompoundTag unknown=manifest.copy();unknown.getList("blocks",10).getCompound(0).getCompound("nbt").putString("metadata","anchor:unknown");
        reject(()->MaleniaArenaLayout.read(unknown,parts),"Unknown anchor accepted");
        CompoundTag overlap=manifest.copy();var markers=overlap.getList("blocks",10);ListTag first=null;
        for(var raw:markers){var tag=(CompoundTag)raw;if(tag.getCompound("nbt").getString("metadata").startsWith("part:")){
            if(first==null)first=tag.getList("pos",3).copy();else{tag.put("pos",first.copy());break;}}}
        reject(()->MaleniaArenaLayout.read(overlap,parts),"Overlap accepted");
        var invalid=new LinkedHashMap<>(parts);String firstName=layout.parts().get(0).name();var bad=invalid.get(firstName).copy();
        bad.getList("blocks",10).getCompound(0).putInt("state",99999);invalid.put(firstName,bad);
        reject(()->MaleniaArenaLayout.read(manifest,invalid),"Bad palette index accepted");
    }
    static void reject(Runnable action,String message){try{action.run();}catch(IllegalArgumentException expected){checks++;return;}throw new AssertionError(message);}
    static void verifySummonSpace() throws Exception {
        // A height-only accessor cannot consult blocks, fluids, entities or support.
        var world=new net.minecraft.world.level.LevelHeightAccessor() {
            public int getHeight(){return 384;}
            public int getMinBuildHeight(){return -64;}
        };
        var box=new net.minecraft.world.phys.AABB(-.4,4,-.4,1.4,9.8,1.4);
        check(com.tonywww.elder_bosses.platforms.arena.PlatformArenaSummonSpace.checkHeight(world,box)==null,
                "In-bounds spawn requires terrain data");
        check(com.tonywww.elder_bosses.platforms.arena.PlatformArenaSummonSpace.checkHeight(world,box.move(0,320,0))
                .reason().equals("height"),"World ceiling ignored");
        check(com.tonywww.elder_bosses.platforms.arena.PlatformArenaSummonSpace.checkHeight(world,box.move(0,-100,0))
                .reason().equals("height"),"World bottom ignored");
        verifyPlaceHook();
    }
    static void verifyPlaceHook() throws Exception {
        var node=new org.objectweb.asm.tree.ClassNode();
        try(var in=ArenaAssetCheck.class.getClassLoader().getResourceAsStream("net/minecraft/server/commands/PlaceCommand.class")) {
            new org.objectweb.asm.ClassReader(Objects.requireNonNull(in)).accept(node,0);
        }
        var method=node.methods.stream().filter(m->m.name.equals("placeStructure")).findFirst().orElseThrow();
        String[] captured={"net/minecraft/server/level/ServerLevel","net/minecraft/world/level/levelgen/structure/Structure",
                "net/minecraft/world/level/chunk/ChunkGenerator","net/minecraft/world/level/levelgen/structure/StructureStart"};
        int returns=0,placedAt=-1;
        for(var instruction:method.instructions) {
            if(instruction instanceof org.objectweb.asm.tree.MethodInsnNode call && call.name.equals("forEach"))
                placedAt=method.instructions.indexOf(instruction);
            if(instruction.getOpcode()!=org.objectweb.asm.Opcodes.IRETURN)continue;
            int index=method.instructions.indexOf(instruction);returns++;
            check(placedAt>=0 && placedAt<index,"Registration return is not after successful piece placement");
            for(int i=0;i<captured.length;i++) {
                int slot=i+3;String type="L"+captured[i]+";";
                check(method.localVariables.stream().anyMatch(v->v.index==slot && v.desc.equals(type)
                        && method.instructions.indexOf(v.start)<=index && index<method.instructions.indexOf(v.end)),
                        "Place command local capture contract changed at slot "+slot);
            }
        }
        check(returns==1,"Unexpected place command success paths");
    }
    static boolean clear(String block){return Set.of("minecraft:air","minecraft:light","elder_bosses:haligtree_white_petals").contains(block);}
    static void verifyFloor(Map<BlockPos,String> blocks,MaleniaArenaLayout layout,boolean natural) {
        double minClearance=Double.POSITIVE_INFINITY;
        for(int x=-26;x<=26;x++)for(int z=-26;z<=26;z++) {
            if(x*x+z*z>26*26)continue;
            String floor=blocks.get(new BlockPos(x,3,z));
            check(!clear(floor),"Recess or gap in level floor");
            for(int y=-4;y<3;y++)check(!clear(blocks.get(new BlockPos(x,y,z))),"Missing foundation below raised floor");
            boolean pool=floor.equals("elder_bosses:haligtree_silt_slab");
            if(pool)for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL) {
                check(!clear(blocks.get(new BlockPos(x,3,z).relative(direction))),"Unsealed pool shore");
            }
            int ceiling=4;
            while(ceiling<=37 && clear(blocks.get(new BlockPos(x,ceiling,z))))ceiling++;
            double clearance=ceiling-(pool?3.5:4.0);
            check(clearance>=18,"Insufficient clearance over raised floor at "+x+","+z);
            minClearance=Math.min(minClearance,clearance);
        }
        System.out.println((natural?"Natural":"Manual")+" chamber: level dry surface Y=4, pool surface Y=3.5, minimum combat clearance="+minClearance);
        check(layout.anchors().get("arena_center").equals(new BlockPos(0,4,0)),"Center anchor not raised");
        check(layout.anchors().get("aeonia_opening").equals(new BlockPos(0,12,0)),"Aerial anchor not raised");
        check(layout.anchors().get("player_entry").equals(new BlockPos(0,4,23)),"Entry anchor not raised");
        check(layout.anchors().get("fog_gate").equals(new BlockPos(0,4,31)),"Altar anchor not lowered");
        check(layout.anchors().get("exit_gate").equals(new BlockPos(0,4,-25)),"Root seat anchor not lowered");
        check(blocks.get(new BlockPos(0,3,31)).equals("elder_bosses:haligtree_altar"),"Altar left floating");
        layout.anchors().forEach((name,p)->{
            if(name.equals("arena_origin") || name.equals("aeonia_opening"))return;
            check(!clear(blocks.get(p.below())),"Unsupported standing anchor: "+name);
            for(int y=0;y<4;y++)check(clear(blocks.get(p.above(y))),"Obstructed standing anchor: "+name);
        });
        if(natural)for(int x=-4;x<=-2;x++) {
            check(blocks.get(new BlockPos(x,4,34)).equals("minecraft:stone_brick_stairs"),"Missing lower stair approach");
            check(blocks.get(new BlockPos(x,5,35)).equals("minecraft:stone_brick_stairs"),"Missing upper stair approach");
            for(int z=36;z<=43;z++) {
                check(blocks.get(new BlockPos(x,5,z)).equals("minecraft:stone_bricks"),"Unsupported stair landing");
                if(z>=40)continue; // The return flight descends here; its normal steps take over.
                for(int y=6;y<=8;y++)check(clear(blocks.get(new BlockPos(x,y,z))),"Low approach headroom");
            }
        }
    }
    static void verifyMaterials()throws Exception {
        Path assets=Path.of("src/main/resources/assets/elder_bosses");
        for(String name:List.of("haligtree_root","haligtree_silt","haligtree_white_petals","haligtree_altar")) {
            var image=javax.imageio.ImageIO.read(assets.resolve("textures/block/"+name+".png").toFile());
            check(image.getWidth()==16 && image.getHeight()==16,"Texture must be native 16x16: "+name);
            int transparent=0;Set<Integer> colors=new HashSet<>();
            for(int y=0;y<16;y++)for(int x=0;x<16;x++) {
                int pixel=image.getRGB(x,y),alpha=pixel>>>24;
                check(alpha==0 || alpha==255,"Texture contains blurred alpha fringes");
                if(alpha==0)transparent++;else colors.add(pixel);
            }
            check(colors.size()>4,"Material lost color variation");
            check(name.endsWith("petals") ? transparent>80 && transparent<220 : transparent==0,"Invalid texture transparency");
        }
        var variants=com.google.gson.JsonParser.parseString(Files.readString(assets.resolve("blockstates/haligtree_white_petals.json")))
                .getAsJsonObject().getAsJsonObject("variants").getAsJsonArray("");
        check(variants.size()==12,"Flower model/rotation diversity lost");
        for(String suffix:List.of("","_2","_3")) {
            var model=com.google.gson.JsonParser.parseString(Files.readString(assets.resolve("models/block/haligtree_white_petals"+suffix+".json"))).getAsJsonObject();
            int planes=model.getAsJsonArray("elements").size();
            check(planes>=14 && planes<=22,"Flower clump must contain 7-11 crossed plants");
            check(model.getAsJsonObject("textures").get("flower").getAsString().equals("elder_bosses:block/haligtree_white_petals"),"Placeholder flower sprite remains");
        }
    }
    static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);checks++;}
}
