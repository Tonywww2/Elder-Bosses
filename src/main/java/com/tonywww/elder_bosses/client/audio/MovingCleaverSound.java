package com.tonywww.elder_bosses.client.audio;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedSound;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import com.tonywww.elder_bosses.platforms.registry.ModSoundEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** One non-looping spatial sample for each travelling leg. Never replay a missed leg on late tracking. */
public final class MovingCleaverSound extends AbstractTickableSoundInstance {
    private final MountedTrialEntity knight;
    private final int start, end;

    private MovingCleaverSound(MountedTrialEntity knight, boolean returning) {
        super(ModSoundEvents.mountedAction(returning ? MountedSound.RECALL : MountedSound.THROW),
                SoundSource.HOSTILE, RandomSource.create());
        this.knight = knight;
        start = returning ? RelayPath.RETURN : RelayPath.LAUNCH;
        end = returning ? RelayPath.CATCH : RelayPath.ARRIVE;
        tick();
    }

    public static void advance(MountedTrialEntity knight, int previous, int tick) {
        if (knight.isSilent()) return;
        boolean returning = tick >= RelayPath.RETURN;
        int start = returning ? RelayPath.RETURN : RelayPath.LAUNCH;
        if (previous < start && tick >= start && tick <= start + 2) {
            Minecraft.getInstance().getSoundManager().play(new MovingCleaverSound(knight, returning));
        }
    }

    @Override
    public void tick() {
        float t = knight.moveTick(0);
        if (!knight.isAlive() || knight.isRemoved() || knight.isSilent() || knight.moveKind() != Move.RELAY
                || knight.level() != Minecraft.getInstance().level || t < start || t >= end) {
            stop();
            return;
        }
        var point = knight.relayPosition(t);
        x = point.x;
        y = point.y;
        z = point.z;
    }
}
