package com.tonywww.elder_bosses.client.hud;

import com.tonywww.elder_bosses.combat.geometry.Capsule;
import com.tonywww.elder_bosses.arena.MountedScale;
import com.tonywww.elder_bosses.client.indicator.IndicatorProgress;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedRanges.Key;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import com.tonywww.elder_bosses.combat.mounted.TrialSurface;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;

/** One peripheral cue for a crossing lane, rechecked at the player's current footing each tick. */
public record MountedThreat(int source, Vec3 origin, int ticks, boolean blade) {
    private static final int LEAD = 18;

    public static MountedThreat predict(Minecraft client, MountedTrialEntity trial) {
        Move move = trial.moveKind();
        boolean blade = move == Move.RELAY;
        if (!blade && !MountedPattern.split(move)) return null;
        var player = client.player;
        if (player == null || player.isSpectator() || player.isCreative() || !player.isAlive()
                || !trial.engaged() || player.isAlliedTo(trial) || trial.isAlliedTo(player)
                || client.options.hideGui || !client.options.getCameraType().isFirstPerson()
                || client.getCameraEntity() != player) return null;
        var cfg = ElderBossesCommonConfig.VALUES.indicators();
        Vec3 feet = player.position(), center = trial.center();
        Vec3 local = feet.subtract(trial.arena());
        double radius = MountedScale.ENGAGEMENT_RADIUS;
        if (!cfg.enabled() || local.horizontalDistanceSqr() > radius * radius
                || local.y > MountedScale.ENGAGEMENT_HEIGHT || local.y < -MountedTrialEntity.ARENA_HEIGHT
                || player.getEyePosition().distanceToSqr(center) > cfg.renderDistance() * cfg.renderDistance()) return null;

        int now = (int) MountedPattern.phase(move, trial.moveTick(0));
        int start, end;
        Vec3 at;
        if (blade) {
            if (now < RelayPath.ARRIVE || now >= RelayPath.CATCH) return null;
            start = RelayPath.RETURN + 1;
            end = RelayPath.CATCH;
            at = trial.relayPosition(now);
        } else {
            // SHORT_SPLIT skips from phase 63 to 92. Never advertise its skipped reverse lane.
            boolean first = now >= 38 && now < 62;
            if (!first && !(move == Move.SPLIT && now >= 67 && now < 91)) return null;
            double ground = TrialSurface.support(trial.level(), feet.x, feet.z, trial.arena().y,
                    player.getBbWidth(), center.y);
            if (!Double.isFinite(ground)) ground = center.y;
            if (feet.y > ground + trial.hitboxes().get(Key.PHYSICAL_HEIGHT) || player.getBoundingBox().maxY < ground) return null;
            start = first ? 50 : 78;
            end = first ? 62 : 91;
            at = MountedPattern.horse(center, trial.forward(), now);
        }
        Vec3 previous = at;
        for (int t = Math.max(now + 1, start); t <= Math.min(now + LEAD, end); t++) {
            Vec3 next = blade ? trial.relayPosition(t)
                    : MountedPattern.horse(center, trial.forward(), t);
            boolean hit = blade
                    ? RelayPath.hits(previous, next, feet, feet, player.getBbWidth(), player.getBbHeight(),
                            trial.hitboxes().relayRadius(true))
                    : new Capsule(previous.x, previous.z, next.x, next.z, trial.hitboxes().get(Key.CHARGE_RADIUS))
                            .contains(feet.x, feet.z);
            if (hit) return new MountedThreat(trial.getId(), at, t - now, blade);
            previous = next;
        }
        return null;
    }

    public void render(GuiGraphics graphics, int width, int height) {
        Minecraft client = Minecraft.getInstance();
        if (width < 120 || height < 120 || client.player == null || client.screen != null
                || client.options.hideGui || client.getCameraEntity() != client.player
                || !client.options.getCameraType().isFirstPerson()) return;
        var camera = client.gameRenderer.getMainCamera();
        Vec3 offset = origin.subtract(camera.getPosition());
        double yaw = Math.toRadians(camera.getYRot());
        double right = -offset.x * Math.cos(yaw) - offset.z * Math.sin(yaw);
        double forward = -offset.x * Math.sin(yaw) + offset.z * Math.cos(yaw);
        double halfView = Math.tan(Math.toRadians(client.options.fov().get() * 0.5)) * width / height;
        if (offset.horizontalDistanceSqr() < 0.04 || forward > 0 && Math.abs(right) < halfView * forward) return;

        int axis = Math.abs(right) < -0.24 * forward ? 0 : right > 0 ? 1 : -1;
        int x = width / 2 + axis * Math.min(width / 2 - 16, height / 2);
        int y = height / 2 + (forward < 0 ? Math.min(22, height / 10) : 0);
        double opacity = ElderBossesCommonConfig.VALUES.indicators().opacity();
        int alpha = (int) Math.min(255, (LEAD + 7 - ticks) * 24 * opacity) << 24;
        int accent = alpha | (blade ? 0x9BCFFF : 0xEAC397);
        // The lane may already be in motion. Count down to contact at this player's feet.
        var cue = IndicatorProgress.sample(LEAD - ticks, 0, LEAD);
        // Draw a stepped chevron with a dark keyline against both ghostflame and the black mire.
        for (int border = 1; border >= 0; border--) {
            for (int i = -4; i <= 4; i++) {
                int inset = Math.abs(i);
                int px = x + (axis == 0 ? i : axis * (4 - inset));
                int py = y + (axis == 0 ? 4 - inset : i);
                int color = cue.red() ? alpha | IndicatorProgress.RED_RGB
                        : 4 - inset < cue.fill() * 5 ? alpha | IndicatorProgress.WARM_RGB : accent;
                graphics.fill(px - border, py - border, px + border + 1, py + border + 1,
                        border == 1 ? alpha | 0x151323 : color);
            }
        }
    }
}
