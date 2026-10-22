package com.tonywww.elder_bosses.boss.malenia.server;

import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

/** Navigation owns cruise movement; the source action owns movement and yaw while suspended. */
public final class MaleniaMoveControl extends MoveControl {
    private final BooleanSupplier suspended;

    public MaleniaMoveControl(Mob mob, BooleanSupplier suspended) {
        super(mob);
        this.suspended = suspended;
    }

    public void stop() {
        // A zero-speed MOVE_TO still turns towards its destination and can queue
        // a jump. Clear the operation instead of aiming at last tick's position.
        operation = Operation.WAIT;
        mob.setSpeed(0);
        mob.setXxa(0);
        mob.setZza(0);
    }

    @Override
    public void tick() {
        if (suspended.getAsBoolean()) stop();
        else super.tick();
    }
}
