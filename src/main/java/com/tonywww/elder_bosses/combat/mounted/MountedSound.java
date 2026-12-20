package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.arena.MountedScale;
import com.tonywww.elder_bosses.platforms.registry.ModSoundEvents;
import java.util.Locale;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The same falloff distance is used by the server and the Ogg entry in sounds.json. */
public enum MountedSound {
    HOOF(24, 0.68F),
    EMERGE(42, 1F),
    CHARGE(46, 1F),
    SWING(30, 0.9F),
    CLEAVE(40, 1F),
    THROW(42, 1F),
    RECALL(42, 1F),
    CATCH(32, 0.84F),
    SPIT(34, 0.95F),
    RISE(52, 0.96F),
    WAVE(56, 1F),
    COLLAPSE(48, 1F),
    FROST(24, 0.95F),
    STAGGER(34, 1F);

    private final int distance;
    private final float volume;

    MountedSound(int distance, float volume) {
        this.distance = MountedScale.blocks(distance);
        this.volume = volume;
    }

    public int distance() { return distance; }
    public String eventId() { return "entity.putrescent_knight." + name().toLowerCase(Locale.ROOT); }

    public void play(Level level, Vec3 at, float pitch) {
        level.playSound(null, at.x, at.y, at.z, ModSoundEvents.mountedAction(this),
                SoundSource.HOSTILE, volume, pitch);
    }
}
