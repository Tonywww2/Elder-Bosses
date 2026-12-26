package com.tonywww.elder_bosses.region.guard;

import java.util.Locale;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;

/** One registered type per silhouette. Equipment and sentry duties are per post. */
public enum GuardKind {
    PORTER(.70, 1.90, 1, .25, GuardMove.YOKE),
    SHUTTLE_PRIEST(.70, 1.92, .80, .22, GuardMove.SHUTTLE),
    STORM_PRIEST(.70, 1.92, .80, .22, GuardMove.LIGHTNING),
    WELL_BEETLE(.92, .76, .65, .28, GuardMove.POUNCE),
    TILE_CROW(.76, .96, .70, .30, GuardMove.DIVE),
    BOG_MOTH(.72, .85, .55, .27, GuardMove.SKIM),
    BEAM_GUARD(.90, 2.34, 1.90, .23, GuardMove.THRUST),
    THUNDER_GUARD(.90, 2.34, 1.90, .23, GuardMove.THRUST, GuardMove.STORM),
    FROST_GUARD(.90, 2.34, 1.90, .23, GuardMove.THRUST, GuardMove.RIME),
    WIND_GUARD(.90, 2.34, 1.90, .23, GuardMove.THRUST, GuardMove.GALE),
    POLE_GUARD(.72, 1.96, 1, .26, GuardMove.RULER),
    EAVE_ARCHER(.70, 1.90, .70, .24, GuardMove.BOLT),
    BELL_CAPTAIN(.96, 2.42, 1.85, .21, GuardMove.CHAIN),
    WICK_SNIPPER(.66, 1.72, .75, .29, GuardMove.SCISSORS),
    WOOD_BEETLE(.96, .82, .90, .23, GuardMove.WEDGE),
    CHIME_BLOOM(.78, 1.62, .60, 0, GuardMove.SEED),
    LEAF_STITCHER(.82, .82, .65, .26, GuardMove.STITCH),
    HOLLOW_CLAW(1.38, 1.50, 1.65, .22, GuardMove.ROOTS);

    private final String id = name().toLowerCase(Locale.ROOT);
    private final float width, height;
    private final double health, speed;
    final GuardMove normal, special;

    GuardKind(double width, double height, double health, double speed, GuardMove normal) {
        this(width, height, health, speed, normal, normal);
    }

    GuardKind(double width, double height, double health, double speed, GuardMove normal, GuardMove special) {
        this.width = (float) width;
        this.height = (float) height;
        this.health = health;
        this.speed = speed;
        this.normal = normal;
        this.special = special;
    }

    public String id() { return id; }
    public float width() { return width; }
    public float height() { return height; }
    public boolean elite() { return health > 1; }

    public static GuardKind resolve(String postKind) {
        return switch (postKind) {
            case "ballista_archer" -> EAVE_ARCHER;
            case "tether_guard", "alarm_guard" -> POLE_GUARD;
            case "beam_captain" -> BEAM_GUARD;
            default -> valueOf(postKind.toUpperCase(Locale.ROOT));
        };
    }

    public AttributeSupplier attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 32 * health)
                .add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.FOLLOW_RANGE, 24)
                .add(Attributes.KNOCKBACK_RESISTANCE, this == CHIME_BLOOM ? 1 : elite() ? .7 : .25)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .build();
    }
}
