import com.tonywww.elder_bosses.boss.malenia.action.MaleniaActionCatalog;
import com.tonywww.elder_bosses.boss.malenia.domain.*;
import com.tonywww.elder_bosses.boss.malenia.execution.MaleniaServerIntent;
import com.tonywww.elder_bosses.boss.malenia.source.*;
import com.tonywww.elder_bosses.boss.malenia.indicator.*;
import com.tonywww.elder_bosses.boss.malenia.runtime.MaleniaActionSnapshot;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import com.tonywww.elder_bosses.boss.malenia.config.MaleniaCombatConfigSnapshot;
import com.tonywww.elder_bosses.dialogue.DialogueEvent;
import com.tonywww.elder_bosses.dialogue.MaleniaDialogueController;
import java.nio.file.*;
import java.util.*;

/** Focused migration checks; no Minecraft world or user configuration is opened. */
public final class SourceMigrationCheck {
    private static int checks;
    private static void check(boolean value,String message) {checks++;if(!value)throw new AssertionError(message);}
    private static void dialogue() throws Exception {
        var config=MaleniaCombatConfigSnapshot.defaultDialogue();
        var controller=new MaleniaDialogueController(config);
        var participant=UUID.randomUUID();
        var audience=List.of(participant);
        var events=new ArrayList<DialogueEvent>();
        long clock=0;
        for(int tick=1;tick<=230;tick++) {
            controller.tick(MaleniaCombatState.INTRO,tick,150,++clock,audience).forEach(e->events.add(e.event()));
            if(tick==110) controller=MaleniaDialogueController.restore(config,controller.persistentState());
        }
        check(events.equals(List.of(DialogueEvent.INTRO_DREAM,DialogueEvent.INTRO_AWAIT,DialogueEvent.INTRO_BLADE)),
                "Selected intro lines 1,4,6 in order, including restore");
        check(controller.activeLine().isEmpty(),"Third pre-combat subtitle finishes before combat");
        events.clear();
        for(int tick=1;tick<=20;tick++)
            controller.tick(MaleniaCombatState.ARENA_CLEARING,tick,150,++clock,audience).forEach(e->events.add(e.event()));
        check(events.isEmpty(),"Final declaration waits until player combat, not arena cleanup");
        check(controller.tick(MaleniaCombatState.PHASE_1,1,150,++clock,audience).get(0).event()==DialogueEvent.INTRO_UNDEFEATED,
                "Intro line 7 appears after combat begins");
        check(controller.tick(MaleniaCombatState.PHASE_1,1,150,++clock,audience).isEmpty(),"No repeated declaration on return from stun");
        check(controller.recordPlayerDefeat(participant,MaleniaPhase.PHASE_ONE,clock),"First participant defeat accepted");
        check(!controller.recordPlayerDefeat(participant,MaleniaPhase.PHASE_ONE,clock),"Simultaneous kills are deduplicated");
        check(!controller.recordPlayerDefeat(UUID.randomUUID(),MaleniaPhase.PHASE_TWO,clock),"Unregistered player excluded");
        events.clear();
        for(int tick=1;tick<=150;tick++) {
            controller.tick(MaleniaCombatState.TRANSITION,tick,150,++clock,audience).forEach(e->events.add(e.event()));
            if(tick==70) controller=MaleniaDialogueController.restore(config,controller.persistentState());
        }
        check(events.equals(List.of(DialogueEvent.TRANSITION_RELEASE,DialogueEvent.TRANSITION_HORROR)),
                "Transition lines 2,3 replace earlier dialogue and survive restore");
        check(controller.tick(MaleniaCombatState.AEONIA_OPENING,1,150,++clock,audience).get(0).event()==DialogueEvent.TRANSITION_ROT,
                "Transition line 4 accompanies the opening attack");
        check(controller.tick(MaleniaCombatState.PHASE_2,1,150,++clock,audience).isEmpty(),"Rot declaration not repeated after opening");
        check(controller.recordPlayerDefeat(participant,MaleniaPhase.PHASE_TWO,clock),"Phase two kill line accepted");
        events.clear();
        for(int tick=1;tick<=controller.defeatEndTick();tick++) {
            controller.tick(MaleniaCombatState.DEFEATED,tick,150,++clock,audience).forEach(e->events.add(e.event()));
            if(tick==50) controller=MaleniaDialogueController.restore(config,controller.persistentState());
        }
        check(events.equals(List.of(DialogueEvent.DEFEATED)),"Only selected death clauses 1,2, with no replay after restore");
        check(controller.defeatEndTick()==160 && controller.activeLine().isEmpty(),"Condensed death subtitle fits original death timing");
        for (var state : List.of(MaleniaCombatState.DEFEATED, MaleniaCombatState.DORMANT, MaleniaCombatState.PHASE_2)) {
            for (var line : Arrays.asList(null, DialogueEvent.DEFEATED)) {
                var packet = new com.tonywww.elder_bosses.network.MaleniaCombatSnapshotPacket(
                        1, MaleniaPhase.PHASE_TWO, state, 100, null, -1, -1, 0, 0, 1, -1,
                        0, 100, 20, 100, 0, false, line, line == null ? 0 : 128, 70);
                boolean eligible = com.tonywww.elder_bosses.client.state.ClientBossStateStore.isHudEligible(packet);
                check(eligible == (state == MaleniaCombatState.PHASE_2 || state == MaleniaCombatState.DEFEATED && line != null),
                        "Client discarded death dialogue or retained an empty death HUD");
                if (state == MaleniaCombatState.DEFEATED && line != null) {
                    var hud = com.tonywww.elder_bosses.client.state.ClientBossStateStore.Snapshot.from(packet);
                    check(hud.staggerCapacity() == 0 && hud.dialogueTextKey().equals(line.languageKey()),
                            "Death HUD must retain subtitles without the stagger meter");
                    check(com.tonywww.elder_bosses.client.hud.ElderBossesHudModel.Subtitle.visible(
                            hud.dialogueSpeakerKey(), hud.dialogueTextKey(), 10, hud.subtitleDurationTicks()).visible(),
                            "Death subtitle disappeared during its display interval");
                }
            }
        }
        var noQueue=new MaleniaCombatConfigSnapshot.Dialogue(true,0,70,12,0,0,0);
        controller=new MaleniaDialogueController(noQueue);
        events.clear();
        for(int tick=1;tick<=1+3*noQueue.subtitleDurationTicks();tick++)
            controller.tick(MaleniaCombatState.INTRO,tick,150,++clock,audience).forEach(e->events.add(e.event()));
        check(events.equals(List.of(DialogueEvent.INTRO_DREAM,DialogueEvent.INTRO_AWAIT,DialogueEvent.INTRO_BLADE)),
                "Zero trigger tick and disabled optional queue retain all pre-combat lines");
        events.clear();
        for(int tick=1;tick<=150;tick++)
            controller.tick(MaleniaCombatState.TRANSITION,tick,150,++clock,audience).forEach(e->events.add(e.event()));
        check(events.size()==2,"Transition lines do not consume optional kill-line queue");
        check(controller.tick(MaleniaCombatState.PHASE_2,1,150,++clock,audience).get(0).event()==DialogueEvent.TRANSITION_ROT,
                "Phase two declaration works when opening bloom is disabled");
        controller.configure(new MaleniaCombatConfigSnapshot.Dialogue(false,0,70,12,20,42,28));
        check(controller.tick(MaleniaCombatState.PHASE_2,2,150,++clock,audience).isEmpty()
                && controller.activeLine().isEmpty() && controller.defeatEndTick()==160,
                "Disabled subtitles clear display and do not delay either intro or death");
        for(String locale:List.of("zh_cn","en_us")) {
            var lang=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/lang",locale+".json"))).getAsJsonObject();
            for(var event:DialogueEvent.values())
                check(lang.has(event.languageKey())&&!lang.get(event.languageKey()).getAsString().isBlank(),"Missing dialogue translation "+locale+" "+event);
            check(!lang.has("dialogue.elder_bosses.malenia.defeated_brother")
                    && !lang.has("dialogue.elder_bosses.malenia.defeated_apology")
                    && !lang.has("dialogue.elder_bosses.malenia.intro_warning"),"Discarded subtitle entries removed");
        }
        transitionDialogue();
        combatNarration();
        System.out.println("Malenia selected dialogue checks passed: "+checks+"; no world or user config opened.");
    }

    private static void combatNarration() {
        for(int duration:new int[]{70,1000}) {
            var config=new MaleniaCombatConfigSnapshot.Dialogue(true,0,duration,12,20,42,28);
            var controller=new MaleniaDialogueController(config);var events=new ArrayList<DialogueEvent>();
            var audience=List.of(UUID.randomUUID());
            for(int tick=1;tick<=20+4*duration;tick++) {
                var state=tick<=MaleniaTimings.INTRO_TICKS?MaleniaCombatState.INTRO:
                        tick<=MaleniaTimings.INTRO_TICKS+20?MaleniaCombatState.ARENA_CLEARING:MaleniaCombatState.PHASE_1;
                int stateTick=state==MaleniaCombatState.INTRO?tick:state==MaleniaCombatState.ARENA_CLEARING?
                        tick-MaleniaTimings.INTRO_TICKS:tick-MaleniaTimings.INTRO_TICKS-20;
                controller.tick(state,stateTick,150,tick,audience).forEach(e->events.add(e.event()));
                if(tick==110) controller=MaleniaDialogueController.restore(config,controller.persistentState());
                if(tick==101)check(controller.activeLine().isPresent(),"Narration stopped when the boss became damageable");
            }
            check(events.equals(List.of(DialogueEvent.INTRO_DREAM,DialogueEvent.INTRO_AWAIT,
                    DialogueEvent.INTRO_BLADE,DialogueEvent.INTRO_UNDEFEATED)),"Native80-tick opening lost later clauses during combat");
            check(controller.activeLine().isEmpty(),"Completed combat narration did not expire");
        }
    }

    private static void transitionDialogue() {
        var config=MaleniaCombatConfigSnapshot.defaultDialogue();
        var controller=new MaleniaDialogueController(config);var events=new ArrayList<DialogueEvent>();
        var times=new ArrayList<Long>();
        for(int tick=1;tick<=150;tick++) {
            for(var emission:controller.tick(MaleniaCombatState.TRANSITION,tick,150,tick,List.of())) {
                events.add(emission.event());times.add(emission.startGameTick());
                check(emission.participantIds().isEmpty(),"Empty combat roster fixture changed");
                var packet=new com.tonywww.elder_bosses.network.MaleniaCombatSnapshotPacket(
                        1,MaleniaPhase.PHASE_ONE,MaleniaCombatState.TRANSITION,0,null,-1,-1,0,0,1,-1,
                        0,100,0,100,0,false,emission.event(),tick,70);
                var outbound=com.tonywww.elder_bosses.boss.malenia.sync.MaleniaSyncSnapshotFactory.forRecipient(packet,false);
                check(outbound.equals(packet),"Tracking viewer lost transition subtitle outside the combat roster");
                check(com.tonywww.elder_bosses.client.state.ClientBossStateStore.isHudEligible(outbound),"Client discarded transition HUD at zero phase health");
                var hud=com.tonywww.elder_bosses.client.state.ClientBossStateStore.Snapshot.from(outbound);
                check(com.tonywww.elder_bosses.client.hud.ElderBossesHudModel.Subtitle.visible(
                        hud.dialogueSpeakerKey(),hud.dialogueTextKey(),0,hud.subtitleDurationTicks()).visible(),"Transition subtitle was hidden");
            }
        }
        check(events.equals(List.of(DialogueEvent.TRANSITION_RELEASE,DialogueEvent.TRANSITION_HORROR))
                && times.equals(List.of(42L,96L)),"Default transition timing changed");
        check(controller.activeLine().orElseThrow().event()==DialogueEvent.TRANSITION_HORROR,"Subtitle remains visible at native transition end");
        check(controller.tick(MaleniaCombatState.AEONIA_OPENING,1,150,151,List.of()).get(0).event()==DialogueEvent.TRANSITION_ROT,
                "Final transition line did not follow combat resume");

        controller=new MaleniaDialogueController(config);
        check(controller.tick(MaleniaCombatState.TRANSITION,100,150,1000,List.of()).get(0).event()==DialogueEvent.TRANSITION_RELEASE,
                "Late transition update lost its first clause");
        controller=MaleniaDialogueController.restore(config,controller.persistentState());
        check(controller.tick(MaleniaCombatState.PHASE_2,1,150,1050,List.of()).isEmpty(),"Combat resumed before the next caption was due");
        check(controller.tick(MaleniaCombatState.PHASE_2,51,150,1100,List.of()).get(0).event()==DialogueEvent.TRANSITION_HORROR,
                "Restored second clause required an exact tick");
        check(controller.tick(MaleniaCombatState.PHASE_2,104,150,1153,List.of()).isEmpty(),"Late second clause got no reading interval");
        controller=MaleniaDialogueController.restore(config,controller.persistentState());
        check(controller.tick(MaleniaCombatState.PHASE_2,105,150,1154,List.of()).get(0).event()==DialogueEvent.TRANSITION_ROT,
                "Combat resume missed its first tick and lost the final clause");
        check(controller.tick(MaleniaCombatState.PHASE_2,3,150,1156,List.of()).isEmpty(),"Final clause repeated");

        var deathPacket=new com.tonywww.elder_bosses.network.MaleniaCombatSnapshotPacket(
                1,MaleniaPhase.PHASE_TWO,MaleniaCombatState.DEFEATED,0,null,-1,-1,0,0,1,-1,
                0,100,0,100,0,false,DialogueEvent.DEFEATED,10,70);
        var masked=com.tonywww.elder_bosses.boss.malenia.sync.MaleniaSyncSnapshotFactory.forRecipient(deathPacket,false);
        check(masked.dialogueEvent()==null && masked.dialogueStartTick()==0,"Unrelated dialogue audience changed");
        check(com.tonywww.elder_bosses.boss.malenia.sync.MaleniaSyncSnapshotFactory.forRecipient(deathPacket,true).equals(deathPacket),
                "Participant lost existing death dialogue");
        controller=new MaleniaDialogueController(config);
        controller.tick(MaleniaCombatState.TRANSITION,42,150,100,List.of());
        controller.configure(new MaleniaCombatConfigSnapshot.Dialogue(false,0,70,12,20,42,28));
        controller.tick(MaleniaCombatState.TRANSITION,43,150,101,List.of());
        check(controller.activeLine().isEmpty(),"Disabled dialogue kept a caption active");
        controller.configure(config);
        check(controller.tick(MaleniaCombatState.TRANSITION,44,150,102,List.of()).get(0).event()==DialogueEvent.TRANSITION_HORROR,
                "Re-enabled dialogue stranded the transition after clearing its schedule");
        check(controller.tick(MaleniaCombatState.DEFEATED,28,150,200,List.of()).get(0).event()==DialogueEvent.DEFEATED,
                "Death failed to cancel pending transition dialogue");
        check(controller.persistentState().scheduledEvents().isEmpty(),"Death retained transition callbacks");
    }
    public static void main(String[] args) throws Exception {
        if(args.length>0 && args[0].equals("--arena-height")) {
            arenaHeight();
            System.out.println("Malenia48-block height /31-block radius / targeting bounds / save checks passed: "+checks+"; no world or user config opened.");return;
        }
        if(args.length>0 && args[0].equals("--dialogue")) {
            dialogue();return;
        }
        if(args.length>0 && args[0].equals("--hit-targets")) {
            hitTargets();return;
        }
        if(args.length>0 && args[0].equals("--rush-stops")) {
            rushStops();return;
        }
        if(args.length>0 && args[0].equals("--cruise")) {
            var target=new net.minecraft.world.phys.Vec3(0,64,0);
            for(double distance:new double[]{0,1,3,5.6,6.5,12,24}) {
                var actor=target.add(distance,0,0);
                for(boolean clockwise:new boolean[]{false,true}) {
                    var destination=MaleniaSpatial.cruiseDestination(actor,target,5.6,1.8,clockwise);
                    check(destination.distanceTo(actor)>.01,"Every combat gap has a movement destination");
                    if(distance>7.1) check(destination.distanceTo(target)<distance,"Distant targets trigger approach");
                    else {
                        check(Math.abs(destination.distanceTo(target)-Math.max(1.8,Math.min(5.6,distance)))<1e-8,"Circling maintains melee spacing");
                        check(Math.abs(destination.z-target.z)>.1,"Close targets trigger lateral movement");
                    }
                    var elevated=MaleniaSpatial.cruiseDestination(actor,target.add(0,12,0),5.6,1.8,clockwise);
                    check(elevated.x==destination.x && elevated.z==destination.z,"Height difference does not alter horizontal pursuit");
                }
            }
            System.out.println("Malenia between-action movement checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--movement-control")) {
            movementControl();
            return;
        }
        var spec=ElderBossesCommonConfig.SPEC;
        var memory=com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        spec.correct(memory);
        spec.getClass().getMethod("setConfig",com.electronwill.nightconfig.core.CommentedConfig.class).invoke(spec,memory);
        var config=ElderBossesCommonConfig.VALUES.maleniaSkillSnapshot();
        if(args.length>0 && args[0].equals("--windup")) {
            windupTiming(config);return;
        }
        if(args.length>0 && args[0].equals("--aerial-lock")) {
            aerialLock(config);return;
        }
        if(args.length>0 && args[0].equals("--audio")) {
            var catalog=new MaleniaActionCatalog(config);var bank=MaleniaSourceBank.instance();
            var registry=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/sounds.json"))).getAsJsonObject();
            check(!registry.has("malenia.instant_guard_cue"),"Removed parry warning still registered in sounds.json");
            for(var sound:com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionSoundPlan.Sound.values()) {
                check(registry.has(sound.eventId()),"Missing skill sound "+sound);
                var file=registry.getAsJsonObject(sound.eventId()).getAsJsonArray("sounds").get(0).getAsJsonObject().get("name").getAsString().split(":")[1];
                check(Files.isRegularFile(Path.of("src/main/resources/assets/elder_bosses/sounds",file+".ogg")),"Missing skill audio file");
            }
            for(var id:MaleniaActionId.values())for(var phase:catalog.get(id).availablePhases())
                for(int variant=0;variant<bank.chains(id.serializedName()).size();variant++) {
                    var program=MaleniaSourceProgram.create(config,id,phase,variant,catalog.configuredTimeline(id));
                    var events=program.plan().intents().stream().filter(e->e.intent() instanceof MaleniaServerIntent.PlaySound).toList();
                    check(!events.isEmpty(),"Silent skill "+id);
                    var unique=new HashSet<String>();
                    for(var event:events) {
                        var sound=(MaleniaServerIntent.PlaySound)event.intent();
                        check(event.actionTick()>=0 && event.actionTick()<program.plan().totalTicks(),"Sound outside skill lifetime");
                        check(unique.add(event.actionTick()+":"+sound.sound()+":"+sound.pointId()),"Duplicate skill cue");
                    }
                    check(events.size()<40,"Per-tick sound flooding "+id);
                }
            System.out.println("Malenia skill audio schedules/resources passed: "+checks);return;
        }
        if(args.length>0 && args[0].equals("--opening-sweep")) {
            openingSweep(memory);
            return;
        }
        if(args.length>0 && args[0].equals("--snapshot-balance")) {
            var catalog=new MaleniaActionCatalog(config);var bank=MaleniaSourceBank.instance();
            var rows=new ArrayList<Map<String,Object>>();
            for(var id:MaleniaActionId.values())for(var phase:catalog.get(id).availablePhases())
                for(int variant=0;variant<bank.chains(id.serializedName()).size();variant++) {
                    var row=new LinkedHashMap<String,Object>();row.put("id",id.name());row.put("phase",phase.name());row.put("variant",variant);row.put("opening",false);
                    row.put("program",MaleniaSourceProgram.create(config,id,phase,variant,catalog.configuredTimeline(id)));rows.add(row);
                }
            rows.add(Map.of("id","SCARLET_AEONIA","phase","PHASE_TWO","variant",0,"opening",true,
                    "program",MaleniaSourceProgram.create(config,MaleniaActionId.SCARLET_AEONIA,MaleniaPhase.PHASE_TWO,0,catalog.configuredTimeline(MaleniaActionId.SCARLET_AEONIA),true)));
            Files.writeString(Path.of(args[1]),new com.google.gson.GsonBuilder().serializeSpecialFloatingPointValues().create().toJson(rows));
            System.out.println("Saved current balance programs: "+rows.size());return;
        }

        if(args.length>0 && args[0].equals("--ai-pressure")) {
            aiPressure(config);
            return;
        }
        if(args.length>0 && args[0].equals("--defense-contact-death")) {
            defenseContactDeath(config);
            return;
        }
        if(args.length>0 && args[0].equals("--transition")) {
            kneelingTransition();
            return;
        }
        if(args.length>0 && args[0].equals("--aeonia")) {
            aeoniaLanding(config);
            return;
        }
        if(args.length>0 && args[0].equals("--spatial")) {
            spatial(config);
            return;
        }
        if(args.length>0 && args[0].equals("--waterfowl")) {
            waterfowlMovement(config);
            System.out.println("Waterfowl preparation, extended approaches and lock checks passed: "+checks+"; no world launched.");
            return;
        }
        if(args.length>0 && args[0].equals("--combat-movement")) {
            combatMovement(config);
            return;
        }
        for(String phase:List.of("malenia","malenia_phase_two")) {
            var raw=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/geo/malenia/"+phase+".geo.json")))
                    .getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonObject("description");
            var atlas=javax.imageio.ImageIO.read(Path.of("src/main/resources/assets/elder_bosses/textures/entity/malenia/"+phase+".png").toFile());
            check(raw.get("texture_width").getAsInt()==atlas.getWidth() && raw.get("texture_height").getAsInt()==atlas.getHeight(),"Texture atlas dimensions changed during rig binding");
        }
        check(config.scarletPhantoms().phantomCount()==4,"Native phantom count");
        var catalog=new MaleniaActionCatalog(config);var bank=MaleniaSourceBank.instance();
        check(bank.pose(3000)==bank.pose(1003000),"Imported HKX unnecessarily duplicated");
        var context=new MaleniaIndicatorGenerator.Context(7,new IndicatorPoint(0,0,0),
                new MaleniaIndicatorGenerator.Direction(0,1),Optional.empty(),
                Map.of("aeonia_impact",new IndicatorPoint(4,0,0)),Optional.of(new IndicatorPoint(4,0,0)),Map.of(),Map.of());
        int programs=0;
        for(var id:MaleniaActionId.values())for(var phase:catalog.get(id).availablePhases())
            for(int variant=0;variant<bank.chains(id.serializedName()).size();variant++) {
                var program=MaleniaSourceProgram.create(config,id,phase,variant,catalog.configuredTimeline(id));programs++;
                check(Math.abs(program.ticksPerSecond()-20/MaleniaSourceApproach.playbackSpeed(id))<1e-8,"Default cadence changed: "+id+" / "+program.ticksPerSecond());
                check(program.timeline().totalTicks()==program.plan().totalTicks(),"Controller/event length mismatch");
                var previous=new HashMap<Integer,Long>();
                for(var scheduled:program.plan().intents()) {
                    var command=scheduled.intent();
                    if(command instanceof MaleniaServerIntent.SourceFrame frame) {
                        check(frame.toMicros()>=frame.fromMicros(),"Negative source time step");
                        check(frame.toMicros()<=Math.ceil(bank.clip(frame.clip()).duration()*1_000_000)+1,"Pose overrun: "+id+" / "+frame+" / duration="+bank.clip(frame.clip()).duration());
                        if(previous.containsKey(frame.clip()))check(frame.fromMicros()==previous.get(frame.clip()),"Skipped source movement at combo boundary");
                        previous.put(frame.clip(),frame.toMicros());
                    }
                    if(command instanceof MaleniaServerIntent.SourceHit hit) {
                        var e=bank.clip(hit.clip()).events().stream().filter(event->event.index()==hit.eventIndex()).findFirst().orElseThrow();
                        check(hit.toMicros()>hit.fromMicros(),"Empty source hit interval");
                        check(hit.fromMicros()+1>=Math.floor(e.start()*1_000_000) && hit.toMicros()<=Math.ceil(e.end()*1_000_000)+1,"Contact outside native TAE window");
                        var pose=bank.pose(hit.clip());var sampled=pose.sampleJoint(hit.toMicros(),129);
                        var attack=e.attack();
                        for(int i=0;i<16;i++) if(attack.has("hit"+i+"_Radius") && attack.get("hit"+i+"_Radius").getAsDouble()>0)
                            for(String end:List.of("DmyPoly1","DmyPoly2")) {
                                int dummy=attack.get("hit"+i+"_"+end).getAsInt();if(dummy<0)continue;
                                var anchor=bank.anchor(dummy);var point=sampled.bindPoint(anchor.bone(),anchor.point());
                                check(Double.isFinite(point.x()+point.y()+point.z()),"Invalid native attachment");
                            }
                        var snapshot=new MaleniaActionSnapshot(id,1,0,variant,Optional.empty(),scheduled.actionTick(),program.timeline().windowAt(scheduled.actionTick()));
                        check(!MaleniaIndicatorGenerator.generate(program.plan(),snapshot,config,context).current().isEmpty(),"Missing source contact warning: "+id);
                    }
                }
                var sample=program.sample(program.plan().totalTicks()-1);
                check(sample.seconds()<=bank.clip(sample.clip()).duration()+1e-5,"Presentation clock overrun");
                if(id==MaleniaActionId.WATERFOWL_DANCE)check(program.segments().get(0).clip()==(phase==MaleniaPhase.PHASE_TWO?3038:3010),"Wrong waterfowl phase");
                if(id==MaleniaActionId.FLYING_SLASH && phase==MaleniaPhase.PHASE_ONE)check(program.segments().get(0).clip()==3017,"Native phase-one aerial slash lost");
            }
        int baked=0;
        for(var path:Files.newDirectoryStream(Path.of("src/main/resources/assets/elder_bosses/animations/malenia/source"),"*.animation.json")) {
            var json=com.google.gson.JsonParser.parseString(Files.readString(path)).getAsJsonObject().getAsJsonObject("animations");
            var animations=software.bernie.geckolib.util.JsonUtil.GEO_GSON.fromJson(json,software.bernie.geckolib.loading.object.BakedAnimations.class);
            check(animations!=null,"GeckoLib rejected "+path);baked++;
        }
        System.out.println("Source migration checks passed: "+checks+"; programs="+programs+"; GeckoLib banks="+baked+"; no world launched.");
    }

    private static void windupTiming(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot skills) {
        var aerial=EnumSet.of(MaleniaActionId.WATERFOWL_DANCE,MaleniaActionId.SCARLET_AEONIA,
                MaleniaActionId.SCARLET_PHANTOMS,MaleniaActionId.FLYING_SLASH,
                MaleniaActionId.SCARLET_PLUNGE,MaleniaActionId.WINGED_SWEEP);
        var catalog=new MaleniaActionCatalog(skills);var bank=MaleniaSourceBank.instance();int programs=0;
        for(var id:MaleniaActionId.values())for(var phase:catalog.get(id).availablePhases())
            for(int variant=0;variant<bank.chains(id.serializedName()).size();variant++) {
                var program=MaleniaSourceProgram.create(skills,id,phase,variant,catalog.configuredTimeline(id));programs++;
                int original=program.clock().originalTicks();
                int previous=original==0?0:Math.max(1,(int)Math.round(original*.5));
                int expected=id==MaleniaActionId.GRAB_IMPALE?26:aerial.contains(id)?previous:(int)Math.round(previous*1.5);
                check(program.timeline().activeStartTick(0)==expected,"Incorrect windup: "+id+" / "+phase+" / "+variant);
                check(program.plan().totalTicks()==program.timeline().totalTicks(),"Plan and controller clocks disagree");
                int first=program.plan().intents().stream().filter(s->s.intent() instanceof MaleniaServerIntent.SourceHit
                                || s.intent() instanceof MaleniaServerIntent.Grab || s.intent() instanceof MaleniaServerIntent.PhantomStrike
                                || s.intent() instanceof MaleniaServerIntent.HitCircle)
                        .mapToInt(s->s.actionTick()).min().orElseThrow();
                // Some aerial clips have unused/non-damaging native contacts
                // before the retained radial hit; they must not hit too early.
                check(first>=expected,"Damage precedes the preparation boundary: "+id);
                for(double source:new double[]{0,original*.5,original,original+1,original+10})
                    check(Math.abs(program.clock().sourceTicks(program.clock().gameTicks(source))-source)<1e-8,"Windup clock round-trip");
                check(Math.abs(program.clock().gameTicks(original+10)-program.clock().gameTicks(original)-10)<1e-8,
                        "Windup change altered active/recovery playback speed: "+id);
                var frames=program.plan().intents().stream().filter(s->s.intent() instanceof MaleniaServerIntent.SourceFrame).toList();
                for(int index:new int[]{0,frames.size()/2,frames.size()-1}) {
                    var scheduled=frames.get(index);var frame=(MaleniaServerIntent.SourceFrame)scheduled.intent();
                    var sample=program.sample(scheduled.actionTick());
                    if(sample.clip()==frame.clip())check(Math.abs(sample.seconds()-frame.toMicros()/1_000_000.0)<1e-6,
                            "Retimed render and movement clocks diverged: "+id);
                }
                if(id==MaleniaActionId.GRAB_IMPALE)check(first/20.0==39.0/30,"Grab did not restore the native39-frame preparation");
            }
        var opening=MaleniaSourceProgram.create(skills,MaleniaActionId.SCARLET_AEONIA,MaleniaPhase.PHASE_TWO,0,
                catalog.configuredTimeline(MaleniaActionId.SCARLET_AEONIA),true);
        check(opening.clock().adjustedTicks()==opening.clock().originalTicks(),"Transition bloom windup changed");
        System.out.println("Ground preparation150% / native grab1.3s / unchanged aerial clocks passed: "+checks+"; programs="+programs+"; no world or user config opened.");
    }

    private static void aiPressure(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot skills) throws Exception {
        var policy=ElderBossesCommonConfig.VALUES.maleniaCombatSnapshot().selector();
        check(policy.phaseOneIdleMinTicks()==20 && policy.phaseOneIdleMaxTicks()==40,"Phase-one rest defaults:1-2 seconds");
        check(policy.phaseTwoIdleMinTicks()==15 && policy.phaseTwoIdleMaxTicks()==30,"Phase-two rest defaults:0.75-1.5 seconds");
        check(policy.meleeDistance()==6 && policy.gapCloseWeightMultiplier()==3,"Melee priority defaults");
        for(long seed=0;seed<30;seed++) {
            var burst=new com.tonywww.elder_bosses.boss.malenia.controller.MaleniaBurstCadence();burst.start(seed);
            int count=burst.remaining();check(count>=4 && count<=6,"Burst did not gain two skills");
            for(int i=0;i<count;i++) {
                burst.start(seed+1);check(burst.remaining()==count-i,"Starting a skill reset its burst");
                check(burst.complete()==(i==count-1),"Unexpected rest between burst links");
            }
            burst.start(seed);burst.reset();check(burst.remaining()==0,"Cancelled burst retained links");
        }
        var selector=new com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector(skills,policy);
        var contextClass=com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector.Context.class;
        var weight=selector.getClass().getDeclaredMethod("adjustedWeight",MaleniaActionId.class,contextClass);weight.setAccessible(true);
        var range=selector.getClass().getDeclaredMethod("isWithinActionRange",MaleniaActionId.class,contextClass);range.setAccessible(true);
        var eligible=EnumSet.allOf(MaleniaActionId.class);
        var close=new com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector.Context(MaleniaPhase.PHASE_TWO,6,1,false,0,0,0,true,eligible,1,64);
        var distant=new com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector.Context(MaleniaPhase.PHASE_TWO,6.01,1,false,0,0,0,true,eligible,1,64);
        for(var id:MaleniaActionId.values()) {
            double near=(Double)weight.invoke(selector,id,close),far=(Double)weight.invoke(selector,id,distant);
            check(Math.abs(far/near-(MaleniaSourceApproach.isGapCloser(id)?3:1))<1e-8,"Incorrect closing priority: "+id);
        }
        var firstPhase=new com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector.Context(MaleniaPhase.PHASE_ONE,9.0,1,false,0,0,0,true,eligible,1,64);
        var secondPhase=new com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector.Context(MaleniaPhase.PHASE_TWO,9.0,1,false,0,0,0,true,eligible,1,64);
        check(!(Boolean)range.invoke(selector,MaleniaActionId.SINGLE_SLASH,firstPhase)
                && (Boolean)range.invoke(selector,MaleniaActionId.SINGLE_SLASH,secondPhase),"Selection ignored phase-two sword reach");
        var catalog=new MaleniaActionCatalog(skills);var bank=MaleniaSourceBank.instance();
        for(var id:MaleniaActionId.values())for(var phase:catalog.get(id).availablePhases())
            for(int variant=0;variant<bank.chains(id.serializedName()).size();variant++) {
                var program=MaleniaSourceProgram.create(skills,id,phase,variant,catalog.configuredTimeline(id));
                check(Math.abs(program.ticksPerSecond()-20/MaleniaSourceApproach.playbackSpeed(id))<1e-8,"Movement speed: "+id);
                var frames=program.plan().intents().stream().filter(s->s.intent() instanceof MaleniaServerIntent.SourceFrame).toList();
                double travel=((MaleniaServerIntent.SourceFrame)frames.get(0).intent()).rangeMultiplier();
                var previous=new HashMap<Integer,Long>();
                for(var scheduled:program.plan().intents()) {
                    if(scheduled.intent() instanceof MaleniaServerIntent.SourceFrame frame) {
                        check(frame.rangeMultiplier()==travel,"Phase changed actor travel");
                        var visible=program.sample(scheduled.actionTick());
                        if(visible.clip()==frame.clip())check(Math.abs(visible.seconds()-frame.toMicros()/1_000_000.0)<1e-6,
                                "Windup compression separated the rendered pose from server movement");
                        if(previous.containsKey(frame.clip()))check(previous.get(frame.clip())==frame.fromMicros(),"Faster movement skipped source path");
                        previous.put(frame.clip(),frame.toMicros());
                        check(frame.toMicros()>=frame.fromMicros(),"Movement reversed its clock");
                    } else if(scheduled.intent() instanceof MaleniaServerIntent.SourceHit hit) {
                        check(Math.abs(hit.rangeMultiplier()/travel-MaleniaSpatial.slashRangeMultiplier(id,phase)*MaleniaSpatial.SKILL_RANGE/MaleniaSourceApproach.travelMultiplier(id))<1e-8,"Wrong phase contact range: "+id);
                        var event=bank.clip(hit.clip()).events().stream().filter(e->e.index()==hit.eventIndex()).findFirst().orElseThrow();
                        check(hit.fromMicros()+1>=event.start()*1_000_000 && hit.toMicros()<=event.end()*1_000_000+1,"Accelerated hit left its pose window");
                        check(hit.toMicros()>hit.fromMicros(),"Accelerated hit became empty");
                        check(frames.stream().anyMatch(f->f.actionTick()==scheduled.actionTick()
                                && ((MaleniaServerIntent.SourceFrame)f.intent()).clip()==hit.clip()),"Hit lost its simultaneous movement");
                    }
                }
                for(var segment:program.segments())check(Math.abs(previous.get(segment.clip())-segment.duration()*1_000_000)<1.1,"Faster skill lost its final path sample");
            }
        System.out.println("AI burst, melee priority, shared accelerated clock and phase-two reach checks passed: "+checks+"; no world or player config opened.");
    }

    private static void openingSweep(com.electronwill.nightconfig.core.CommentedConfig memory) throws Exception {
        check(com.tonywww.elder_bosses.boss.malenia.server.MaleniaOpeningSweep.DURATION_TICKS==20,"Opening sweep exceeds one second");
        for(int population:new int[]{0,1,2,18,19,20,41,256,10000}) {
            int consumed=0;var seen=new BitSet();
            for(int tick=1;tick<20;tick++) {
                int due=com.tonywww.elder_bosses.boss.malenia.server.MaleniaOpeningSweep.dueCount(population,tick);
                check(due>=consumed && due<=population,"Invalid sweep batch");
                while(consumed<due) {check(!seen.get(consumed),"Duplicate sweep victim");seen.set(consumed++);}
            }
            check(consumed==population,"Sweep missed victims before its return tick");
            check(com.tonywww.elder_bosses.boss.malenia.server.MaleniaOpeningSweep.dueCount(population,20)==population,"Return tick repeated a victim");
        }
        check(MaleniaStateTransitions.allows(MaleniaCombatState.INTRO,MaleniaCombatState.ARENA_CLEARING),"Intro skips clearing");
        check(!MaleniaStateTransitions.allows(MaleniaCombatState.INTRO,MaleniaCombatState.PHASE_1),"Intro can bypass clearing");
        check(MaleniaStateTransitions.allows(MaleniaCombatState.ARENA_CLEARING,MaleniaCombatState.PHASE_1),"Clearing cannot finish");
        check(MaleniaCombatState.fromId(8)==MaleniaCombatState.ARENA_CLEARING,"Clearing network state is not recognized");
        var allows=com.tonywww.elder_bosses.boss.malenia.controller.MaleniaCombatController.class.getDeclaredMethod("allowsActiveAction",MaleniaCombatState.class);
        allows.setAccessible(true);
        check(!(Boolean)allows.invoke(null,MaleniaCombatState.ARENA_CLEARING),"Normal skills can interrupt the opening sweep");

        var formula=ElderBossesCommonConfig.VALUES.maleniaOpeningSweepDamage();
        check(formula.flat()==20 && formula.attackRatio()==4 && formula.evaluate(10)==60,"Wrong opening damage default");
        memory.set("malenia.opening_sweep.damage.flat",12.0);
        memory.set("malenia.opening_sweep.damage.attack_ratio",2.0);
        ElderBossesCommonConfig.SPEC.afterReload();
        check(ElderBossesCommonConfig.VALUES.maleniaOpeningSweepDamage().evaluate(10)==32,"Live opening damage config ignored");
        for(String locale:List.of("zh_cn","en_us")) {
            var lang=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/lang/"+locale+".json"))).getAsJsonObject();
            for(String field:List.of("flat","attack_ratio")) {
                String key="config.elder_bosses.malenia.opening_sweep.damage."+field;
                check(lang.has(key) && lang.has(key+".tooltip"),"Missing sweep configuration translation");
            }
        }

        var saved=new net.minecraft.nbt.CompoundTag();
        saved.putDouble("X",5.5);saved.putDouble("Y",79);saved.putDouble("Z",8.5);saved.putFloat("Yaw",73);
        saved.putBoolean("NoGravity",false);
        saved.putDouble("MinX",-26);saved.putDouble("MinY",70);saved.putDouble("MinZ",-26);
        saved.putDouble("MaxX",26);saved.putDouble("MaxY",102);saved.putDouble("MaxZ",26);
        saved.putInt("Cursor",7);saved.putInt("LastStrikeTick",7);
        var ids=new net.minecraft.nbt.ListTag();
        for(int i=0;i<19;i++){var item=new net.minecraft.nbt.CompoundTag();item.putUUID("Id",new UUID(0,i));ids.add(item);}
        saved.put("Targets",ids);
        var resumed=com.tonywww.elder_bosses.boss.malenia.server.MaleniaOpeningSweep.load(saved);
        check(saved.equals(resumed.save()),"Sweep origin or processed targets lost on save/load");
        check(resumed.animationTick(8)>=resumed.animationTick(7),"Sweep slash playback runs backwards");
        check(com.tonywww.elder_bosses.boss.malenia.server.MaleniaOpeningSweep.dueCount(19,8)-resumed.save().getInt("Cursor")==1,"Resumed sweep replays completed hits");

        arenaHeight();
        System.out.println("Opening sweep schedule, damage configuration, save/restore and arena target checks passed: "+checks+"; no game or user configuration opened.");
    }

    private static void arenaHeight() {
        var bindingTag=new net.minecraft.nbt.CompoundTag();var anchors=new net.minecraft.nbt.CompoundTag();
        bindingTag.putInt("Format",1);bindingTag.putLong("Origin",new net.minecraft.core.BlockPos(200,70,-200).asLong());
        bindingTag.putString("Rotation","NONE");bindingTag.putString("RootHash","opening-sweep-check");
        for(String name:List.of("arena_origin","arena_center","boss_spawn","aeonia_opening","player_entry","fog_gate","exit_gate")) anchors.putLong(name,0);
        bindingTag.put("Anchors",anchors);
        var arena=new com.tonywww.elder_bosses.arena.MaleniaArenaBinding(bindingTag);
        var center=arena.standingAnchor("arena_center");
        var restored=new com.tonywww.elder_bosses.arena.MaleniaArenaBinding(arena.save());
        check(arena.minimumY()==70 && arena.maximumY()==118,"Arena height is not48 blocks above the saved origin");
        double radius=ElderBossesCommonConfig.VALUES.maleniaArenaRadius();
        check(radius==31,"Arena radius did not gain5 blocks");
        var query=arena.bounds(radius);
        for(double y:new double[]{70,74,82,100,103,117.99,118}) {
            var point=new net.minecraft.world.phys.Vec3(center.x+30,y,center.z);
            check(arena.contains(point,radius),"Elevated target in the expanded radius rejected");
            check(query.contains(point),"Target query does not cover the logical arena height");
            check(restored.contains(point,radius),"Saved binding did not retain the arena dimensions");
        }
        check(!arena.contains(center.add(32,3,0),radius),"Target outside arena radius accepted");
        check(!arena.contains(center.add(0,-1,0),radius),"Underground creature accepted");
        check(!arena.contains(center.add(0,48.01,0),radius),"Creature above the revised arena accepted");
        var clamped=arena.clampHorizontal(center.add(40,10,0),radius);
        check(Math.abs(clamped.x-center.x-31)<1e-9 && clamped.y==center.y+10,"Movement clamp did not use the expanded radius");
        check(MaleniaSpatial.horizontalDistanceSquared(center.add(0,9,0),center.add(20,0,0))==400,"Slope height changes target distance");
    }

    private static class HitProbe extends net.minecraft.world.entity.Mob {
        boolean dead, allied;
        private HitProbe(){super(null,null);}
        @Override public boolean isAlive(){return !dead;}
        @Override public boolean isAlliedTo(net.minecraft.world.entity.Entity other){return allied;}
    }
    private static final class HostileHitProbe extends HitProbe implements net.minecraft.world.entity.monster.Enemy {}
    private static final class PlayerHitProbe extends net.minecraft.world.entity.player.Player {
        boolean creative,spectator;
        private PlayerHitProbe(){super(null,net.minecraft.core.BlockPos.ZERO,0,null);}
        @Override public boolean isAlive(){return true;}
        @Override public boolean isCreative(){return creative;}
        @Override public boolean isSpectator(){return spectator;}
    }
    private static void hitTargets() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        var bootstrap=net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");bootstrap.setAccessible(true);
        bootstrap.setBoolean(null,true);
        net.minecraft.core.registries.BuiltInRegistries.bootStrap();
        var field=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);
        var unsafe=(sun.misc.Unsafe)field.get(null);
        var boss=(HitProbe)unsafe.allocateInstance(HitProbe.class);
        var neutral=(HitProbe)unsafe.allocateInstance(HitProbe.class);
        var hostile=(HitProbe)unsafe.allocateInstance(HostileHitProbe.class);
        var ally=(HitProbe)unsafe.allocateInstance(HitProbe.class);ally.allied=true;
        var player=(PlayerHitProbe)unsafe.allocateInstance(PlayerHitProbe.class);
        var predicate=com.tonywww.elder_bosses.boss.malenia.server.MaleniaIntentExecutor.class.getDeclaredMethod(
                "validHitTarget",net.minecraft.server.level.ServerLevel.class,
                net.minecraft.world.entity.LivingEntity.class,net.minecraft.world.entity.LivingEntity.class);
        predicate.setAccessible(true);
        // No world constructors: these probes exercise the same filter used by every damage query.
        for(var target:List.of(neutral,hostile,ally,player))
            check((boolean)predicate.invoke(null,null,boss,target),"In-range living target excluded: "+target.getClass().getSimpleName());
        boss.allied=true;
        check((boolean)predicate.invoke(null,null,boss,hostile),"Boss-side alliance still prevents a hit");
        check(!(boolean)predicate.invoke(null,null,boss,boss),"Boss can hit itself");
        neutral.dead=true;
        check(!(boolean)predicate.invoke(null,null,boss,neutral),"Dead target accepted");
        player.creative=true;
        check(!(boolean)predicate.invoke(null,null,boss,player),"Creative target accepted");
        player.creative=false;player.spectator=true;
        check(!(boolean)predicate.invoke(null,null,boss,player),"Spectator target accepted");
        System.out.println("Malenia shared hit-target checks passed: "+checks+"; no world launched.");
    }

    // No world or entity constructor is run. The suspended control must not read
    // terrain, attributes or navigation, only cancel its queued operation/inputs.
    private static final class ControlProbe extends net.minecraft.world.entity.Mob {
        private ControlProbe() {super(null,null);}
    }

    private static void movementControl() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        // Allow vanilla static registry keys, without booting Forge's network
        // hooks (which require the launcher/event-class transformer).
        var bootstrap=net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");bootstrap.setAccessible(true);
        bootstrap.setBoolean(null,true);
        net.minecraft.core.registries.BuiltInRegistries.bootStrap();
        var unsafeField=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");unsafeField.setAccessible(true);
        var unsafe=(sun.misc.Unsafe)unsafeField.get(null);
        var mob=(ControlProbe)unsafe.allocateInstance(ControlProbe.class);
        var position=net.minecraft.world.entity.Entity.class.getDeclaredField("position");position.setAccessible(true);
        position.set(mob,net.minecraft.world.phys.Vec3.ZERO);
        var paused=new java.util.concurrent.atomic.AtomicBoolean(true);
        var control=new com.tonywww.elder_bosses.boss.malenia.server.MaleniaMoveControl(mob,paused::get);
        var operation=net.minecraft.world.entity.ai.control.MoveControl.class.getDeclaredField("operation");operation.setAccessible(true);
        Object jumping=Arrays.stream(operation.getType().getEnumConstants()).filter(v->v.toString().equals("JUMPING")).findFirst().orElseThrow();
        for(int tick=0;tick<40;tick++) {
            // The stale destination is behind/under a moving airborne actor.
            control.setWantedPosition(0,tick*.25,tick*.08,0);
            position.set(mob,new net.minecraft.world.phys.Vec3(.1,tick*.25+.3,tick*.08+.1));
            mob.setYRot(37);mob.setSpeed(.8F);mob.setXxa(.3F);mob.setZza(.5F);
            if(tick%3==1)control.strafe(.5F,.7F);
            if(tick%3==2)operation.set(control,jumping);
            control.tick();
            check(mob.getYRot()==37,"Suspended native control changed source yaw: "+tick);
            check(operation.get(control).toString().equals("WAIT"),"Queued move/strafe/jump survived suspension");
            check(mob.getSpeed()==0 && mob.xxa==0 && mob.zza==0,"Suspended cruise retained movement input");
        }
        paused.set(false);
        control.setWantedPosition(mob.getX(),mob.getY(),mob.getZ(),.5);
        check(control.hasWanted(),"Cruise could not resume after the action");
        control.tick();
        check(!control.hasWanted(),"Resumed cruise did not delegate to the native controller");
        var clip=MaleniaSourceBank.instance().clip(3016);
        check(clip.events().stream().anyMatch(e->e.type()==224 && e.fields().get("Turn Speed").getAsDouble()==10),
                "Native airborne thrust tracking was removed");
        System.out.println("Suspended movement/yaw and cruise resume checks passed: "+checks+"; no world launched.");
    }

    private static void defenseContactDeath(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot config) throws Exception {
        var bank=MaleniaSourceBank.instance();
        for(var state:MaleniaCombatState.values()) {
            boolean phase=state==MaleniaCombatState.PHASE_1 || state==MaleniaCombatState.PHASE_2;
            check(com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.eligible(state,false)==phase,"Wrong idle defense state");
            check(!com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.eligible(state,true),"Defense covered an active skill");
        }
        double deflectDistance=ElderBossesCommonConfig.VALUES.maleniaCombatSnapshot().targeting().rangedDeflectDistance();
        double threshold=deflectDistance*deflectDistance;
        for(double distance:new double[]{-1,0,Math.nextDown(threshold),threshold,10000}) {
            check(com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.ranged(false,false,distance,deflectDistance)==(distance>=threshold),"Far damage threshold changed");
            check(com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.ranged(true,false,distance,deflectDistance),"Projectile was not defended");
            check(!com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.ranged(true,true,distance,deflectDistance),"Excluded damage was defended");
        }
        var body=new net.minecraft.world.phys.AABB(-1,0,-1,1,4,1);
        check(com.tonywww.elder_bosses.boss.malenia.server.MaleniaPassiveDefense.distanceSquared(body,new net.minecraft.world.phys.Vec3(10,2,0))==81,
                "Far damage did not measure from the actual body");
        var from=net.minecraft.world.phys.Vec3.ZERO;var to=new net.minecraft.world.phys.Vec3(10,0,0);
        for(var id:MaleniaActionId.values()) {
            var catalog=new MaleniaActionCatalog(config);
            var phase=catalog.get(id).availablePhases().iterator().next();
            var program=MaleniaSourceProgram.create(config,id,phase,0,catalog.configuredTimeline(id));
            var frame=(MaleniaServerIntent.SourceFrame)program.plan().intents().stream()
                    .filter(e->e.intent() instanceof MaleniaServerIntent.SourceFrame).findFirst().orElseThrow().intent();
            double range=frame.rangeMultiplier();
            for(double y:new double[]{-5,0,8}) {
                var target=new net.minecraft.world.phys.AABB(-.25,y,-.25,.25,y+1,.25);
                check(MaleniaSourceCollision.bodyTouches(from,from,4,range,target),"Skill lost body contact above/below: "+id);
                check(MaleniaSourceCollision.bodyTouches(from,to,4,range,target.move(5,0,0)),"Skill skipped swept body contact: "+id);
            }
            double radius=MaleniaSourceCollision.bodyRadius(range);
            check(!MaleniaSourceCollision.bodyTouches(from,from,4,range,new net.minecraft.world.phys.AABB(radius+1,0,-.2,radius+1.4,2,.2)),
                    "Body contact extended beyond its small circle: "+id);
        }
        try(var rig=Files.newBufferedReader(Path.of("src/main/resources/assets/elder_bosses/boss/malenia/source_rig.json"));
            var geometry=Files.newBufferedReader(Path.of("src/main/resources/assets/elder_bosses/geo/malenia/malenia.geo.json"));
            var animation=Files.newBufferedReader(Path.of("tools/malenia-source/animations/source_0020001.animation.json"))) {
            var reference=MaleniaSourcePose.load(rig,geometry,animation,20001);var death=bank.pose(9000);
            check(death.durationMicros()==8_000_000,"Death no longer matches the 160-tick defeat presentation");
            for(double seconds:new double[]{0,.1,.5,1,2,3,4,4.5,5,5.5,6,7,8}) {
                var actual=death.sample(Math.round(seconds*1_000_000));var original=reference.sample(Math.round(Math.min(6,seconds)*1_000_000));
                for(int bone:new int[]{0,7,8,11,16,38,43,65,66,67,68,76,100,129}) {
                    var a=actual.joint(bone);var b=original.joint(bone);
                    check(Math.abs(a.x()-b.x())+Math.abs(a.y()-b.y())+Math.abs(a.z()-b.z())<1e-5,
                            "Death changed or drifted away from the complete source collapse: "+seconds+" / "+bone);
                }
            }
        }
        System.out.println("Idle deflection, all-skill body contacts and source death-pose checks passed: "+checks+"; no world launched.");
    }

    private static void kneelingTransition() {
        var bank=MaleniaSourceBank.instance();var pose=bank.pose(20001);
        double duration=bank.clip(20001).duration();
        double initial=pose.sample(0).joint(8).y();
        var settled=pose.sample(Math.round(duration*.24*1_000_000));
        check(settled.joint(8).y()<initial-.5,"Transition did not kneel");
        check(settled.joint(8).y()>.6,"Transition collapsed onto the floor");
        check(settled.joint(67).y()>settled.joint(8).y()+.3,"Kneeling torso is lying prone");
        check(settled.joint(11).y()<.35,"Native knee did not reach the ground");
        for(double progress:new double[]{.30,.45,.60,.69}) {
            var sample=pose.sample(Math.round(duration*progress*1_000_000));
            for(int bone:new int[]{8,11,16,43,67,76}) {
                var a=sample.joint(bone);var b=settled.joint(bone);
                check(Math.abs(a.x()-b.x())+Math.abs(a.y()-b.y())+Math.abs(a.z()-b.z())<1e-5,
                        "Held kneel or its attachments changed during unfolding");
            }
        }
        double previous=0;
        for(double progress:new double[]{0,.24,.26,.35,.45,.60,.70,1}) {
            double wings=com.tonywww.elder_bosses.client.vfx.MaleniaEffectTimeline.transitionWings(duration*20*progress);
            check(wings>=previous && wings<=1,"Transition wings did not unfold continuously");
            if(progress<=.26)check(wings==0,"Wings appeared before the kneel settled");
            if(progress>=.60)check(Math.abs(wings-1)<1e-6,"Wings were not spread before standing");
            previous=wings;
        }
        for(int bone:new int[]{0,8,11,16,43,67,76}) {
            var a=pose.sample(Math.round(duration*.96*1_000_000)).joint(bone);var b=pose.sample(0).joint(bone);
            check(Math.abs(a.x()-b.x())+Math.abs(a.y()-b.y())+Math.abs(a.z()-b.z())<1e-4,
                    "Transition did not return to its standing pose before takeoff");
        }
        System.out.println("Kneeling transition, held pose and synchronized wing unfolding checks passed: "+checks+"; no world launched.");
    }

    private static void aeoniaLanding(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot config) {
        var catalog=new MaleniaActionCatalog(config);var bank=MaleniaSourceBank.instance();
        for(boolean opening:new boolean[]{true,false}) {
            var program=MaleniaSourceProgram.create(config,MaleniaActionId.SCARLET_AEONIA,MaleniaPhase.PHASE_TWO,0,
                    catalog.configuredTimeline(MaleniaActionId.SCARLET_AEONIA),opening);
            var clip=bank.clip(program.segments().get(0).clip());
            check(clip.id()==(opening?20002:3019),"Wrong opening/ordinary aeonia clip");
            var locks=program.plan().intents().stream().filter(e->e.intent() instanceof MaleniaServerIntent.LockPoint).toList();
            check(locks.size()==1,"Aeonia must resolve its ground destination only once");
            var lock=locks.get(0);
            check(lock.actionTick()==0 && ((MaleniaServerIntent.LockPoint)lock.intent()).projectToSurface(),"Aeonia must freeze its ground destination before the first warning");
            double contact=clip.events().stream().filter(e->e.type()==1).mapToDouble(MaleniaSourceBank.Event::start).min().orElseThrow();
            double end=clip.events().stream().filter(e->e.type()==1 && e.start()==contact).mapToDouble(MaleniaSourceBank.Event::end).max().orElseThrow();
            check(program.plan().intents().stream().filter(e->e.intent() instanceof MaleniaServerIntent.RotZone)
                    .allMatch(e->((MaleniaServerIntent.RotZone)e.intent()).centerPointId().orElseThrow().equals("aeonia_impact")),"Flower zone lost its telegraphed point");
            var fixed=new IndicatorPoint(8,17,-6);
            int shown=0;
            for(int tick=0;tick<program.plan().totalTicks();tick++) {
                var snapshot=new MaleniaActionSnapshot(MaleniaActionId.SCARLET_AEONIA,1,100,0,Optional.empty(),tick,program.timeline().windowAt(tick));
                var context=new MaleniaIndicatorGenerator.Context(7,new IndicatorPoint(tick,40-tick*.1,20),
                        new MaleniaIndicatorGenerator.Direction(0,1),Optional.empty(),
                        tick==0?Map.of():Map.of("aeonia_impact",fixed),Optional.of(new IndicatorPoint(-tick,100,tick)),Map.of(),Map.of());
                var frame=MaleniaIndicatorGenerator.generate(program.plan(),snapshot,config,context);
                var visible=new ArrayList<>(frame.current());visible.addAll(frame.next());
                for(var indicator:visible) {
                    shown++;check(indicator.origin().equals(fixed),"Aeonia mark moved with player or boss at "+tick);
                }
                if(tick==0)check(visible.isEmpty(),"Warning shown before the ground point existed");
                if(tick==1)check(!visible.isEmpty(),"Initial warning was delayed until the dive");
            }
            check(shown>20,"Aeonia warning/impact snapshots missing");
            long start=Math.round((contact-.6)*1_000_000),finish=Math.round(end*1_000_000);
            for(double floor:new double[]{-12,0,8}) {
                double previous=3;
                for(long time=start;time<finish;time+=50_000) {
                    double next=MaleniaGrounding.landingFloor(3,floor,time,start,finish);
                    check(next>=Math.min(3,floor) && next<=Math.max(3,floor),"Landing baseline overshot the ground");
                    check(floor<3?next<=previous:next>=previous,"Landing baseline reversed during descent");
                    previous=next;
                }
                check(MaleniaGrounding.landingFloor(3,floor,finish,start,finish)==floor,"Landing baseline did not reach the locked floor");
            }
        }
        System.out.println("Aeonia opening/normal ground anchors and landing baseline checks passed: "+checks+"; no world launched.");
    }

    private static void combatMovement(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot config) throws Exception {
        var bank=MaleniaSourceBank.instance();
        check(bank.clip(3008).motion().sample(1_000_000).z()<0,"Running source direction changed");
        check(bank.clip(3015).motion().sample(1_300_000).z()>0,"Grab source direction changed");
        for(var id:List.of(MaleniaActionId.RUNNING_SLASH,MaleniaActionId.GRAB_IMPALE)) {
            int clip=id==MaleniaActionId.RUNNING_SLASH?3008:3015;
            var window=MaleniaSourceApproach.windows(id,bank.clip(clip)).get(0);
            for(var target:List.of(new net.minecraft.world.phys.Vec3(0,80,10),
                    new net.minecraft.world.phys.Vec3(0,-20,-10),
                    new net.minecraft.world.phys.Vec3(10,4,0),new net.minecraft.world.phys.Vec3(-10,4,0))) {
                var origin=new net.minecraft.world.phys.Vec3(0,4,0);
                var approach=new MaleniaSourceApproach(window,bank.clip(clip).motion(),origin,target,2.7,1.4);
                var direction=target.subtract(origin).multiply(1,0,1).normalize();
                double previous=0;
                for(long time=window.start();time<=window.arrival();time+=50_000) {
                    var offset=approach.position(time).subtract(origin);
                    double advance=offset.dot(direction);
                    check(advance+1e-8>=previous,"Approach retreated during windup: "+id);
                    check(offset.subtract(direction.scale(advance)).lengthSqr()<1e-12,"Approach drifted sideways");
                    previous=advance;
                }
                var end=approach.position(window.end());
                check(Math.abs(end.subtract(origin).length()-8.6)<1e-7,"Approach missed the target spacing: "+id);
                check(end.y==origin.y,"Target height changed horizontal approach");
            }
        }
        waterfowlMovement(config);
        var selector=new com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector(config,
                ElderBossesCommonConfig.VALUES.maleniaCombatSnapshot().selector());
        check(selector.select(selectionContext(8,Set.of(MaleniaActionId.RETREAT_SLASH)),0).isEmpty(),"Retreat selected far from the player");
        check(selector.select(selectionContext(10,Set.of(MaleniaActionId.SINGLE_SLASH)),0).isEmpty(),"Stationary swing selected outside native reach");
        check(selector.select(selectionContext(60,Set.of(MaleniaActionId.WATERFOWL_DANCE)),0).isEmpty(),"Waterfowl starts beyond its approach range");
        check(selector.select(selectionContext(12,Set.of(MaleniaActionId.RUNNING_SLASH)),0).orElseThrow()==MaleniaActionId.RUNNING_SLASH,
                "Closing attack was disabled at medium range");
        // Exercise the real executor broad/narrow capsule and shared area volume,
        // including a target outside horizontal range; no world is constructed.
        var capsuleClass=Class.forName("com.tonywww.elder_bosses.boss.malenia.server.MaleniaIntentExecutor$SourceCapsule");
        var constructor=capsuleClass.getDeclaredConstructor(net.minecraft.world.phys.Vec3.class,net.minecraft.world.phys.Vec3.class,double.class);
        constructor.setAccessible(true);
        var capsule=constructor.newInstance(new net.minecraft.world.phys.Vec3(0,2,0),new net.minecraft.world.phys.Vec3(0,2,4),.5);
        var touches=capsuleClass.getDeclaredMethod("touches",net.minecraft.world.phys.AABB.class);touches.setAccessible(true);
        var boundsMethod=capsuleClass.getDeclaredMethod("bounds");boundsMethod.setAccessible(true);
        var bounds=(net.minecraft.world.phys.AABB)boundsMethod.invoke(capsule);
        for(double y:new double[]{7.5,-4.5}) {
            var target=new net.minecraft.world.phys.AABB(-.3,y,1,.3,y+1.8,1.6);
            check(bounds.intersects(target),"Native capsule broad query excluded a vertical target");
            check((Boolean)touches.invoke(capsule,target),"Native capsule narrow phase excluded a vertical target");
        }
        check(!(Boolean)touches.invoke(capsule,new net.minecraft.world.phys.AABB(5,7,1,6,9,2)),"Vertical padding widened horizontal contact");
        check(!(Boolean)touches.invoke(capsule,new net.minecraft.world.phys.AABB(-.3,9,1,.3,11,2)),"Vertical contact became unbounded");
        var volumeClass=Class.forName("com.tonywww.elder_bosses.boss.malenia.server.MaleniaIntentExecutor$StrikeVolume");
        var volumeConstructor=volumeClass.getDeclaredConstructor(com.tonywww.elder_bosses.combat.geometry.HorizontalShape.class,double.class,double.class);
        volumeConstructor.setAccessible(true);
        var volume=volumeConstructor.newInstance(new com.tonywww.elder_bosses.combat.geometry.Circle(0,0,2),0,4);
        var areaBounds=volumeClass.getDeclaredMethod("bounds");areaBounds.setAccessible(true);
        var box=(net.minecraft.world.phys.AABB)areaBounds.invoke(volume);
        check(box.minY==-6 && box.maxY==10,"Grab/phantom/area volume missed vertical extension");
        check(box.minX==-2 && box.maxX==2,"Area padding changed horizontal range");
        System.out.println("Target approaches, waterfowl locks/turning, selection and vertical contact checks passed: "+checks+"; no world launched.");
    }

    private static void aerialLock(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot config) {
        var bank=MaleniaSourceBank.instance();
        var catalog=new MaleniaActionCatalog(config);
        var origin=new net.minecraft.world.phys.Vec3(0,8,0);
        var latest=new net.minecraft.world.phys.Vec3(8,-4,6);
        for(int clip:List.of(3017,1003031,1003032)) {
            var nativeClip=bank.clip(clip);
            var windows=MaleniaSourceApproach.windows(MaleniaActionId.FLYING_SLASH,nativeClip);
            check(windows.size()==1,"Flying slash must have one late descent lock: "+clip);
            var window=windows.get(0);
            check(window.start()>=300_000 && window.start()<window.arrival(),"Descent lock occurs at takeoff or after contact");
            check(MaleniaSourceApproach.rushStarts(MaleniaActionId.FLYING_SLASH,nativeClip).get(0)==window.start(),
                    "Rush stop still locks the takeoff target");
            double height=bank.pose(clip).masterTranslationDelta(window.start()).y();
            double after=bank.pose(clip).masterTranslationDelta(window.start()+33_333).y();
            check(after<=height+1e-4,"Lock was taken before the airborne apex");
            var aim=new MaleniaSourceApproach.AerialLock(window,origin);
            for(long tick:List.of(0L,window.start()/2,window.start()-1)) {
                var player=new net.minecraft.world.phys.Vec3(tick/1_000_000.0,20,12);
                aim.update(tick,player);
                check(!aim.committed() && aim.point().equals(player),"Airborne aim did not follow a moving player");
            }
            var last=aim.point();aim.update(window.start()-1,null);
            check(aim.point().equals(last),"A missing target erased its last valid position");
            aim.update(window.start(),latest);
            check(aim.committed() && aim.point().equals(latest),"Descent did not commit the latest target");
            for(long tick:List.of(window.start()+1,window.arrival(),window.end(),nativeClip.motion().durationMicros())) {
                aim.update(tick,new net.minecraft.world.phys.Vec3(-50,80,90));
                check(aim.point().equals(latest),"Committed dive tracked the player's dodge");
            }
            var approach=new MaleniaSourceApproach(window,nativeClip.motion(),origin,aim.point(),3,0);
            check(approach.position(window.start()).distanceTo(origin)<1e-6,"Retargeting teleported the actor");
            check(MaleniaSpatial.horizontalDistanceSquared(approach.position(window.arrival()),latest)<1e-6,
                    "Dive path retained the stale takeoff target");
            var fresh=new MaleniaSourceApproach.AerialLock(window,origin);
            fresh.update(0,new net.minecraft.world.phys.Vec3(-4,0,1));
            check(!fresh.committed() && !fresh.point().equals(aim.point()),"Next cast retained the previous lock");
        }
        check(MaleniaSourceApproach.windows(MaleniaActionId.FLYING_SLASH,bank.clip(3032)).isEmpty(),
                "Grounded follow-up thrust received aerial aiming");
        check(MaleniaSourceApproach.rushStarts(MaleniaActionId.FLYING_SLASH,bank.clip(3032)).get(0)==0,
                "Grounded follow-up lost its normal rush limiter");
        check(MaleniaSourceApproach.windows(MaleniaActionId.SCARLET_AEONIA,bank.clip(3019)).isEmpty(),
                "Bloom's fixed telegraph lock changed");
        check(MaleniaSourceApproach.windows(MaleniaActionId.SCARLET_PLUNGE,bank.clip(1003030)).isEmpty(),
                "Unrelated plunge gained flying-slash tracking");
        for(var phase:List.of(MaleniaPhase.PHASE_ONE,MaleniaPhase.PHASE_TWO))
            for(int variant=0;variant<bank.chains("flying_slash").size();variant++) {
                var program=MaleniaSourceProgram.create(config,MaleniaActionId.FLYING_SLASH,phase,variant,
                        catalog.configuredTimeline(MaleniaActionId.FLYING_SLASH));
                var segment=program.segments().get(0);
                var window=MaleniaSourceApproach.windows(MaleniaActionId.FLYING_SLASH,bank.clip(segment.clip())).get(0);
                var frames=program.plan().intents().stream().filter(e->e.intent() instanceof MaleniaServerIntent.SourceFrame)
                        .filter(e->((MaleniaServerIntent.SourceFrame)e.intent()).clip()==segment.clip()).toList();
                var release=frames.stream().filter(e->((MaleniaServerIntent.SourceFrame)e.intent()).toMicros()>=window.start())
                        .findFirst().orElseThrow();
                var impact=frames.stream().filter(e->((MaleniaServerIntent.SourceFrame)e.intent()).toMicros()>=window.arrival())
                        .findFirst().orElseThrow();
                check(release.actionTick()>0 && release.actionTick()<impact.actionTick(),
                        "Configured animation speed moved the lock to takeoff or after impact");
            }
        System.out.println("Flying slash airborne tracking / committed descent / follow-up isolation checks passed: "+checks+"; no world or user config opened.");
    }

    private static void rushStops() {
        var bank = MaleniaSourceBank.instance();
        for (var action : MaleniaActionId.values()) {
            if (!MaleniaSourceApproach.isGapCloser(action)) continue;
            for (var chain : bank.chains(action.serializedName())) for (int original : chain) {
                for (int clip : Set.copyOf(List.of(original, bank.phaseTwo(original)))) {
                    var starts = MaleniaSourceApproach.rushStarts(action, bank.clip(clip));
                    check(starts.isEmpty() == (action == MaleniaActionId.SCARLET_AEONIA),
                            "Missing rush limiter or changed fixed bloom landing: " + action + "/" + clip);
                    for (int i = 1; i < starts.size(); i++) check(starts.get(i) > starts.get(i-1), "Duplicate rush lock");
                }
            }
        }
        for (var target : List.of(new net.minecraft.world.phys.Vec3(0, 80, 10),
                new net.minecraft.world.phys.Vec3(-10, -20, 0), new net.minecraft.world.phys.Vec3(6, 0, 8))) {
            var origin = net.minecraft.world.phys.Vec3.ZERO;
            var direction = target.multiply(1, 0, 1).normalize();
            var limit = new MaleniaSourceApproach.RushLimit(origin, target, 0);
            var request = direction.scale(40).add(0, -2, 0);
            var first = limit.limit(origin, request);
            check(Math.abs(first.dot(direction) - 11) < 1e-7 && first.y == -2, "Rush overshot or lost vertical motion");
            var actual = direction.scale(3); // The executor's step/collision cap can shorten a requested move.
            var remaining = limit.limit(actual, request);
            check(Math.abs(remaining.dot(direction) - 8) < 1e-7, "Rush latched before actual arrival");
            var end = direction.scale(11);
            var stopped = limit.limit(end, request);
            check(stopped.x == 0 && stopped.z == 0 && stopped.y == -2, "Recovery drift escaped rush stop");
            var next = new MaleniaSourceApproach.RushLimit(end, origin, 0);
            check(next.limit(end, direction.scale(-3)).length() > 0, "Next rush cannot relock toward the player");
        }
        var coincident = new MaleniaSourceApproach.RushLimit(net.minecraft.world.phys.Vec3.ZERO,
                net.minecraft.world.phys.Vec3.ZERO, 90);
        check(Math.abs(coincident.limit(net.minecraft.world.phys.Vec3.ZERO,
                new net.minecraft.world.phys.Vec3(-10, 4, 0)).x + 1) < 1e-7, "Overlapping target rush was unbounded");
        for (int clip : List.of(3010, 3038)) {
            for (var window : MaleniaSourceApproach.windows(MaleniaActionId.WATERFOWL_DANCE, bank.clip(clip))) {
                for (double distance : new double[]{0, 1, 10, 24, 1000}) {
                    var approach = MaleniaSourceApproach.waterfowl(window, bank.clip(clip).motion(),
                            net.minecraft.world.phys.Vec3.ZERO, new net.minecraft.world.phys.Vec3(0, 30, distance), 2.7, 0);
                    check(approach.destination().z <= distance + 1 + 1e-7, "Waterfowl passes too far beyond its lock");
                    if (distance >= 24) check(approach.destination().z >= 21, "Long-distance waterfowl chase was reduced");
                }
            }
        }
        System.out.println("Malenia rush stopping checks passed: " + checks + "; no world or user config opened.");
    }

    private static void waterfowlMovement(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot config) {
        var bank=MaleniaSourceBank.instance();
        for(int clip:List.of(3010,3038)) {
            var nativeClip=bank.clip(clip);
            var windows=MaleniaSourceApproach.windows(MaleniaActionId.WATERFOWL_DANCE,nativeClip);
            check(windows.size()==(clip==3010?3:4),"Waterfowl flurry locks do not match native pauses");
            var position=net.minecraft.world.phys.Vec3.ZERO;
            var player=new net.minecraft.world.phys.Vec3(0,0,12);
            double totalTravel=0;
            for(var window:windows) {
                var approach=MaleniaSourceApproach.waterfowl(window,nativeClip.motion(),position,player,2.7,0);
                var destination=approach.destination();
                var farTarget=new net.minecraft.world.phys.Vec3(0,80,1000);
                var previousApproach=new MaleniaSourceApproach(window,nativeClip.motion(),net.minecraft.world.phys.Vec3.ZERO,farTarget,2.7,-2);
                var extended=MaleniaSourceApproach.waterfowl(window,nativeClip.motion(),net.minecraft.world.phys.Vec3.ZERO,farTarget,2.7,0);
                check(extended.destination().length()>previousApproach.destination().length()+1,"Waterfowl group chase budget did not grow: "+clip);
                check(extended.destination().length()>=21,"Short native finisher still cannot chase a distant target");
                double previous=0;
                for(long time=window.start();time<window.arrival();time+=50_000) {
                    var next=approach.position(time);
                    double travel=next.distanceTo(position);
                    check(travel+1e-8>=previous,"Waterfowl reversed inside a locked flurry");
                    previous=travel;
                }
                var next=approach.position(window.end());
                check(next.distanceTo(destination)<1e-8,"Waterfowl did not reach its locked path end");
                totalTravel+=next.distanceTo(position);position=next;
            }
            check(totalTravel>=12 && totalTravel<=12+(windows.size()*2-1)*MaleniaSourceApproach.TARGET_PASS_DISTANCE+1e-7,
                    "Waterfowl close pursuit passes too far beyond the target: "+clip);
        }
        check(MaleniaSourceProgram.turnSpeed(bank.clip(3010),1.1)==30,"Waterfowl local slow turn lost to baseline");
        check(MaleniaSourceProgram.turnSpeed(bank.clip(3010),1.8)==0,"Waterfowl rush no-turn window lost");
        check(MaleniaSourceProgram.turnSpeed(bank.clip(3010),2.4)==0,"Waterfowl overlapping no-turn windows lost");
        var catalog=new MaleniaActionCatalog(config);
        var waterfowl=MaleniaSourceProgram.create(config,MaleniaActionId.WATERFOWL_DANCE,MaleniaPhase.PHASE_ONE,0,
                catalog.configuredTimeline(MaleniaActionId.WATERFOWL_DANCE));
        check(waterfowl.plan().intents().stream().anyMatch(scheduled->scheduled.intent() instanceof MaleniaServerIntent.SourceFrame frame
                && frame.fromMicros()>=1_800_000 && frame.fromMicros()<2_000_000 && frame.turnDegreesPerSecond()==0),
                "Action plan discarded the native no-turn interval at its current playback rate");
        var selector=new com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector(config,
                ElderBossesCommonConfig.VALUES.maleniaCombatSnapshot().selector());
        var eligible=Set.of(MaleniaActionId.SINGLE_SLASH,MaleniaActionId.RETREAT_SLASH,MaleniaActionId.WATERFOWL_DANCE);
        var close=selectionContext(3,eligible);
        check(selector.preparesWaterfowl(close),"Ready waterfowl did not prepare at close range");
        check(selector.select(close,0).orElseThrow()==MaleniaActionId.RETREAT_SLASH,"Waterfowl preparation did not retreat");
        check(!selector.preparesWaterfowl(selectionContext(3,Set.of(MaleniaActionId.SINGLE_SLASH,MaleniaActionId.RETREAT_SLASH))),
                "Cooling waterfowl still forced preparation");
        check(!selector.preparesWaterfowl(selectionContext(3,Set.of(MaleniaActionId.SINGLE_SLASH,MaleniaActionId.WATERFOWL_DANCE))),
                "Cooling retreat ignored its cooldown");
        for(boolean slot:new boolean[]{false,true}) {
            var gated=new com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector.Context(
                    MaleniaPhase.PHASE_ONE,3,slot?1:.5,false,0,1,0,slot,eligible,1,64);
            check(!selector.preparesWaterfowl(gated),"Preparation ignored health/high-threat gate");
        }
        check(!selector.preparesWaterfowl(selectionContext(8,eligible)),"Waterfowl retreated despite adequate spacing");
        check(selector.select(selectionContext(24,Set.of(MaleniaActionId.WATERFOWL_DANCE)),0).orElseThrow()==MaleniaActionId.WATERFOWL_DANCE,
                "Extended waterfowl did not select a distant target");
        check(selector.select(selectionContext(60,Set.of(MaleniaActionId.WATERFOWL_DANCE)),0).isEmpty(),"Waterfowl chase range became unbounded");
        for(long seed:new long[]{0,1,7,42,Long.MIN_VALUE,Long.MAX_VALUE,-1}) {
            var retreat=MaleniaSourceProgram.create(config,MaleniaActionId.RETREAT_SLASH,MaleniaPhase.PHASE_ONE,
                    MaleniaSourceProgram.waterfowlPreparationSeed(seed),catalog.configuredTimeline(MaleniaActionId.RETREAT_SLASH));
            check(retreat.segments().get(0).clip()==3007,"Waterfowl preparation chose a lateral/forward counter");
        }
        var window=MaleniaSourceApproach.windows(MaleniaActionId.WATERFOWL_DANCE,bank.clip(3038)).get(3);
        var overlap=MaleniaSourceApproach.waterfowl(window,bank.clip(3038).motion(),net.minecraft.world.phys.Vec3.ZERO,
                net.minecraft.world.phys.Vec3.ZERO,2.7,90);
        check(Math.abs(overlap.destination().x+MaleniaSourceApproach.TARGET_PASS_DISTANCE)<1e-8 && Math.abs(overlap.destination().z)<1e-8,
                "Overlapping player erased waterfowl travel/facing");
    }

    private static com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector.Context selectionContext(
            double distance,Set<MaleniaActionId> eligible) {
        return new com.tonywww.elder_bosses.boss.malenia.selection.MaleniaSkillSelector.Context(
                MaleniaPhase.PHASE_ONE,distance,.5,false,0,1,0,true,eligible,1,64);
    }

    private static void spatial(com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot config) {
        var origin=new net.minecraft.world.phys.Vec3(0,4,0);
        check(MaleniaSpatial.SCALE==2,"Approved scale changed");
        for(double height:new double[]{-60,4,120,300}) {
            var target=new net.minecraft.world.phys.Vec3(3,height,4);
            check(MaleniaSpatial.horizontalDistanceSquared(origin,target)==25,"Height changed acquisition distance");
            check(Math.abs(MaleniaSpatial.trackingYaw(origin,target,0,180,1.2)+36.8698976)<1e-4,"Height changed tracking yaw");
            check(MaleniaSpatial.trackingYaw(origin,new net.minecraft.world.phys.Vec3(.001,height,-.001),123,180,1.2)==123,"Overlapping target flipped windup yaw");
        }
        check(MaleniaGrounding.followFloor(4,12,false)==6,"Cliff ascent teleported");
        check(MaleniaGrounding.followFloor(4,-12,false)==2,"Cliff descent teleported");
        check(MaleniaGrounding.followFloor(4,12,true)==5.5,"Airborne floor correction skipped interpolation");
        check(MaleniaGrounding.followFloor(4,4.25,false)==4.25,"Floor correction overshot a small step");
        var catalog=new MaleniaActionCatalog(config);var bank=MaleniaSourceBank.instance();
        for(var id:MaleniaActionId.values())for(var phase:catalog.get(id).availablePhases()) {
            var program=MaleniaSourceProgram.create(config,id,phase,0,catalog.configuredTimeline(id));
            double factor=2*config.tuning(id).rangeMultiplier();
            for(var command:program.plan().intents()) {
                if(command.intent() instanceof MaleniaServerIntent.SourceFrame frame)check(frame.rangeMultiplier()>0,"Invalid scaled actor path");
                if(command.intent() instanceof MaleniaServerIntent.SourceHit hit)check(hit.rangeMultiplier()>0,"Invalid scaled attack volume");
                if(command.intent() instanceof MaleniaServerIntent.Grab grab)check(Math.abs(grab.length()-factor*config.grabImpale().range())<1e-6,"Grab length was not doubled");
                if(command.intent() instanceof MaleniaServerIntent.HitCircle circle)check(Math.abs(circle.radius()-factor*config.scarletAeonia().radius())<1e-6,"Bloom radius was not doubled");
                if(command.intent() instanceof MaleniaServerIntent.RotZone zone)check(Math.abs(zone.radius()-factor*config.scarletAeonia().radius())<1e-6,"Rot zone radius was not doubled");
                if(command.intent() instanceof MaleniaServerIntent.PhantomStrike phantom)check(Math.abs(phantom.width()-factor*config.scarletPhantoms().phantomWidth())<1e-6,"Phantom width was not doubled");
            }
        }
        var rest=bank.pose(20).masterTranslationDelta(0);
        for(int clip:new int[]{3000,3007,3009,3010,3019,3037,4100}) {
            var pose=bank.pose(clip);
            for(double fraction:new double[]{0,.15,.5,.9}) {
                long time=Math.round(bank.clip(clip).duration()*fraction*1_000_000);
                var master=pose.masterTranslationDelta(time);var sampled=pose.sampleJoint(time,129);
                for(int bone:new int[]{76,108,114,125}) {
                    var joint=sampled.joint(bone);var contact=MaleniaSpatial.contactPoint(joint,master,rest,2);
                    check(Math.abs(contact.x()/2-(joint.x()-master.x()+rest.x()))<1e-9,"Blade/grab X attachment drifted");
                    check(Math.abs(contact.y()/2-(joint.y()-master.y()+rest.y()))<1e-9,"Blade/grab height was not doubled");
                    check(Math.abs(contact.z()/2-(joint.z()-master.z()+rest.z()))<1e-9,"Blade/grab Z attachment drifted");
                }
            }
        }
        System.out.println("Spatial scale, planar targeting, windup yaw and terrain checks passed: "+checks+"; no world launched.");
    }
}
