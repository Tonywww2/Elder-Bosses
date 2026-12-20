package com.tonywww.elder_bosses.arena;

import java.util.List;
import net.minecraft.core.BlockPos;

/** The aperture blocks and the client light shafts use the same local coordinates. */
public final class FissureSkylight {
    static final List<BlockPos> DESIGN_WINDOWS = List.of(
            window(-18), window(-11), window(-5), window(2), window(9), window(18));
    public static final List<BlockPos> WINDOWS = DESIGN_WINDOWS.stream().map(MountedArenaSite::scaled).toList();

    private FissureSkylight() {}

    private static BlockPos window(int z) {
        int x = axis(z);
        return new BlockPos(x, roof(x, z), z);
    }

    static int axis(int z) {
        return (int) Math.round(center(z));
    }

    static double center(int z) {
        return 2 + .38*z + 1.9*Math.sin(.28*z);
    }

    static int roof(int x, int z) {
        double fold = 1.3*Math.sin(x * .36 + z * .14) + Math.cos(z * .53) + .7*Math.sin((x-z)*.74);
        int y = (int) Math.round(37 - .009*(x*x + z*z) + fold);
        if (z >= 30 && Math.abs(x) <= 17) return 25;
        return x*x + z*z < 34*34 ? Math.max(26, y) : y;
    }
}
