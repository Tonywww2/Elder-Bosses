package com.tonywww.elder_bosses.mixin;

import com.mojang.blaze3d.audio.Channel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Channel.class)
public interface BossMusicChannelAccessor {
    @Accessor("source")
    int elderBosses$getSource();
}
