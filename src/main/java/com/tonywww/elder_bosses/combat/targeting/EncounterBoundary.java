package com.tonywww.elder_bosses.combat.targeting;

import net.minecraft.world.phys.Vec3;

/** World-space cylinder used for leaving combat, independent of the visible arena floor. */
public record EncounterBoundary(Vec3 center, double radius, double minY, double maxY) {
    /** With no building to mark it, the rim appears this many blocks before a player reaches it. */
    public static final double PREVIEW_DISTANCE = 24;

    /** Horizontal blocks left to the rim, negative outside. */
    public double inset(Vec3 point) {
        return radius - point.subtract(center).horizontalDistance();
    }

    public boolean contains(Vec3 point) {
        double dx = point.x - center.x, dz = point.z - center.z;
        return dx * dx + dz * dz <= radius * radius && point.y >= minY && point.y <= maxY;
    }
}
