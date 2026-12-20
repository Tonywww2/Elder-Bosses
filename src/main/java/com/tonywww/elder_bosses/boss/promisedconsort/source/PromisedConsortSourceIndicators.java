package com.tonywww.elder_bosses.boss.promisedconsort.source;

import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;
import java.util.*;
import static com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.*;
import static com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeline.*;
import static com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourcePose.Point;

/** Ground warnings use authored skill footprints. Exact mode separately retains locked sword sweeps. */
public final class PromisedConsortSourceIndicators {
    public record Key(Actor actor,int event) {}
    public record Slice(long at,PromisedConsortSourceHitVolumes.Capsule capsule) {}
    public record Sweep(int slot,int point,double radius,List<Slice> slices) {public Sweep {slices=List.copyOf(slices);}}
    public record Danger(Key key,long start,long lock,long active,long end,boolean locked,PromisedConsortSourceGroundAreas.Area area,double pathExtension,List<Sweep> sweeps) {
        public Danger {sweeps=List.copyOf(sweeps);}
    }
    public record SavedSlice(long sourceMicros, Point first, Point second) {}
    public record SavedSweep(int slot, int point, List<SavedSlice> slices) {}
    public record SavedDanger(Key key, boolean locked, Point anchor, double yaw, double pathExtension, List<SavedSweep> sweeps) {}
    public record SavedState(List<SavedDanger> dangers) {}
    private final PromisedConsortSourceCombat combat;
    private final PromisedConsortEntity owner;
    private final Map<Key,Danger> dangers=new LinkedHashMap<>();
    private final Map<Key,Long> preparedAt=new HashMap<>();
    // Display-only tells for scheduled actors, and when each tell began.
    private final Map<Key,Danger> previews=new LinkedHashMap<>();
    private final Map<Key,Long> announced=new HashMap<>();
    public PromisedConsortSourceIndicators(PromisedConsortSourceCombat combat,PromisedConsortEntity owner) {this.combat=combat;this.owner=owner;}
    public void prepare(long now) {
        dangers.entrySet().removeIf(e->e.getValue().end()+GAME_TICK_MICROS<=now || combat.frame(e.getKey().actor())==null);
        preparedAt.keySet().retainAll(dangers.keySet());
        long lead=(long)(owner.sourceConfig().number("hit_detection.warning_lead_ticks")*GAME_TICK_MICROS);
        previews.clear();
        for(var frame:combat.frames()) for(var event:combat.clip(frame.playback.actor().taeId()).events()) {
            if(event.type()!=1 || !event.appliesTo(frame.playback.actor().stateInfo())) continue;
            long active=contactStart(frame,event),end=contactEnd(frame,event);
            if(end<=now) continue;
            String prefix=owner.sourceConfig().segment(frame.playback.actor().taeId());
            Key key=new Key(frame.playback.actor(),event.index());
            // A clone can be dispatched just before its own first sample.
            // A visible tell must never bring forward gameplay locks or sweeps.
            if(now<frame.playback.startWorldMicros()) {
                preview(frame,event,now,lead);
                continue;
            }
            long start=Math.max(frame.playback.startWorldMicros(),active-lead);
            if(now<start) continue;
            Danger old=dangers.get(key);
            if(old!=null && (old.locked() || preparedAt.getOrDefault(key,-1L)==now)) continue;
            long lock=frame.warningLockAt(event,Math.max(start,active-(long)(owner.sourceConfig().number(prefix+"target_lock_lead_ticks")*GAME_TICK_MICROS)));
            var grouped=new LinkedHashMap<String,List<Slice>>();
            int samples=owner.sourceConfig().flag("hit_detection.simple_ranges") || PromisedConsortSourceCombat.liveContact(frame.playback.actor().taeId())?0:Math.max(2,Math.min(47,(int)Math.ceil((end-active)/16_667.0)+1));
            for(int i=0;i<samples;i++) {
                long at=active+(Math.max(0,end-active-1))*i/(samples-1);
                for(var capsule:combat.capsules(frame,event.index(),at)) grouped.computeIfAbsent(capsule.primitiveSlot()+":"+capsule.sourcePointIndex(),k->new ArrayList<>()).add(new Slice(at,capsule));
            }
            var sweeps=grouped.values().stream().map(slices->{var c=slices.get(0).capsule();return new Sweep(c.primitiveSlot(),c.sourcePointIndex(),c.radius(),slices);}).toList();
            var area=PromisedConsortSourceGroundAreas.warningArea(owner,frame,event.index(),active);
            var dimensions=PromisedConsortSourceGroundAreas.configured(owner.sourceConfig(),frame.playback.actor().taeId(),event.index(),area.anchor(),area.yaw());
            dangers.put(key,new Danger(key,start,lock,active,end,now>=lock,area,Math.max(0,area.length()-dimensions.length()),sweeps));
            preparedAt.put(key,now);
        }
        // A continuation or clone whose contact comes sooner than one full lead
        // after it starts is announced while its predecessor is still playing.
        // The same key carries the warning on when the actor really starts.
        for(var frame:combat.previewFrames(now)) for(var event:combat.clip(frame.playback.actor().taeId()).events()) {
            if(event.type()!=1 || !event.appliesTo(frame.playback.actor().stateInfo())) continue;
            preview(frame,event,now,lead);
        }
    }
    private void preview(PromisedConsortSourceCombat.Frame frame,Event event,long now,long lead) {
        long active=contactStart(frame,event),start=Math.max(0,active-lead);
        Key key=new Key(frame.playback.actor(),event.index());
        if(start>=frame.playback.startWorldMicros() || now<start || dangers.containsKey(key)) return;
        String prefix=owner.sourceConfig().segment(frame.playback.actor().taeId());
        long lock=frame.warningLockAt(event,Math.max(frame.playback.startWorldMicros(),active-(long)(owner.sourceConfig().number(prefix+"target_lock_lead_ticks")*GAME_TICK_MICROS)));
        var area=PromisedConsortSourceGroundAreas.warningArea(owner,frame,event.index(),active);
        previews.put(key,new Danger(key,start,lock,active,contactEnd(frame,event),false,area,0,List.of()));
    }
    private static long contactStart(PromisedConsortSourceCombat.Frame frame,Event event) {
        return frame.playback.worldAtSource(frame.playback.actor().taeId()==3020 && event.index()==19
                ?PromisedConsortSourceGrabMotion.PATH_BEGIN:event.startMicros());
    }
    private static long contactEnd(PromisedConsortSourceCombat.Frame frame,Event event) {
        return frame.playback.worldAtSource(frame.playback.actor().taeId()==3020 && event.index()==19
                ?PromisedConsortSourceGrabMotion.PATH_END:event.endMicros());
    }
    /** Collision interpolates the locked trajectory, never re-aiming a locked warning. */
    public List<PromisedConsortSourceHitVolumes.Capsule> capsules(Actor actor,int event,long time) {
        Danger danger=dangers.get(new Key(actor,event));
        if(danger==null || !danger.locked()) return List.of();
        var result=new ArrayList<PromisedConsortSourceHitVolumes.Capsule>();
        for(var sweep:danger.sweeps()) {
            var slices=sweep.slices();Slice a=slices.get(0),b=a;
            for(var slice:slices) {if(slice.at()>time) {b=slice;break;}a=slice;b=slice;}
            double t=a.at()==b.at()?0:Math.max(0,Math.min(1,(double)(time-a.at())/(b.at()-a.at())));
            var first=lerp(a.capsule().first(),b.capsule().first(),t);var second=lerp(a.capsule().second(),b.capsule().second(),t);
            var c=a.capsule();result.add(new PromisedConsortSourceHitVolumes.Capsule(c.primitiveSlot(),c.sourcePointIndex(),first,second,c.radius(),c.hitType(),c.priority()));
        }
        return result;
    }
    public PromisedConsortSourceGroundAreas.Area area(Actor actor,int event) {
        var danger=dangers.get(new Key(actor,event));return danger==null?null:danger.area();
    }
    private static Point lerp(Point a,Point b,double t) {return new Point(a.x()+(b.x()-a.x())*t,a.y()+(b.y()-a.y())*t,a.z()+(b.z()-a.z())*t);}
    public List<IndicatorSnapshotPacket> packets(long gameTick) {
        long now=gameTick*GAME_TICK_MICROS;var packets=new ArrayList<IndicatorSnapshotPacket>();
        // prepare() can run several times in a tick, including between the
        // summon trigger and actor dispatch. Only retire tells after dispatch.
        announced.keySet().removeIf(key->!dangers.containsKey(key) && !previews.containsKey(key));
        for(var preview:previews.values()) announced.merge(preview.key(),preview.start(),Math::min);
        var shown=new ArrayList<>(dangers.values());
        for(var preview:previews.values()) if(!dangers.containsKey(preview.key())) shown.add(preview);
        for(var danger:shown) {
            if(now>=danger.end()) continue;
            Actor actor=danger.key().actor();
            var attack=PromisedConsortSourceAssets.hitVolumes().require(actor.taeId(),danger.key().event());
            var row=combat.attackRow(attack.id());
            boolean holy=PromisedConsortSourceExecutionData.number(row,"atkDark")>0,fire=PromisedConsortSourceExecutionData.number(row,"atkFire")>0,magic=PromisedConsortSourceExecutionData.number(row,"atkMag")>0;
            StyleRole style=actor.slot()>=0?StyleRole.CLONE_GOLD:holy?StyleRole.HOLY_IVORY:fire?StyleRole.BLOODFLAME_RED:magic?StyleRole.GRAVITY_PURPLE:StyleRole.PHYSICAL_GOLD;
            Semantic semantic=holy?Semantic.HOLY:fire?Semantic.BLOODFLAME:magic?Semantic.GRAVITY:Semantic.PHYSICAL;
            long active=tick(danger.active()),start=Math.min(active,tick(announced.getOrDefault(danger.key(),danger.start()))),lock=Math.max(start,Math.min(active,tick(danger.lock()))),end=Math.max(active+1,tick(danger.end()));
            IndicatorState state=gameTick>=active?IndicatorState.ACTIVE:gameTick>=lock?IndicatorState.IMMINENT:IndicatorState.TRACKING;
                var frame=combat.frame(actor);
                var area=frame!=null && PromisedConsortSourceCombat.liveContact(actor.taeId()) && now>=danger.active()
                        ?PromisedConsortSourceGroundAreas.warningArea(owner,frame,danger.key().event(),now):danger.area();
                String id="source:"+actor.actionSequence()+":"+actor.segmentIndex()+":"+actor.slot()+":"+actor.taeId()+":"+danger.key().event();
                boolean cue=attack.throwFlag()==0 && !fire && owner.sourceGuardEnabled();
                packets.add(new IndicatorSnapshotPacket(owner.getId(),id,gameTick<active?SegmentSlot.NEXT:SegmentSlot.CURRENT,style,semantic,state,area.shape(),point(area.anchor()),(float)area.yaw(),area.ranges(),List.of(),start,lock,active,end,cue,cue?owner.sourceGuardCuePulseCount():0,cue?owner.sourceGuardCueRgb():0));
        }
        return packets;
    }
    private static long tick(long micros) {return Math.max(0,(micros+GAME_TICK_MICROS-1)/GAME_TICK_MICROS);}
    private static IndicatorSnapshotPacket.Point point(Point p) {return new IndicatorSnapshotPacket.Point(p.x(),p.y(),p.z());}
    public void cancel(Actor actor) {
        dangers.keySet().removeIf(k->k.actor().equals(actor));
        preparedAt.keySet().removeIf(k->k.actor().equals(actor));
    }
    public SavedState save() {
        return new SavedState(dangers.values().stream().filter(d -> combat.frame(d.key().actor()) != null).map(d -> {
            var frame = combat.frame(d.key().actor());
            var sweeps = d.sweeps().stream().map(s -> new SavedSweep(s.slot(),s.point(),s.slices().stream()
                    .map(p -> new SavedSlice(frame.playback.sourceMicros(p.at()),p.capsule().first(),p.capsule().second())).toList())).toList();
            return new SavedDanger(d.key(),d.locked(),d.area().anchor(),d.area().yaw(),
                    d.pathExtension(),sweeps);
        }).toList());
    }
    public void restore(SavedState state,long shift) {
        dangers.clear();preparedAt.clear();previews.clear();announced.clear();
        for (var saved : state.dangers()) {
            var actor = saved.key().actor(); var frame = combat.frame(actor);
            if (frame == null) continue;
            var dimensions = PromisedConsortSourceGroundAreas.configured(owner.sourceConfig(),actor.taeId(),saved.key().event(),saved.anchor(),saved.yaw());
            var area = new PromisedConsortSourceGroundAreas.Area(dimensions.shape(),saved.anchor(),saved.yaw(),
                    dimensions.length()+saved.pathExtension(),dimensions.width(),dimensions.angle(),dimensions.height());
            var sweeps = new ArrayList<Sweep>();
            for (var sweep : saved.sweeps()) {
                var slices = new ArrayList<Slice>();
                for (var slice : sweep.slices()) {
                    long at = frame.playback.worldAtSource(slice.sourceMicros());
                    var current = combat.capsules(frame,saved.key().event(),at).stream()
                            .filter(c -> c.primitiveSlot()==sweep.slot() && c.sourcePointIndex()==sweep.point()).findFirst();
                    current.ifPresent(c -> slices.add(new Slice(at,new PromisedConsortSourceHitVolumes.Capsule(
                            c.primitiveSlot(),c.sourcePointIndex(),slice.first(),slice.second(),c.radius(),c.hitType(),c.priority()))));
                }
                if (!slices.isEmpty()) sweeps.add(new Sweep(sweep.slot(),sweep.point(),slices.get(0).capsule().radius(),slices));
            }
            var event = combat.clip(actor.taeId()).events().stream().filter(e -> e.index()==saved.key().event()).findFirst().orElseThrow();
            long active=contactStart(frame,event),end=contactEnd(frame,event);
            long start=Math.max(frame.playback.startWorldMicros(),active-(long)(owner.sourceConfig().number("hit_detection.warning_lead_ticks")*GAME_TICK_MICROS));
            long lock=frame.warningLockAt(event,Math.max(start,active-(long)(owner.sourceConfig().number(owner.sourceConfig().segment(actor.taeId())+"target_lock_lead_ticks")*GAME_TICK_MICROS)));
            dangers.put(saved.key(),new Danger(saved.key(),start,lock,active,end,saved.locked(),area,saved.pathExtension(),sweeps));
        }
    }
}
