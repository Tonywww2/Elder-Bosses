package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.client.render.ConsortGrabPlayerRenderer;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fixed orientation and a standard standing eye follow the same rigid lift as the body. */
@Mixin(Camera.class)
public abstract class ConsortGrabCameraMixin {
    @Shadow protected abstract void setPosition(double x,double y,double z);
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Inject(method="setup",at=@At("HEAD"))
    private void elderBosses$grabOrientation(BlockGetter level,Entity entity,boolean thirdPerson,boolean mirrored,float partial,CallbackInfo ci) {
        if(entity instanceof Player player) {
            var boss=ConsortGrabPlayerRenderer.owner(player);if(boss!=null) ConsortGrabPlayerRenderer.orient(player,boss);
        }
    }
    @Inject(method="setup",at=@At("RETURN"))
    private void elderBosses$sourceGrabEye(BlockGetter level,Entity entity,boolean thirdPerson,boolean mirrored,float partial,CallbackInfo ci) {
        if(thirdPerson || !(entity instanceof Player player)) return;
        var boss=ConsortGrabPlayerRenderer.owner(player);if(boss==null) return;
        var eye=ConsortGrabPlayerRenderer.position(boss,(boss.level().getGameTime()+partial)*50_000).add(0,player.getEyeHeight(net.minecraft.world.entity.Pose.STANDING),0);
        setPosition(eye.x,eye.y,eye.z);setRotation(boss.sourceGrab().getFloat("Yaw"),boss.sourceGrab().getFloat("Pitch"));
    }
}
