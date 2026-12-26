package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.platforms.region.RegionTravel;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.RelativeMovement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Block foreign plot teleports before tickets, entity transfer or client chunk sync. */
@Mixin(ServerPlayer.class)
public abstract class RegionTravelMixin {
    @Inject(method="teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
            at=@At("HEAD"),cancellable=true)
    private void elderBosses$guardDestination(ServerLevel level,double x,double y,double z,
            Set<RelativeMovement> relative,float yaw,float pitch,CallbackInfoReturnable<Boolean> ci){
        if(!RegionTravel.allowed((ServerPlayer)(Object)this,level,x,z))ci.setReturnValue(false);
    }

    @Inject(method="teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V",at=@At("HEAD"),cancellable=true)
    private void elderBosses$guardJump(ServerLevel level,double x,double y,double z,float yaw,float pitch,CallbackInfo ci){
        if(!RegionTravel.allowed((ServerPlayer)(Object)this,level,x,z))ci.cancel();
    }

    @Inject(method="teleportTo(DDD)V",at=@At("HEAD"),cancellable=true)
    private void elderBosses$guardLocal(double x,double y,double z,CallbackInfo ci){
        var player=(ServerPlayer)(Object)this;
        if(!RegionTravel.allowed(player,player.serverLevel(),x,z))ci.cancel();
    }
}
