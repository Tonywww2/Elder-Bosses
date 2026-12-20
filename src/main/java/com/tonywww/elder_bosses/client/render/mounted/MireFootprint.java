package com.tonywww.elder_bosses.client.render.mounted;

import com.tonywww.elder_bosses.combat.mounted.TrialSurface;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * Half-block coverage on unprepared terrain. The footprint stops at a ledge, hole or
 * different stair tread instead of stretching a sheet between unrelated heights.
 */
final class MireFootprint {
    final double y;
    final int x0, z0;
    // The largest wake spans seventeen half-block cells including the centre cell.
    private final int[] rows;
    private final int width;
    private final boolean solid;

    MireFootprint(Level level, double x, double y, double z, float radius) {
        this.y = y;
        x0 = Mth.floor(x * 2) - Mth.ceil(2 * radius);
        z0 = Mth.floor(z * 2) - Mth.ceil(2 * radius);
        width = 2 * Mth.ceil(2 * radius) + 1;
        rows = new int[width];
        boolean full = true;
        for (int j = 0; j < width; j++) {
            for (int i = 0; i < width; i++) {
                double height = TrialSurface.height(level, .5 * (x0 + i) + .25, .5 * (z0 + j) + .25, y, y);
                if (Math.abs(height - y) < .002) rows[j] |= 1 << i;
                else full = false;
            }
        }
        solid = full;
    }

    boolean covers(double x, double height, double z) {
        return Math.abs(height - y) < .002 && Mth.floor(x * 2) == x0 + width / 2
                && Mth.floor(z * 2) == z0 + width / 2;
    }

    boolean solid() {
        return solid;
    }

    /** Consecutive matching cells form a single quad for a whole row. */
    void draw(MireSurface surface, double x, double z, float radius) {
        for (int j = 0; j < width; j++) {
            int mask = rows[j];
            while (mask != 0) {
                int start = Integer.numberOfTrailingZeros(mask);
                int end = start + Integer.numberOfTrailingZeros(~(mask >> start));
                mask &= -(1 << end);
                float left = (float) (.5 * (x0 + start) - x);
                float right = (float) (.5 * (x0 + end) - x);
                float top = (float) (.5 * (z0 + j) - z);
                surface.rect(Math.max(-radius, left), Math.max(-radius, top),
                        Math.min(radius, right), Math.min(radius, top + .5F));
            }
        }
    }
}
