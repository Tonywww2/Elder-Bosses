package com.tonywww.elder_bosses.boss.malenia.source;

import com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaPhase;
import com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionPlan;
import com.tonywww.elder_bosses.boss.malenia.execution.MaleniaServerIntent;
import com.tonywww.elder_bosses.combat.action.ActionStage;
import com.tonywww.elder_bosses.combat.action.ActionTimeline;
import com.tonywww.elder_bosses.combat.damage.DamageChannel;
import com.tonywww.elder_bosses.combat.damage.DamageFormula;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import static com.tonywww.elder_bosses.boss.malenia.execution.MaleniaServerIntent.*;

/** One clock for the source pose, extracted path, contacts and telegraphs. */
public record MaleniaSourceProgram(MaleniaActionId id, ActionTimeline timeline, MaleniaActionPlan plan,
                                   List<Segment> segments, double ticksPerSecond, double missSeconds,
                                   WindupClock clock, boolean opening) {
    public record Segment(int clip, double start, double duration) {}
    public record Sample(int clip, double seconds, double nextSeconds) {}

    /** Retime only the initial preparation; active motion and recovery keep their rate. */
    public record WindupClock(int originalTicks, int adjustedTicks) {
        public double gameTicks(double sourceTicks) {
            if(originalTicks==0)return sourceTicks;
            return sourceTicks<originalTicks?sourceTicks*adjustedTicks/originalTicks:
                    sourceTicks-originalTicks+adjustedTicks;
        }
        public double sourceTicks(double gameTicks) {
            if(adjustedTicks==0)return gameTicks;
            return gameTicks<adjustedTicks?gameTicks*originalTicks/adjustedTicks:
                    gameTicks-adjustedTicks+originalTicks;
        }
    }

    public Sample sample(double tick) {
        double time=clock.sourceTicks(Math.max(0,tick)+1)/ticksPerSecond;
        double next=clock.sourceTicks(Math.max(0,tick)+2)/ticksPerSecond;
        Segment chosen=segments.get(segments.size()-1);
        for(var segment:segments) if(time<segment.start()+segment.duration()) {chosen=segment;break;}
        return new Sample(chosen.clip(),Math.max(0,Math.min(chosen.duration(),time-chosen.start())),
                Math.max(0,Math.min(chosen.duration(),next-chosen.start())));
    }
    public double gameTicks(double sourceSeconds) {return clock.gameTicks(sourceSeconds*ticksPerSecond);}
    public int at(double seconds) { return Math.max(0,Math.min(plan.totalTicks()-1,(int)Math.floor(gameTicks(seconds)))); }

    /** Preparation uses the backward step, rather than a random lateral counter. */
    public static long waterfowlPreparationSeed(long seed) {
        int count=MaleniaSourceBank.instance().chains(MaleniaActionId.RETREAT_SLASH.serializedName()).size();
        return seed-Long.remainderUnsigned(seed,count);
    }

    public static MaleniaSourceProgram create(MaleniaSkillConfigSnapshot c, MaleniaActionId id,
                                               MaleniaPhase phase,long seed,ActionTimeline configured) {
        return create(c,id,phase,seed,configured,false);
    }
    public static MaleniaSourceProgram create(MaleniaSkillConfigSnapshot c, MaleniaActionId id,
                                               MaleniaPhase phase,long seed,ActionTimeline configured,boolean opening) {
        var bank=MaleniaSourceBank.instance();var options=bank.chains(id.serializedName());
        var chain=new ArrayList<>(options.get((int)Long.remainderUnsigned(seed,options.size())));
        if(phase==MaleniaPhase.PHASE_TWO) {
            chain.replaceAll(bank::phaseTwo);
            if(id==MaleniaActionId.WATERFOWL_DANCE) chain=new ArrayList<>(List.of(3038));
        } else if(id==MaleniaActionId.FLYING_SLASH) chain=new ArrayList<>(options.get((int)Long.remainderUnsigned(seed,2)));
        if(opening && id==MaleniaActionId.SCARLET_AEONIA)chain=new ArrayList<>(List.of(20002));
        // Existing timing entries collectively tune the source family's cadence.
        // Variants share the family's movement speed rather than
        // squeezing a five-link source combo into a two-hit configured duration.
        double nominal=nominalTicks(id);
        double rate=20*configured.totalTicks()/nominal/MaleniaSourceApproach.playbackSpeed(id);
        var segments=new ArrayList<Segment>();double duration=0,first=Double.POSITIVE_INFINITY,last=0;
        for(int i=0;i<chain.size();i++) {
            var clip=bank.clip(chain.get(i));double end=clip.duration();
            double lastHit=clip.events().stream().filter(e->e.type()==1 || e.type()==2).mapToDouble(e->e.end()).max().orElse(0);
            if(i<chain.size()-1) end=Math.min(end,clip.events().stream().filter(e->e.type()==0 && e.fields().get("Jump Table ID").getAsInt()==23 && e.start()>=lastHit)
                    .mapToDouble(MaleniaSourceBank.Event::start).min().orElse(end));
            segments.add(new Segment(clip.id(),duration,end));
            for(var e:clip.events()) if(e.type()==1 && accepts(e,phase) && e.start()<end) {
                first=Math.min(first,duration+e.start());last=Math.max(last,duration+Math.min(end,e.end()));
            }
            duration+=end;
        }
        double miss=duration;
        if(id==MaleniaActionId.GRAB_IMPALE) {first=39.0/30;last=51.0/30;duration=Math.max(duration,last+bank.clip(4100).duration());}
        if(!Double.isFinite(first)) first=0;
        int total=Math.max(3,(int)Math.ceil(duration*rate));
        int windup=Math.max(0,Math.min(total-2,(int)Math.floor(first*rate)));
        int activeEnd=Math.max(windup+1,Math.min(total-1,(int)Math.ceil(last*rate)));
        var intents=new ArrayList<MaleniaActionPlan.ScheduledIntent>();
        opening=opening && id==MaleniaActionId.SCARLET_AEONIA;
        double baseRange=MaleniaSpatial.SCALE*c.tuning(id).rangeMultiplier()*dimensionRatio(c,id);
        double range=baseRange*MaleniaSpatial.skillRangeMultiplier(opening);
        double travelRange=baseRange*MaleniaSourceApproach.travelMultiplier(id);
        // Contact and travel bonuses are independent, including the opening exception.
        double contactRange=range*MaleniaSpatial.slashRangeMultiplier(id,phase);
        if(duration*rate>com.tonywww.elder_bosses.network.NetworkLimits.MAX_TICKS)
            throw new IllegalArgumentException("Source action exceeds network tick limit: "+id);
        int ordinal=0;
        for(var segment:segments) {
            var clip=bank.clip(segment.clip());
            int from=(int)Math.floor(segment.start()*rate), to=Math.min(total,(int)Math.ceil((segment.start()+segment.duration())*rate));
            if(id==MaleniaActionId.GRAB_IMPALE) to=total;
            var contactKeys=new java.util.HashMap<Double,String>();
            boolean radialWaterfowl=id==MaleniaActionId.WATERFOWL_DANCE && clip.events().stream().anyMatch(e->e.attack()!=null && e.attack().get("hit0_Radius").getAsDouble()>2 && accepts(e,phase));
            for(var e:clip.events()) {
                if(e.type()!=1 || e.attack()==null || !accepts(e,phase) || e.start()>=segment.duration()) continue;
                if(radialWaterfowl && e.attack().get("hit0_Radius").getAsDouble()<2)continue;
                // Overlapping native volumes with the same start describe one
                // contact. Distinct source windows remain separate contacts.
                String key=contactKeys.computeIfAbsent(e.start(),ignored->"source_"+segment.clip()+"_"+e.index());
                var hit=hit(c,id,ordinal++,key,phase);
                int begin=Math.max(from,(int)Math.floor((segment.start()+e.start())*rate));
                int finish=Math.min(to,(int)Math.ceil((segment.start()+e.end())*rate));
                for(int tick=begin;tick<finish;tick++) {
                    double lo=Math.max(e.start(),tick/rate-segment.start()),hi=Math.min(segment.duration(),Math.min(e.end(),(tick+1)/rate-segment.start()));
                    long loMicros=Math.round(lo*1_000_000),hiMicros=Math.round(hi*1_000_000);
                    if(hiMicros>loMicros)intents.add(new MaleniaActionPlan.ScheduledIntent(tick,new SourceHit(clip.id(),e.index(),loMicros,hiMicros,contactRange,hit)));
                }
            }
        }
        if(id==MaleniaActionId.GRAB_IMPALE) {
            var s=c.grabImpale();var grab=new Grab(range*s.range(),range*s.width(),hit(c,id,0,"grab",phase),
                    hit(c,id,1,"impale",phase),hit(c,id,2,"throw",phase),Math.max(1,(int)Math.ceil(65.0/30*rate)),Math.max(2,(int)Math.ceil(151.0/30*rate)),s.grabCreatures());
            for(int tick=(int)Math.floor(first*rate);tick<(int)Math.ceil(last*rate);tick++)intents.add(new MaleniaActionPlan.ScheduledIntent(tick,grab));
        }
        if(id==MaleniaActionId.SCARLET_AEONIA) {
            var s=c.scarletAeonia();var clip=bank.clip(chain.get(0));
            double flower=clip.events().stream().filter(e->e.type()==2 && e.fields().get("Behavior Judge ID").getAsInt()==292)
                    .mapToDouble(MaleniaSourceBank.Event::start).findFirst().orElseThrow();
            int bloom=(int)Math.floor(flower*rate);
            intents.add(new MaleniaActionPlan.ScheduledIntent(0,new LockPoint("aeonia_impact",true)));
            intents.add(new MaleniaActionPlan.ScheduledIntent(bloom,new HitCircle(range*s.radius(),Optional.of("aeonia_impact"),
                    new HitSpec("explosion",s.explosionDamage(),DamageChannel.SCARLET_ROT,s.explosionRotBuildup(),s.healProfile(),false,1))));
            intents.add(new MaleniaActionPlan.ScheduledIntent(bloom,new RotZone(range*s.radius(),Optional.of("aeonia_impact"),s.zoneDurationTicks(),s.zoneIntervalTicks(),
                    new HitSpec("rot_zone",s.zoneDamage(),DamageChannel.SCARLET_ROT,s.zoneRotBuildup(),s.healProfile(),false,Integer.MAX_VALUE))));
        }
        if(id==MaleniaActionId.SCARLET_PHANTOMS) {
            var clip=bank.clip(3037);int index=0;
            for(var e:clip.events()) if(e.type()==67 && e.fields().get("SpEffect ID").getAsInt()>=18451 && e.fields().get("SpEffect ID").getAsInt()<=18454) {
                int clone=index++;int pose=1003030+clone;var actor=bank.clip(pose);
                int launch=(int)Math.floor(e.start()*rate);
                intents.add(new MaleniaActionPlan.ScheduledIntent(launch,new LockPhantom(clone,4)));
                var starts=new java.util.HashSet<Double>();
                for(var contact:actor.events()) if(contact.type()==1 && contact.attack()!=null && starts.add(contact.start())) {
                    int begin=Math.min(total-1,(int)Math.floor((e.start()+contact.start())*rate));
                    int end=Math.min(total,(int)Math.ceil((e.start()+contact.end())*rate));
                    var strike=new PhantomStrike(clone,4,clone<2?PhantomAttackKind.SWEEP:PhantomAttackKind.THRUST,
                            contactRange*c.scarletPhantoms().phantomWidth(),hit(c,id,clone,"phantom_"+(clone+1)+"_"+contact.index(),phase));
                    for(int tick=begin;tick<end;tick++)intents.add(new MaleniaActionPlan.ScheduledIntent(tick,strike));
                }
            }
        }
        // Phantom strikes can precede the body's native contact. Do not compress
        // their active phase as though it were still the boss's preparation.
        windup=Math.min(windup,intents.stream().filter(s->s.intent() instanceof SourceHit || s.intent() instanceof Grab
                || s.intent() instanceof PhantomStrike || s.intent() instanceof HitCircle)
                .mapToInt(MaleniaActionPlan.ScheduledIntent::actionTick).min().orElse(windup));
        int adjusted=initialWindupTicks(id,windup,opening);
        var clock=new WindupClock(windup,adjusted);
        int saved=windup-adjusted;
        total-=saved;
        var timeline=ActionTimeline.ofStages(new ActionStage(adjusted,activeEnd-windup,total+saved-activeEnd));
        var scheduled=new ArrayList<MaleniaActionPlan.ScheduledIntent>();
        for(var segment:segments) {
            var clip=bank.clip(segment.clip());
            int from=(int)Math.floor(clock.gameTicks(segment.start()*rate));
            int to=id==MaleniaActionId.GRAB_IMPALE?total:
                    Math.min(total,(int)Math.ceil(clock.gameTicks((segment.start()+segment.duration())*rate)));
            for(int tick=from;tick<to;tick++) {
                double now=Math.max(0,Math.min(segment.duration(),clock.sourceTicks(tick)/rate-segment.start()));
                double next=Math.max(0,Math.min(segment.duration(),clock.sourceTicks(tick+1)/rate-segment.start()));
                scheduled.add(new MaleniaActionPlan.ScheduledIntent(tick,new SourceFrame(clip.id(),Math.round(now*1_000_000),
                        Math.round(next*1_000_000),travelRange,contactRange,turnSpeed(clip,now))));
            }
        }
        for(var event:intents)scheduled.add(new MaleniaActionPlan.ScheduledIntent(
                (int)Math.floor(clock.gameTicks(event.actionTick())),event.intent()));
        scheduled.addAll(com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.schedule(id,scheduled));
        scheduled.sort(Comparator.comparingInt(MaleniaActionPlan.ScheduledIntent::actionTick));
        boolean enabled=enabled(c,id);
        return new MaleniaSourceProgram(id,timeline,new MaleniaActionPlan(id,enabled,total,enabled?scheduled:List.of()),List.copyOf(segments),rate,miss,clock,opening);
    }
    private static int initialWindupTicks(MaleniaActionId id,int original,boolean opening) {
        if(opening || original==0)return original;
        // Native grab contact begins at frame39 /30fps: restore1.3 seconds
        // even though the following rush and paired action retain their speed.
        if(id==MaleniaActionId.GRAB_IMPALE)return 26;
        int current=Math.max(1,(int)Math.round(original*.5));
        return switch(id) {
            case WATERFOWL_DANCE, SCARLET_AEONIA, SCARLET_PHANTOMS,
                    FLYING_SLASH, SCARLET_PLUNGE, WINGED_SWEEP -> current;
            default -> Math.max(1,(int)Math.round(current*1.5));
        };
    }
    private static boolean accepts(MaleniaSourceBank.Event e,MaleniaPhase phase) {
        int state=e.stateInfo();return state!=312 && (state!=355 || phase==MaleniaPhase.PHASE_ONE) && (state!=356 || phase==MaleniaPhase.PHASE_TWO);
    }
    public static double turnSpeed(MaleniaSourceBank.Clip clip,double seconds) {
        // Later local windows override the long baseline window, including zero.
        // Taking the maximum discarded the native rush's no-turn interval.
        return clip.events().stream().filter(e->e.type()==224 && seconds+1e-7>=e.start()
                        && (e.end()<0 || seconds+1e-7<e.end()))
                .max(Comparator.comparingDouble(MaleniaSourceBank.Event::start)
                        .thenComparingInt(MaleniaSourceBank.Event::index))
                .map(e->e.fields().get("Turn Speed").getAsDouble()).orElse(0.0);
    }
    private static double dimensionRatio(MaleniaSkillConfigSnapshot c,MaleniaActionId id) {
        return switch(id) {
            case SINGLE_SLASH->c.singleSlash().range()/3.4;case DOUBLE_SLASH->c.doubleSlash().range()/3.5;
            case RAPID_SLASHES->c.rapidSlashes().range()/3.6;case RUNNING_SLASH->c.runningSlash().range()/9;
            case UPWARD_COMBO->c.upwardCombo().range()/3.5;case KICK->c.kick().range()/2.3;
            case THRUST->c.thrust().range()/10*c.thrust().width()/1.2;
            case RETREAT_SLASH->c.retreatSlash().range()/3.4;case WATERFOWL_DANCE->c.waterfowlDance().burstWidth()/3.5;
            case SCARLET_PLUNGE->c.scarletPlunge().range()/4;case FLYING_SLASH->c.flyingSlash().range()/11;
            case WINGED_SWEEP->c.wingedSweep().range()/4;default->1;
        };
    }
    private static int nominalTicks(MaleniaActionId id) {
        var stages=MaleniaSkillConfigSnapshot.defaultComponentStages(id);
        if(!stages.isEmpty())return stages.stream().mapToInt(ActionStage::totalTicks).sum();
        return switch(id) {case SINGLE_SLASH->27;case DOUBLE_SLASH->50;case RUNNING_SLASH->38;case UPWARD_COMBO->73;case KICK->31;case THRUST->50;case RETREAT_SLASH->32;case FLYING_SLASH->73;case WINGED_SWEEP->46;default->throw new IllegalArgumentException("Missing cadence "+id);};
    }
    private static boolean enabled(MaleniaSkillConfigSnapshot c,MaleniaActionId id) {
        return switch(id) {case SINGLE_SLASH->c.singleSlash().enabled();case DOUBLE_SLASH->c.doubleSlash().enabled();case RAPID_SLASHES->c.rapidSlashes().enabled();case RUNNING_SLASH->c.runningSlash().enabled();case UPWARD_COMBO->c.upwardCombo().enabled();case KICK->c.kick().enabled();case THRUST->c.thrust().enabled();case GRAB_IMPALE->c.grabImpale().enabled();case RETREAT_SLASH->c.retreatSlash().enabled();case WATERFOWL_DANCE->c.waterfowlDance().enabled();case SCARLET_AEONIA->c.scarletAeonia().enabled();case SCARLET_PLUNGE->c.scarletPlunge().enabled();case FLYING_SLASH->c.flyingSlash().enabled();case SCARLET_PHANTOMS->c.scarletPhantoms().enabled();case WINGED_SWEEP->c.wingedSweep().enabled();};
    }
    private static HitSpec hit(MaleniaSkillConfigSnapshot c,MaleniaActionId id,int ordinal,String key,MaleniaPhase phase) {
        DamageFormula damage;MaleniaSkillConfigSnapshot.HealProfile heal;double rot=phase==MaleniaPhase.PHASE_TWO?c.phaseTwoRot().ordinarySwordBuildup():0;
        switch(id) {
            case SINGLE_SLASH->{damage=c.singleSlash().damage();heal=c.singleSlash().healProfile();}
            case DOUBLE_SLASH->{damage=c.doubleSlash().damage().get(ordinal%c.doubleSlash().damage().size());heal=c.doubleSlash().healProfile();}
            case RAPID_SLASHES->{damage=ordinal<3?c.rapidSlashes().openingDamage():c.rapidSlashes().finisherDamage();heal=c.rapidSlashes().healProfile();}
            case RUNNING_SLASH->{damage=c.runningSlash().damage();heal=c.runningSlash().healProfile();}
            case UPWARD_COMBO->{damage=c.upwardCombo().damage().get(ordinal%2);heal=c.upwardCombo().healProfile();}
            case KICK->{damage=c.kick().damage();heal=c.kick().healProfile();}
            case THRUST->{damage=c.thrust().damage();heal=c.thrust().healProfile();}
            case GRAB_IMPALE->{damage=ordinal==0?c.grabImpale().grabDamage():ordinal==1?c.grabImpale().impaleDamage():c.grabImpale().throwDamage();heal=c.grabImpale().healProfile();}
            case RETREAT_SLASH->{damage=c.retreatSlash().damage();heal=c.retreatSlash().healProfile();}
            case WATERFOWL_DANCE->{damage=c.waterfowlDance().slashDamage();heal=c.waterfowlDance().healProfile();}
            case SCARLET_AEONIA->{damage=c.scarletAeonia().diveDamage();heal=c.scarletAeonia().healProfile();rot=c.scarletAeonia().diveRotBuildup();}
            case SCARLET_PLUNGE->{damage=ordinal==0?c.scarletPlunge().bladeDamage():c.scarletPlunge().burstDamage();heal=c.scarletPlunge().healProfile();rot=ordinal==0?c.scarletPlunge().bladeRotBuildup():c.scarletPlunge().burstRotBuildup();}
            case FLYING_SLASH->{damage=c.flyingSlash().damage().get(ordinal%2);heal=c.flyingSlash().healProfile();rot=phase==MaleniaPhase.PHASE_TWO?c.flyingSlash().rotBuildup().get(ordinal%2):0;}
            case SCARLET_PHANTOMS->{damage=key.startsWith("phantom")?c.scarletPhantoms().phantomDamage():c.scarletPhantoms().diveDamage();heal=c.scarletPhantoms().healProfile();rot=key.startsWith("phantom")?c.scarletPhantoms().phantomRotBuildup():c.scarletPhantoms().diveRotBuildup();}
            case WINGED_SWEEP->{damage=c.wingedSweep().damage();heal=c.wingedSweep().healProfile();rot=c.wingedSweep().rotBuildup();}
            default->throw new IllegalArgumentException("Missing source balance "+id);
        }
        return new HitSpec(key,damage,DamageChannel.PHYSICAL,rot,heal,id!=MaleniaActionId.GRAB_IMPALE,1);
    }
}
