package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import net.minecraft.world.phys.Vec3;

/** Render-only sample. The offline rig exporter supplies the same inputs without creating a world. */
record TrialPoseInput(Move moveKind, Vec3 center, Vec3 aim, Vec3 forward, Vec3 initialFacing,
                      boolean ghostPhase, int staggerDuration, float strain, boolean staggerProtected,
                      float hurtTicks, float stride, float relayHeightPixels) {
    // The offline rig has a flat floor, so neither endpoint needs clearance correction.
    TrialPoseInput(Move moveKind, Vec3 center, Vec3 aim, Vec3 forward, Vec3 initialFacing,
                   boolean ghostPhase, int staggerDuration, float strain, boolean staggerProtected,
                   float hurtTicks, float stride) {
        this(moveKind, center, aim, forward, initialFacing, ghostPhase, staggerDuration, strain,
                staggerProtected, hurtTicks, stride, 19.2F);
    }

    float relayLeadPixels() {
        return (float) (RelayPath.lead(aim.subtract(center).horizontalDistance()) * 16 / SCALE);
    }

    static TrialPoseInput capture(MountedTrialEntity actor, float partial) {
        float speed = (float) Math.hypot(actor.getX() - actor.xOld, actor.getZ() - actor.zOld);
        Vec3 center = actor.center();
        float height = 0;
        if (actor.moveKind() == Move.RELAY) {
            boolean release = actor.moveTick(partial) < RelayPath.RETURN;
            if (release) center = actor.relayOrigin();
            Vec3 wheel = actor.relayPosition(release ? RelayPath.LAUNCH : RelayPath.CATCH);
            height = (float) ((wheel.y - center.y) * 16 / SCALE);
        }
        return new TrialPoseInput(actor.moveKind(), center, actor.aim(), actor.forward(),
                actor.initialFacing(), actor.ghostPhase(), actor.staggerDuration(), actor.strain(),
                actor.staggerProtected(), Math.max(0, actor.hurtTime - partial), Math.min(1, speed * 5 / SCALE), height);
    }
}
