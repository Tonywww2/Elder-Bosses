package com.tonywww.elder_bosses.arena;

/** The mounted encounter is authored in the original rig's block units. Player physics stay in world units. */
public final class MountedScale {
    public static final float SCALE = 2F;
    public static final int FLOOR_RADIUS = blocks(30);
    public static final double ARENA_HEIGHT = distance(5);
    /** Target retention extends beyond the floor. Never use this margin for terrain edits or pathing. */
    public static final int ENGAGEMENT_RADIUS = FLOOR_RADIUS + 8;
    /** Also beyond the terrain relief, for opponents who jump or get launched. Only applies upwards. */
    public static final double ENGAGEMENT_HEIGHT = distance(8);

    private MountedScale() {}

    public static double distance(double units) {
        return units * SCALE;
    }

    /** Round mirrored landmarks symmetrically, including half-block ties. */
    public static int blocks(int units) {
        int magnitude = Math.round(Math.abs(units) * SCALE);
        return units < 0 ? -magnitude : magnitude;
    }
}
