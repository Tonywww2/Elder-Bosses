import com.tonywww.elder_bosses.arena.MountedArenaLayout;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Rotation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;

/** Refresh only the local-coordinate block rows of the self-contained documentation viewer. */
public final class ExportMountedArena {
    private static final String START = "// BEGIN GENERATED FOUNDRY";
    private static final String END = "// END GENERATED FOUNDRY";
    private static final String SYMBOLS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    public static void main(String[] args) throws Exception {
        Path page = Path.of("docs/art/mounted-arena.html");
        String html = Files.readString(page);
        int start = html.indexOf(START), end = html.indexOf(END);
        if (start < 0 || end <= start) throw new IllegalArgumentException("Missing foundry data region");

        // Only initialize vanilla registries, without launching a client or opening a save.
        net.minecraft.SharedConstants.tryDetectVersion();
        var bootstrap = net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");
        bootstrap.setAccessible(true);
        bootstrap.setBoolean(null, true);
        var registry = BuiltInRegistries.BLOCK;
        var blocks = MountedArenaLayout.build();
        var bounds = new MountedArenaSite(BlockPos.ZERO, Rotation.NONE).bounds();
        int radius = MountedArenaSite.CLEAR_RADIUS;
        for (var pos : blocks.keySet()) {
            if (!bounds.isInside(pos)) throw new IllegalStateException("Outside court at " + pos);
            if (pos.getY() >= 0 && pos.getY() < MountedArenaSite.COURT_CLEAR_HEIGHT
                    && pos.getX()*pos.getX()+pos.getZ()*pos.getZ() <= radius*radius)
                throw new IllegalStateException("Obstructed court at " + pos);
        }
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            if (x*x+z*z > radius*radius) continue;
            var pos = new BlockPos(x,-1,z);
            var floor = blocks.get(pos);
            if (floor == null || !floor.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,pos))
                throw new IllegalStateException("Missing court floor at " + pos);
        }
        var names = new TreeMap<String, Character>();
        for (var state : blocks.values()) names.put(registry.getKey(state.getBlock()).getPath(), null);
        int index = 0;
        var js = new StringBuilder(START).append("\nconst materials = {\n");
        for (var entry : names.entrySet()) {
            entry.setValue(SYMBOLS.charAt(index++));
            js.append("  ").append(entry.getValue()).append(": \"").append(entry.getKey()).append("\",\n");
        }
        js.append("};\nconst rows = [\n");
        int y = 0, z = 0, x = 0;
        boolean first = true;
        for (var entry : blocks.entrySet()) {
            var pos = entry.getKey();
            if (first || pos.getY() != y || pos.getZ() != z || pos.getX() - x > 10) {
                if (!first) js.append("\"],\n");
                first = false;
                y = pos.getY();
                z = pos.getZ();
                x = pos.getX();
                js.append("  [").append(y).append(',').append(z).append(',').append(x).append(",\"");
            }
            js.append(".".repeat(pos.getX() - x));
            js.append(names.get(registry.getKey(entry.getValue().getBlock()).getPath()));
            x = pos.getX() + 1;
        }
        js.append("\"]\n];\n");
        Files.writeString(page, html.substring(0, start) + js + html.substring(end));
        System.out.println("Exported " + blocks.size() + " blocks in " + names.size() + " materials.");
    }
}
