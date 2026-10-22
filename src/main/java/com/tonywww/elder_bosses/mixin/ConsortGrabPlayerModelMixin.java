package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.client.render.ConsortGrabPlayerRenderer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class ConsortGrabPlayerModelMixin {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("RETURN"))
    private void elderBosses$rigidGrab(LivingEntity entity,float swing,float amount,float age,float yaw,float pitch,CallbackInfo ci) {
        if(entity instanceof Player player) {ConsortGrabPlayerRenderer.neutral((PlayerModel<?>)(Object)this,player);com.tonywww.elder_bosses.client.render.MaleniaGrabInput.neutral((PlayerModel<?>)(Object)this,player);}
    }
}
