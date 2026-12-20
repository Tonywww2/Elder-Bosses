package com.tonywww.elder_bosses.combat.targeting;

import net.minecraft.world.phys.Vec3;

/** World-space cylinder used for leaving combat, independent of the visible arena floor. */
public record EncounterBoundary(Vec3 center, double radius, double minY, double maxY) {
    public boolean contains(Vec3 point) {
        double dx = point.x - center.x, dz = point.z - center.z;
        return dx * dx + dz * dz <= radius * radius && point.y >= minY && point.y <= maxY;
    }
}
