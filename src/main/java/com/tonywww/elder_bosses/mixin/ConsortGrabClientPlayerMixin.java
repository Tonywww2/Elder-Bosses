package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.client.render.ConsortGrabPlayerRenderer;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class ConsortGrabClientPlayerMixin {
    @Inject(method="aiStep",at={@At("HEAD"),@At("RETURN")})
    private void elderBosses$grabInput(CallbackInfo ci) {ConsortGrabPlayerRenderer.lockLocalInput();com.tonywww.elder_bosses.client.render.MaleniaGrabInput.lock();}
}
