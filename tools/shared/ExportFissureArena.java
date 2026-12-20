import com.tonywww.elder_bosses.arena.FissureArenaLayout;
import com.tonywww.elder_bosses.arena.FissureGate;
import com.tonywww.elder_bosses.arena.FissureSkylight;
import com.tonywww.elder_bosses.arena.FissureVolume;
import com.tonywww.elder_bosses.arena.MountedArenaSite;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Refresh only the local-coordinate block rows of the self-contained documentation viewer. */
public final class ExportFissureArena {
    private static final String START = "// BEGIN GENERATED FISSURE";
    private static final String END = "// END GENERATED FISSURE";
    private static final String SYMBOLS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private static String material(Map.Entry<BlockPos, BlockState> entry) {
        if (entry.getKey().equals(MountedArenaSite.ALTAR)) return "putrescent_altar";
        var state = entry.getValue();
        // The offline bootstrap has no mod registry. Reserve this otherwise unused light as a stand-in.
        if (state.is(Blocks.VERDANT_FROGLIGHT)) return "deep_purple_bloom";
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (state.is(Blocks.DEEPSLATE_BRICK_STAIRS)) {
            return id + "_" + state.getValue(BlockStateProperties.HORIZONTAL_FACING).getName();
        }
        return id;
    }

    private static void checkOpening(FissureVolume volume, int x, int y, int z, int clearance) {
        var floor = volume.get(x, y-1, z);
        if (floor == null || floor.isAir() || !floor.getFluidState().isEmpty())
            throw new IllegalStateException("Missing floor at " + new BlockPos(x,y,z));
        for (int i = 0; i < clearance; i++) {
            var state = volume.get(x, y+i, z);
            if (state == null || !state.isAir())
                throw new IllegalStateException("Uncleared terrain at " + new BlockPos(x,y+i,z));
        }
    }

    /** An omitted block leaves stone in worldgen even though the same cell looks empty in the viewer. */
    private static void verifyVolume() {
        var volume = new FissureVolume(Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(),
                Blocks.CRYING_OBSIDIAN.defaultBlockState(), Blocks.VERDANT_FROGLIGHT.defaultBlockState());
        int radius = MountedArenaSite.CLEAR_RADIUS;
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            if (x*x + z*z <= radius*radius) checkOpening(volume, x, 0, z, MountedArenaSite.FISSURE_CLEAR_HEIGHT);
        }
        for (int z = 111; z <= FissureVolume.END; z++) checkOpening(volume, 0, 80, z, 3);
        for (int z = 79; z <= 110; z++) checkOpening(volume, 0, z-30, z, 2);
        for (int x = -20; x <= 0; x++) checkOpening(volume, x, 48, 74, 2);
        for (int z = 79; z <= 102; z++) checkOpening(volume, -20, 127-z, z, 2);
        for (int z = 79; z <= 108; z++) checkOpening(volume, 0, 24, z, 2);
        for (int z = 67; z <= 90; z++) checkOpening(volume, 22, z-66, z, 2);
        for (int x = -4; x <= 4; x++) {
            for (int z = -78; z <= -69; z++) checkOpening(volume, x, 0, z, 4);
            for (int z = -66; z <= -62; z++) checkOpening(volume, x, 0, z, 3);
        }
        if (!volume.get(0, 10, -76).is(Blocks.VERDANT_FROGLIGHT) || !volume.get(0, 10, -75).isAir())
            throw new IllegalStateException("The main flower needs an exposed centre");
        for (var window : FissureSkylight.WINDOWS) {
            int x = window.getX(), y = window.getY(), z = window.getZ();
            if (!volume.get(x, y, z).is(Blocks.LIGHT_GRAY_STAINED_GLASS)
                    || !volume.get(x, y+1, z).is(Blocks.PEARLESCENT_FROGLIGHT))
                throw new IllegalStateException("Missing light aperture at " + window);
            checkOpening(volume, x, 0, z, y-4);
        }
        for (int x : new int[]{-8, 8}) {
            for (int y = -8; y < 0; y++) {
                if (!volume.get(x, y, 74).is(Blocks.WATER)) throw new IllegalStateException("Landing pool obstructed");
            }
            for (int y = 0; y < 30; y++) {
                if (!volume.get(x, y, 74).isAir()) throw new IllegalStateException("Jump path obstructed");
            }
        }
        for (var cell : FissureGate.SEAL) {
            if (!volume.get(cell.getX(), cell.getY(), cell.getZ()).is(Blocks.CRYING_OBSIDIAN))
                throw new IllegalStateException("Incomplete north gate");
        }
    }

    public static void main(String[] args) throws Exception {
        Path page = Path.of("docs/art/stone-coffin-fissure.html");
        String html = Files.readString(page);
        int start = html.indexOf(START), end = html.indexOf(END);
        if (start < 0 || end <= start) throw new IllegalArgumentException("Missing fissure data region");

        // Only initialize vanilla registries, without launching a client or opening a save.
        net.minecraft.SharedConstants.tryDetectVersion();
        var bootstrap = net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");
        bootstrap.setAccessible(true);
        bootstrap.setBoolean(null, true);
        // Initialize the registry before accessing any of its vanilla block constants.
        var registry = BuiltInRegistries.BLOCK;
        verifyVolume();
        var blocks = FissureArenaLayout.build(Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(),
                Blocks.CRYING_OBSIDIAN.defaultBlockState(), Blocks.VERDANT_FROGLIGHT.defaultBlockState());
        var names = new TreeMap<String, Character>();
        for (var entry : blocks.entrySet()) names.put(material(entry), null);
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
            js.append(names.get(material(entry)));
            x = pos.getX() + 1;
        }
        js.append("\"]\n];\n");
        Files.writeString(page, html.substring(0, start) + js + html.substring(end));
        System.out.println("Exported " + blocks.size() + " blocks in " + names.size() + " materials.");
    }
}
