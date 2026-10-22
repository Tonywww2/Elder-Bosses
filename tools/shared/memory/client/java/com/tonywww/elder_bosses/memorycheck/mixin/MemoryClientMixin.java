package com.tonywww.elder_bosses.memorycheck.mixin;
import com.tonywww.elder_bosses.memorycheck.MemoryClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Minecraft.class)
public abstract class MemoryClientMixin {
    @Inject(method="tick",at=@At("RETURN"))
    private void memoryCheck$tick(CallbackInfo ci) {MemoryClient.tick();}
}
