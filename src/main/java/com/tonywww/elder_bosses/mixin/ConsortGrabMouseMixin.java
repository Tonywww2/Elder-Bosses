package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.client.render.ConsortGrabPlayerRenderer;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class ConsortGrabMouseMixin {
    @Inject(method={"turnPlayer","onScroll"},at=@At("HEAD"),cancellable=true)
    private void elderBosses$grabMouse(CallbackInfo ci) {
        if(ConsortGrabPlayerRenderer.heldLocal() || com.tonywww.elder_bosses.client.render.MaleniaGrabInput.heldLocal()) ci.cancel();
    }
}
