package com.tonywww.elder_bosses.boss.promisedconsort.source;

import com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot;
import net.minecraft.nbt.CompoundTag;
import static com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeline.Actor;

/** Persistence stores source progress, never the configured time mapping sent to clients. */
public record PromisedConsortSourceClockState(Actor actor, long sourceMicros, long sourceOffsetMicros, double speed, long remainingStartMicros) {
    public static PromisedConsortSourceClockState capture(PromisedConsortSourcePlayback clock, long now) {
        return clock == null ? null : new PromisedConsortSourceClockState(clock.actor(), clock.sourceMicros(now), clock.sourceOffsetMicros(), clock.speed(), Math.max(0,clock.startWorldMicros()-now));
    }
    public static PromisedConsortSourceTimeWarp warp(PromisedConsortSourceConfigSnapshot config, Actor actor, double speed) {
        var warp = config.warp(actor.taeId());
        return actor.slot() == -1 && actor.taeId() == 3024
                ? PromisedConsortSourceLanding.starfallClock(config.configure(PromisedConsortSourceAssets.bank()), warp, speed, 16_667) : warp;
    }
    public PromisedConsortSourcePlayback restore(PromisedConsortSourceConfigSnapshot config, long now) {
        var warp = warp(config, actor, speed);
        long elapsed = (long)Math.ceil((warp.gameAt(sourceMicros) - warp.gameAt(sourceOffsetMicros)) / speed);
        long start = remainingStartMicros > 0 ? Math.addExact(now,remainingStartMicros) : Math.max(0,now-elapsed);
        return new PromisedConsortSourcePlayback(actor, start, speed, sourceOffsetMicros, warp);
    }
    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putLong("Sequence", actor.actionSequence()); tag.putInt("Segment", actor.segmentIndex()); tag.putInt("Slot", actor.slot());
        tag.putInt("TAE", actor.taeId()); tag.putInt("HKX", actor.hkxId()); tag.putInt("StateInfo", actor.stateInfo());
        tag.putLong("SourceMicros", sourceMicros); tag.putLong("SourceOffsetMicros", sourceOffsetMicros); tag.putDouble("Speed", speed);
        tag.putLong("RemainingStartMicros",remainingStartMicros);
        return tag;
    }
    public static PromisedConsortSourceClockState read(CompoundTag tag) {
        return new PromisedConsortSourceClockState(new Actor(tag.getLong("Sequence"), tag.getInt("Segment"), tag.getInt("Slot"),
                tag.getInt("TAE"), tag.getInt("HKX"), tag.getInt("StateInfo")), tag.getLong("SourceMicros"), tag.getLong("SourceOffsetMicros"), tag.getDouble("Speed"), tag.getLong("RemainingStartMicros"));
    }
}
