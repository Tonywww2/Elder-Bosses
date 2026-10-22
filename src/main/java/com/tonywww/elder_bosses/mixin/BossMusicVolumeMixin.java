package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.client.audio.ClientBossMusic;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL10;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Allow configured BGM gain above one, preserving category and listener volume. */
@Mixin(SoundEngine.class)
public abstract class BossMusicVolumeMixin {
    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Shadow private float getVolume(SoundSource source) { throw new AssertionError(); }

    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F",
            at = @At("HEAD"), cancellable = true)
    private void elderBosses$musicGain(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        if (ClientBossMusic.isBattleMusic(sound)) {
            cir.setReturnValue(Math.max(0.0F, sound.getVolume() * getVolume(sound.getSource())));
        }
    }

    @Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At("RETURN"))
    private void elderBosses$musicChannelGain(SoundInstance sound, CallbackInfo ci) {
        if (!ClientBossMusic.isBattleMusic(sound)) return;
        var handle = instanceToChannel.get(sound);
        if (handle != null) {
            // OpenAL also clamps source gain to one by default. Run on its audio thread.
            handle.execute(channel -> AL10.alSourcef(((BossMusicChannelAccessor) channel).elderBosses$getSource(),
                    AL10.AL_MAX_GAIN, (float) ElderBossesCommonConfig.BOSS_MUSIC_MAX_VOLUME));
        }
    }
}
