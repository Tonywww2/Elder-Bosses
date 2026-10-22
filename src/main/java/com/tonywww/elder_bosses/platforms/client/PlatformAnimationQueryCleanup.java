package com.tonywww.elder_bosses.platforms.client;

/** Release GeckoLib's last actor/world query suppliers when the client leaves a world. */
public final class PlatformAnimationQueryCleanup {
    private PlatformAnimationQueryCleanup() {}

    public static void clear() {
        //? if forge {
        // GeckoLib 4.8 keeps these standard queries in a static map. In particular,
        // bound method references to level/entity outlive their last render frame.
        // Keep custom queries intact; every new actor rebinds the standard queries.
        for(String name:java.util.List.of("query.life_time","query.actor_count","query.time_of_day","query.moon_phase",
                "query.distance_from_camera","query.is_on_ground","query.is_in_water","query.is_in_water_or_rain",
                "query.health","query.max_health","query.is_on_fire","query.ground_speed","query.yaw_speed","query.controller_speed")) {
            var variable=software.bernie.geckolib.core.molang.MolangParser.VARIABLES.get(name);
            if(variable!=null)variable.set(0);
        }
        //?} else {
        /*software.bernie.geckolib.loading.math.MolangQueries.clearActor();
        *///?}
    }
}
