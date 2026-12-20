package com.tonywww.elder_bosses.client;

import com.tonywww.elder_bosses.client.audio.ClientBossMusic;
import com.tonywww.elder_bosses.client.audio.MovingCleaverSound;
import com.tonywww.elder_bosses.client.hud.MountedThreat;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;

/** HUD and audio share one pass over just the trials tracked by this client. */
public final class ClientMountedTrials {
    private static final Map<Integer, Integer> LAST_RELAY_TICK = new HashMap<>();
    private static float frost;
    private static MountedThreat threat;

    private ClientMountedTrials() {}

    public static void track(MountedTrialEntity trial) {
        if (trial.level() == Minecraft.getInstance().level) {
            LAST_RELAY_TICK.putIfAbsent(trial.getId(), -1);
        }
    }

    public static void untrack(MountedTrialEntity trial) {
        if (trial.level() == Minecraft.getInstance().level) {
            LAST_RELAY_TICK.remove(trial.getId());
            if (threat != null && threat.source() == trial.getId()) threat = null;
            if (LAST_RELAY_TICK.isEmpty()) frost = 0;
        }
    }

    public static void clear() {
        LAST_RELAY_TICK.clear();
        frost = 0;
        threat = null;
    }

    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        if (client.isPaused()) return;
        frost = 0;
        threat = null;
        if (LAST_RELAY_TICK.isEmpty() || client.level == null || client.player == null) return;
        for (var it = LAST_RELAY_TICK.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            if (!(client.level.getEntity(entry.getKey()) instanceof MountedTrialEntity trial) || trial.isRemoved()) {
                ClientBossMusic.onTrackingEnd(entry.getKey());
                it.remove();
                continue;
            }
            ClientBossMusic.observe(trial);
            int tick = trial.isAlive() && trial.moveKind() == Move.RELAY ? (int) trial.moveTick(0) : -1;
            if (tick != entry.getValue()) {
                MovingCleaverSound.advance(trial, entry.getValue(), tick);
                entry.setValue(tick);
            }
            if (!trial.isAlive()) continue;
            MountedThreat candidate = MountedThreat.predict(client, trial);
            if (candidate != null && (threat == null || candidate.ticks() < threat.ticks())) threat = candidate;
            // Each encounter has its own threshold. Show the highest fraction, never a sum.
            float value = trial.frostProgress(client.player.getId());
            if (Float.isFinite(value)) frost = Math.max(frost, value);
        }
    }

    public static MountedThreat threat() { return threat; }

    /** Use the server-selected viewers and the exact visible bar, including in multi-boss fights. */
    public static MountedTrialEntity healthBarOwner(UUID id) {
        var level = Minecraft.getInstance().level;
        if (level == null || LAST_RELAY_TICK.isEmpty()) return null;
        for (int entityId : LAST_RELAY_TICK.keySet()) {
            if (level.getEntity(entityId) instanceof MountedTrialEntity trial
                    && trial.isAlive() && trial.ownsHealthBar(id)) return trial;
        }
        return null;
    }

    public static float frostProgress() {
        Minecraft client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || player.level() != client.level || !player.isAlive()
                || player.isSpectator() || client.options.hideGui) return 0;
        return Math.min(1, frost);
    }
}
