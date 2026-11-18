package com.tonywww.elder_bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrabMotion;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeWarp;
import com.tonywww.elder_bosses.client.vfx.ClientBossRenderIndex;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Keep the complete vanilla player model and layers; only translate a rigid, neutral pose. */
public final class ConsortGrabPlayerRenderer {
    private ConsortGrabPlayerRenderer() {}
    public static PromisedConsortEntity owner(Player player) {
        if(player.level()==null) return null;
        // Read the shared per-tick boss index instead of scanning every entity section within 192 blocks;
        // with no boss nearby this returns at once. The grab state is synced data and is read live.
        var sources=ClientBossRenderIndex.sources();
        if(sources.isEmpty()) return null;
        var bounds=player.getBoundingBox().inflate(192);
        for(var entity:sources) {
            if(!(entity instanceof PromisedConsortEntity boss) || boss.isRemoved() || !bounds.intersects(boss.getBoundingBox())) continue;
            var state=boss.sourceGrab();
            if(state.hasUUID("Victim") && state.getUUID("Victim").equals(player.getUUID())) return boss;
        }
        return null;
    }
    public static boolean heldLocal() {
        var player=Minecraft.getInstance().player;return player!=null && owner(player)!=null;
    }
    public static Vec3 position(PromisedConsortEntity boss,double worldMicros) {
        var state=boss.sourceGrab();
        long elapsed=PromisedConsortSourceTimeWarp.from(state.getLongArray("Warp")).sourceAt(Math.max(0,(long)worldMicros-state.getLong("StartMicros")));
        double partial=worldMicros/50_000.0-boss.level().getGameTime();
        Vec3 host=new Vec3(Mth.lerp(partial,boss.xOld,boss.getX()),Mth.lerp(partial,boss.yOld,boss.getY()),Mth.lerp(partial,boss.zOld,boss.getZ()));
        return PromisedConsortSourceGrabMotion.carriedPosition(
                new Vec3(state.getDouble("CaptureX"),state.getDouble("CaptureY"),state.getDouble("CaptureZ")),
                new Vec3(state.getDouble("FloorX"),state.getDouble("FloorY"),state.getDouble("FloorZ")),elapsed,
                new Vec3(state.getDouble("HostX"),state.getDouble("HostY"),state.getDouble("HostZ")),host);
    }
    public static void orient(Player player,PromisedConsortEntity boss) {
        var state=boss.sourceGrab();float yaw=state.getFloat("Yaw"),pitch=state.getFloat("Pitch");
        player.setYRot(yaw);player.yRotO=yaw;player.setXRot(pitch);player.xRotO=pitch;
        player.setYBodyRot(yaw);player.yBodyRotO=yaw;player.setYHeadRot(yaw);player.yHeadRotO=yaw;
        player.stopFallFlying();player.setPose(Pose.STANDING);player.setShiftKeyDown(false);player.setSprinting(false);player.setSwimming(false);
        player.walkAnimation.update(0,1);player.walkAnimation.update(0,1);
        player.walkDist=player.walkDistO=0;player.attackAnim=player.oAttackAnim=0;player.swinging=false;player.hurtTime=0;
    }
    public static void lockLocalInput() {
        var mc=Minecraft.getInstance();if(mc.player==null) return;
        var boss=owner(mc.player);if(boss==null) return;
        for(var key:List.of(mc.options.keyUp,mc.options.keyDown,mc.options.keyLeft,mc.options.keyRight,mc.options.keyJump,
                mc.options.keyShift,mc.options.keySprint,mc.options.keyAttack,mc.options.keyUse,mc.options.keyDrop,
                mc.options.keyInventory,mc.options.keySwapOffhand,mc.options.keyPickItem,mc.options.keyTogglePerspective)) {
            key.setDown(false);while(key.consumeClick()) {}
        }
        for(var key:mc.options.keyHotbarSlots) {key.setDown(false);while(key.consumeClick()) {}}
        mc.player.input.forwardImpulse=0;mc.player.input.leftImpulse=0;mc.player.input.jumping=false;mc.player.input.shiftKeyDown=false;
        mc.player.setDeltaMovement(Vec3.ZERO);orient(mc.player,boss);
        double now=boss.level().getGameTime()*50_000.0;
        Vec3 current=position(boss,now),previous=position(boss,now-50_000);
        mc.player.setPos(current);mc.player.xo=mc.player.xOld=previous.x;mc.player.yo=mc.player.yOld=previous.y;mc.player.zo=mc.player.zOld=previous.z;
        if(mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) mc.player.closeContainer();
    }
    public static void prepare(Player player,float partial,PoseStack stack) {
        var boss=owner(player);if(boss==null) return;
        Vec3 rendered=new Vec3(Mth.lerp(partial,player.xOld,player.getX()),Mth.lerp(partial,player.yOld,player.getY()),Mth.lerp(partial,player.zOld,player.getZ()));
        Vec3 desired=position(boss,(boss.level().getGameTime()+partial)*50_000.0);
        Vec3 delta=desired.subtract(rendered);stack.translate(delta.x,delta.y,delta.z);orient(player,boss);
    }
    public static void neutral(PlayerModel<?> model,Player player) {
        var boss=owner(player);if(boss==null) return;
        for(var part:List.of(model.head,model.body,model.leftArm,model.rightArm,model.leftLeg,model.rightLeg)) part.resetPose();
        model.head.xRot=(float)Math.toRadians(boss.sourceGrab().getFloat("Pitch"));
        model.leftArm.zRot=-.08F;model.rightArm.zRot=.08F;
        model.crouching=false;model.riding=false;model.attackTime=0;model.swimAmount=0;
        model.leftArmPose=HumanoidModel.ArmPose.EMPTY;model.rightArmPose=HumanoidModel.ArmPose.EMPTY;
        model.hat.copyFrom(model.head);model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);model.rightPants.copyFrom(model.rightLeg);
    }
    /** Charm stays on the stable vanilla head instead of the detached source skeleton. */
    public static Vec3 charmPoint(net.minecraft.world.entity.LivingEntity entity,long now,float partial) {
        var boss=entity instanceof Player player?owner(player):null;
        Vec3 base=boss==null?new Vec3(Mth.lerp(partial,entity.xOld,entity.getX()),Mth.lerp(partial,entity.yOld,entity.getY()),Mth.lerp(partial,entity.zOld,entity.getZ())):position(boss,now);
        return base.add(0,entity.getEyeHeight(Pose.STANDING),0).add(entity.getLookAngle().scale(.185));
    }
}
