package com.tonywww.elder_bosses.boss.promisedconsort.source;

import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueEvent;
import com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot;
import com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortHitSpec;
import com.tonywww.elder_bosses.combat.damage.DamageFormula;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** ThrowParam34522000 and player70890 state, including release on every invalidation path. */
public final class PromisedConsortSourceGrab {
    private static final Map<UUID,PromisedConsortSourceGrab> HELD=new HashMap<>();
    private static final Set<PromisedConsortSourceGrab> ACTIVE=Collections.newSetFromMap(new WeakHashMap<>());
    private final PromisedConsortSourceCombat combat;
    private final PromisedConsortEntity owner;
    private final Set<UUID> charmed=new HashSet<>(),heartStolen=new HashSet<>();
    private final Map<UUID,Long> charmStart=new HashMap<>();
    private ServerPlayer victim,pending;
    private Vec3 releaseAnchor,holdFloor,holdHost;
    private float holdYaw,holdPitch;
    private long start;
    private boolean oldGravity,oldPhysics,charmApplied,vowContinued,charmedAtCapture,hitResolved;
    public record SavedState(Set<UUID> charmed,Set<UUID> heartStolen,Map<UUID,Long> charmStart,boolean interruptedThrow) {}
    public PromisedConsortSourceGrab(PromisedConsortSourceCombat combat,PromisedConsortEntity owner) {this.combat=combat;this.owner=owner;ACTIVE.add(this);}
    public static void clearCharm(LivingEntity target) {
        for(var grab:List.copyOf(ACTIVE)) {grab.charmed.remove(target.getUUID());grab.heartStolen.remove(target.getUUID());grab.charmStart.remove(target.getUUID());if(grab.victim==target || grab.pending==target) grab.release();}
    }
    public void applyCharm(LivingEntity target) {charmed.add(target.getUUID());charmStart.putIfAbsent(target.getUUID(),combat.worldMicros());}
    public net.minecraft.nbt.ListTag charmTags() {
        var list=new net.minecraft.nbt.ListTag();for(var id:charmed) {var tag=new net.minecraft.nbt.CompoundTag();tag.putUUID("Player",id);tag.putLong("Born",charmStart.get(id));list.add(tag);}return list;
    }
    public void close() {release();ACTIVE.remove(this);}
    public static boolean held(LivingEntity entity) {return HELD.containsKey(entity.getUUID());}
    public boolean active() {return victim!=null || pending!=null;}
    public static long pairedMicros(PromisedConsortSourceTimeWarp warp,long start,long now) {
        return warp.sourceAt(Math.max(0,now-start));
    }
    public static boolean damageDue(long elapsed,boolean resolved) {
        return elapsed>=9_333_333 && !resolved;
    }
    public static boolean instantKill(boolean enabled,boolean capturedCharmed,boolean stillCharmed) {
        return enabled && capturedCharmed && stillCharmed;
    }
    public static DamageFormula damage(PromisedConsortSourceConfigSnapshot config,boolean repeatedCharm) {
        double multiplier=repeatedCharm?2:1;
        return new DamageFormula(config.number("grab.damage.flat")*multiplier,config.number("grab.damage.attack_ratio")*multiplier);
    }
    public SavedState save() {return new SavedState(Set.copyOf(charmed),Set.copyOf(heartStolen),Map.copyOf(charmStart),active());}
    public void restore(SavedState saved,long shift) {charmed.clear();charmed.addAll(saved.charmed());heartStolen.clear();heartStolen.addAll(saved.heartStolen());saved.charmStart().forEach((id,t)->charmStart.put(id,t+shift));}
    public Set<Integer> targetEffects(LivingEntity target) {
        if(target==null) return Set.of();
        if(owner.sourceConfig().flag("grab.instant_kill_enabled") && heartStolen.contains(target.getUUID())) return Set.of(19680,19681);
        return charmed.contains(target.getUUID())?Set.of(19681):Set.of();
    }
    private boolean tryCapture(LivingEntity target,Vec3 contact) {
        if(owner.isDisengaging() || active() || !(target instanceof ServerPlayer player) || player.isSpectator() || player.hasDisconnected()
                || HELD.containsKey(player.getUUID()) || player.level()!=owner.level() || !player.isAlive()
                || contact.subtract(player.position()).horizontalDistance()>owner.sourceConfig().number("grab.max_capture_distance")*owner.sourceConfig().rangeFactor() || Math.abs(contact.y-player.getY())>owner.sourceConfig().number("grab.max_capture_height")*owner.sourceConfig().rangeFactor()+PromisedConsortSourceCollision.VERTICAL_PADDING) return false;
        // Latch the charm present at contact, before this throw can apply19681.
        charmedAtCapture=charmed.contains(player.getUUID());
        heartStolen.remove(player.getUUID());
        pending=player;return true;
    }
    /** Returns the contact time so the boss stops before moving past the captured player. */
    public long samplePath(PromisedConsortSourceCombat.Frame frame,long previous,long now) {
        if(active() || frame.playback.actor().taeId()!=3020) return now;
        long first=Math.max(previous,frame.playback.worldAtSource(PromisedConsortSourceGrabMotion.PATH_BEGIN));
        long last=Math.min(now,frame.playback.worldAtSource(PromisedConsortSourceGrabMotion.PATH_END));
        if(last<first) return now;
        var area=PromisedConsortSourceGroundAreas.configured(owner.sourceConfig(),3020,19,
                new PromisedConsortSourcePose.Point(0,0,0),0);
        double width=area.width();
        double below=1+PromisedConsortSourceCollision.VERTICAL_PADDING,above=area.height()+PromisedConsortSourceCollision.VERTICAL_PADDING;
        Vec3 from=frame.projected(first);
        int samples=Math.max(1,(int)Math.ceil((last-first)/8_333.0));
        for(int i=1;i<=samples;i++) {
            long at=first+(last-first)*i/samples;Vec3 to=frame.projected(at);
            var candidates=owner.level().getEntitiesOfClass(ServerPlayer.class,
                    PromisedConsortSourceGrabMotion.bounds(from,to,area.length(),width,below,above),
                    p->p.isAlive() && !owner.isAttackImmune(p) && combat.canDamageSegment(frame.playback.actor(),p.getUUID()));
            candidates.sort(Comparator.comparingDouble(p->p.position().distanceToSqr(to)));
            for(var target:candidates) if(PromisedConsortSourceGrabMotion.contacts(from,to,frame.playback.yawAt(at,frame.initialYaw),
                    area.length(),width,below,above,target.getBoundingBox()) && tryCapture(target,to)) {
                combat.claimContact(frame.playback.actor(),target.getUUID());return at;
            }
            from=to;
        }
        return now;
    }
    public void tick(long now) {
        charmed.removeIf(id->{var player=owner.level().getServer().getPlayerList().getPlayer(id);return player!=null && !player.isAlive();});
        heartStolen.retainAll(charmed);
        charmStart.keySet().retainAll(charmed);
        if(pending!=null) {
            victim=pending;pending=null;start=now;releaseAnchor=victim.position();oldGravity=victim.isNoGravity();oldPhysics=victim.noPhysics;
            charmApplied=false;vowContinued=false;hitResolved=false;HELD.put(victim.getUUID(),this);
            victim.stopRiding();victim.stopUsingItem();victim.setNoGravity(true);victim.noPhysics=true;
            combat.startThrow();owner.setTarget(victim);holdYaw=owner.getYRot()+180;holdHost=owner.position();
            Vec3 anchor=combat.bodyFrame().point(231,now);
            Vec3 ground=PromisedConsortSourceGroundAreas.ground(owner,anchor);
            holdFloor=new Vec3(anchor.x,Math.max(ground.y+.05,releaseAnchor.y),anchor.z);
            Vec3 view=owner.getEyePosition().subtract(holdFloor.add(0,PromisedConsortSourceGrabMotion.LIFT_HEIGHT+victim.getEyeHeight(net.minecraft.world.entity.Pose.STANDING),0));
            holdPitch=(float)net.minecraft.util.Mth.clamp(-Math.toDegrees(Math.atan2(view.y,view.horizontalDistance())),-60,60);
            owner.setSourceGrab(victim.getUUID(),start,holdYaw,holdPitch,releaseAnchor,holdFloor);
            owner.sourceGrabDialogue(captureDialogue(charmedAtCapture));
        }
        if(victim==null) return;
        if(owner.isRemoved() || !owner.isAlive() || owner.isSourceDefeated() || victim.isRemoved() || !victim.isAlive()
                || victim.hasDisconnected() || victim.isSpectator() || victim.level()!=owner.level()) {release();return;}
        // The paired player clock belongs to4100. The host can enter20012
        // before release; restarting the player's gates on that clip holds and
        // repositions the victim long after the original paired movie ended.
        long elapsed=pairedMicros(owner.sourceConfig().warp(4100),start,now);
        // Original target TAE applies19682 at frame3. The player HKS combines
        // this with an existing19681 to set19680 on a repeated capture. Charm
        // first applied during this throw must never arm its own instant kill.
        boolean repeatedCharm=charmedAtCapture && charmed.contains(victim.getUUID());
        boolean lethal=instantKill(owner.sourceConfig().flag("grab.instant_kill_enabled"),charmedAtCapture,charmed.contains(victim.getUUID()));
        if(elapsed>=100_000 && lethal) heartStolen.add(victim.getUUID());
        // First charm is authored at181/30 seconds, not at the end of the movie.
        if(!charmApplied && elapsed>=6_033_333) {applyCharm(victim);charmApplied=true;combat.audio().charm(victim.position());}
        var frame=combat.bodyFrame();
        if(frame==null || frame.playback.actor().taeId()!=4100 && frame.playback.actor().taeId()!=20012) {release();return;}
        if(!vowContinued && elapsed>=2_000_000) {
            vowContinued=true;
            if(!charmedAtCapture) owner.sourceGrabDialogue(PromisedConsortDialogueEvent.GRAB_VOW_END);
        }
        Vec3 anchor=PromisedConsortSourceGrabMotion.carriedPosition(releaseAnchor,holdFloor,elapsed,holdHost,owner.position());
        victim.stopFallFlying();victim.setSprinting(false);victim.setShiftKeyDown(false);victim.setSwimming(false);
        victim.setPose(net.minecraft.world.entity.Pose.STANDING);
        victim.connection.teleport(anchor.x,anchor.y,anchor.z,holdYaw,holdPitch);
        victim.setYBodyRot(holdYaw);victim.setYHeadRot(holdYaw);
        victim.setDeltaMovement(Vec3.ZERO);victim.fallDistance=0;
        // TAE227 sets EZ State Flag0 at280/30s. ThrowDef HKS uses this
        // gate with19680 to enter charm death; this is not clip completion.
        // Every completed grab resolves once here. With instant kill disabled,
        // repeated charm doubles the entire base formula, including flat damage.
        if(damageDue(elapsed,hitResolved)) {
            hitResolved=true;
            ServerPlayer target=victim;
            if(lethal) {
                release();
                target.hurt(owner.level().damageSources().genericKill(),Float.MAX_VALUE);
                charmed.remove(target.getUUID());heartStolen.remove(target.getUUID());
            } else {
                owner.damageTarget(target,frame.playback.actor().actionSequence(),new PromisedConsortHitSpec(
                        "source:grab",damage(owner.sourceConfig(),repeatedCharm),PromisedConsortHitSpec.DamageKind.HOLY,false,1))
                        .ifPresent(hit->owner.recordSourceOutcomes(List.of(hit)));
                if(!target.isAlive()) release();
            }
        }
        if(victim!=null && elapsed>=PromisedConsortSourceGrabMotion.RELEASE) {
            // JumpTable51 ends and69/87 plus input320 begin at frame290.
            release();
        }
    }
    public static PromisedConsortDialogueEvent captureDialogue(boolean alreadyCharmed) {
        return alreadyCharmed ? PromisedConsortDialogueEvent.GRAB_CHARM : PromisedConsortDialogueEvent.GRAB_VOW_BEGIN;
    }
    public void release() {
        owner.clearSourceGrabDialogue();
        pending=null;charmedAtCapture=false;owner.setSourceGrab(null,0,0);if(victim==null) return;
        ServerPlayer target=victim;victim=null;HELD.remove(target.getUUID(),this);
        target.setNoGravity(oldGravity);target.noPhysics=oldPhysics;target.fallDistance=0;target.setDeltaMovement(Vec3.ZERO);
        if(target.isAlive() && !target.hasDisconnected() && target.level()==owner.level()) {
            Vec3 safe=PromisedConsortSourceGroundAreas.ground(owner,target.position()).add(0,.05,0);
            if(!owner.level().noCollision(target,target.getBoundingBox().move(safe.subtract(target.position())))) safe=releaseAnchor;
            if(safe!=null && owner.level().noCollision(target,target.getBoundingBox().move(safe.subtract(target.position()))))
                target.connection.teleport(safe.x,safe.y,safe.z,target.getYRot(),target.getXRot());
        }
    }
}
