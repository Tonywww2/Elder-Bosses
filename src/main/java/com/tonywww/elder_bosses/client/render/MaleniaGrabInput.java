package com.tonywww.elder_bosses.client.render;

import com.tonywww.elder_bosses.boss.malenia.MaleniaEntity;
import com.tonywww.elder_bosses.client.vfx.ClientBossRenderIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.player.Player;
import java.util.List;

/** A rigid vanilla player follows the server hand anchor; no paired-body warp. */
public final class MaleniaGrabInput {
    private MaleniaGrabInput() {}
    public static boolean held(Player player) {
        // Same rule as the former 48-block query, read from the shared per-tick boss index.
        var sources=ClientBossRenderIndex.sources();
        if(sources.isEmpty()) return false;
        var bounds=player.getBoundingBox().inflate(48);
        for(var entity:sources) {
            if(entity instanceof MaleniaEntity boss && boss.isAlive() && boss.grabbedEntityId()==player.getId()
                    && bounds.intersects(boss.getBoundingBox())) return true;
        }
        return false;
    }
    public static boolean heldLocal() {var p=Minecraft.getInstance().player;return p!=null && held(p);}
    public static void lock() {
        var mc=Minecraft.getInstance();if(mc.player==null || !held(mc.player))return;
        for(var key:List.of(mc.options.keyUp,mc.options.keyDown,mc.options.keyLeft,mc.options.keyRight,
                mc.options.keyJump,mc.options.keyShift,mc.options.keySprint,mc.options.keyAttack,mc.options.keyUse,
                mc.options.keyDrop,mc.options.keyInventory,mc.options.keySwapOffhand,mc.options.keyPickItem,
                mc.options.keyTogglePerspective)) {key.setDown(false);while(key.consumeClick()) {}}
        for(var key:mc.options.keyHotbarSlots) {key.setDown(false);while(key.consumeClick()) {}}
        var p=mc.player;p.input.forwardImpulse=p.input.leftImpulse=0;p.input.jumping=p.input.shiftKeyDown=false;
        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.stopUsingItem();p.stopFallFlying();
        p.setPose(net.minecraft.world.entity.Pose.STANDING);p.setShiftKeyDown(false);p.setSprinting(false);p.setSwimming(false);
        p.walkAnimation.update(0,1);p.walkDist=p.walkDistO=0;p.attackAnim=p.oAttackAnim=0;p.swinging=false;p.hurtTime=0;
        if(mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)p.closeContainer();
    }
    public static void neutral(PlayerModel<?> model,Player player) {
        if(!held(player))return;
        for(var part:List.of(model.head,model.body,model.leftArm,model.rightArm,model.leftLeg,model.rightLeg))part.resetPose();
        model.head.xRot=(float)Math.toRadians(player.getXRot());
        model.crouching=model.riding=false;model.attackTime=model.swimAmount=0;
        model.leftArmPose=model.rightArmPose=HumanoidModel.ArmPose.EMPTY;
        model.hat.copyFrom(model.head);model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);model.rightPants.copyFrom(model.rightLeg);
    }
}
