package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.arena.MountedArenaSite;
import com.tonywww.elder_bosses.network.BossDefeatedPacket;
import com.tonywww.elder_bosses.platforms.network.PlatformNetwork;
import net.minecraft.server.level.ServerLevel;

/** The health bar is gone during the sinking animation, so resolve its audience again at the shore. */
final class FissureVictory {
    private FissureVictory() {}

    static void announce(MountedTrialEntity rider, MountedArenaSite site) {
        if (site == null || !site.fissure() || !(rider.level() instanceof ServerLevel level)) return;
        var packet = new BossDefeatedPacket(rider.getUUID(), level.dimension().location(),
                BossDefeatedPacket.Victory.LEGEND_FELLED);
        for (var player : level.players()) {
            if (rider.eligibleViewer(player)) PlatformNetwork.sendTo(player, packet);
        }
    }
}
