import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.ArrayList;
import java.util.Arrays;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceAi;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceBank;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceMotion;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSession;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourcePose;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceAttachments;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceController;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceHitVolumes;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceAssets;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourcePlayback;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceCollision;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceExecutionData;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourcePlayerPose;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrabMotion;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortGreatLight;
import com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceVisuals;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import static com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeline.*;

/** Focused regression for the new event cursor: skipped frames, restore, phase and clone identity. */
public class SourceTimelineCheck {
    private static Path asset(String path) { return Path.of("src/main/resources/assets/elder_bosses").resolve(path); }
    private static int checks;
    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }
    private static double pointDistanceSquared(PromisedConsortSourcePose.Point a,PromisedConsortSourcePose.Point b) {
        return Math.pow(a.x()-b.x(),2)+Math.pow(a.y()-b.y(),2)+Math.pow(a.z()-b.z(),2);
    }
    private static void grabDialogueChecks() throws Exception {
        var config=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortCombatConfigSnapshot.Dialogue(
                true,0,12,70,58,92,24,"participants");
        var controller=new com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueController(config);
        var begin=com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueEvent.GRAB_VOW_BEGIN;
        var end=com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueEvent.GRAB_VOW_END;
        var transition=com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueEvent.TRANSITION_CALL;
        var defeated=com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueEvent.DEFEATED;
        controller.offer(begin,100);
        check(controller.activeLine().event()==begin && controller.activeLine().startGameTick()==100,"Capture starts first line immediately");
        controller.offer(end,140);
        check(controller.activeLine().event()==end && controller.activeLine().startGameTick()==140,"Second line replaces first even with zero queue capacity");
        controller.tick(209);
        check(controller.activeLine().event()==end,"Second line retains the configured subtitle duration");
        controller.tick(210);
        check(controller.activeLine()==null,"Second line expires");
        controller.offer(begin,300);
        check(controller.activeLine().event()==begin,"Next successful capture repeats first line");
        controller.offer(end,340);
        check(controller.activeLine().event()==end,"Next successful capture repeats second line");
        check(!controller.persistentState().handledEvents().contains(begin) && !controller.persistentState().handledEvents().contains(end),"Grab lines do not consume once-per-encounter events");
        var restored=com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueController.restore(config,controller.persistentState());
        check(restored.activeLine()==null,"Reload ends dialogue belonging to the released grab");
        controller.cancelGrab();
        check(controller.activeLine()==null,"Interrupted grab clears its subtitle");
        controller.offer(transition,400);controller.offer(transition,410);
        check(controller.activeLine().startGameTick()==400,"Existing transition dialogue remains once per encounter");
        controller.offer(begin,500);controller.offer(defeated,510);
        check(controller.activeLine().event()==defeated,"Boss defeat preempts grab dialogue");
        controller.cancelGrab();controller.offer(begin,520);
        check(controller.activeLine().event()==defeated,"Grab cleanup and late capture do not replace defeat dialogue");
        var disabled=new com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueController(
                new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortCombatConfigSnapshot.Dialogue(false,0,12,70,58,92,24,"participants"));
        disabled.offer(begin,100);disabled.offer(end,140);
        check(disabled.activeLine()==null,"Dialogue disabled also suppresses grab lines");
        var zh=com.google.gson.JsonParser.parseString(Files.readString(asset("lang/zh_cn.json"))).getAsJsonObject();
        var en=com.google.gson.JsonParser.parseString(Files.readString(asset("lang/en_us.json"))).getAsJsonObject();
        check(zh.get(begin.languageKey()).getAsString().equals("我向你发誓──"),"First Chinese line matches the source text");
        check(zh.get(end.languageKey()).getAsString().equals("会遵循温柔的法则，开始千年的旅程。"),"Second Chinese line matches the source text");
        check(en.has(begin.languageKey()) && en.has(end.languageKey()),"Both dialogue keys have English localization");
    }

    private static void sourceDialogueChecks() throws Exception {
        var config=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortCombatConfigSnapshot.Dialogue(
                true,0,12,70,58,92,24,"participants");
        var intro=com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortCombatState.INTRO;
        var transition=com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortCombatState.TRANSITION;
        var p1=com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortCombatState.PHASE_1;
        var p2=com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortCombatState.PHASE_2;
        var controller=new com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueController(config);
        var sequence=new java.util.ArrayList<String>();String last="";
        for(int tick=1;tick<=281;tick++) {
            controller.tickScene(tick<=80?intro:p1,tick<=80?tick:tick-80,32,tick);
            if(tick==80) controller.beginBattle(false,tick);
            if(tick==100) check(controller.activeLine().event().name().equals("INTRO_PRAISE"),"Opening narration continues after combat begins");
            var line=controller.activeLine();
            if(line!=null && !last.equals(line.event().name())) {last=line.event().name();sequence.add(last);}
            if(tick==90) {
                var json=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortConfigNbt.writeDialogue(controller.persistentState());
                controller=com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueController.restore(config,
                        com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortConfigNbt.readDialogue(json).orElseThrow());
            }
        }
        check(sequence.equals(List.of("INTRO_BLADE","INTRO_PRAISE","INTRO_RETURN","INTRO_CONSORT")),"Complete opening order survives early combat and reload");
        controller.beginBattle(false,290);controller.tick(290);
        check(controller.activeLine()==null,"Skill completion does not replay opening narration");
        sequence.clear();last="";
        for(int tick=301;tick<=682;tick++) {
            controller.tickScene(tick<=440?transition:p2,tick<=440?tick-300:tick-440,32,tick);
            if(tick==440) controller.beginBattle(true,tick);
            if(tick==441) check(controller.activeLine().event().name().equals("TRANSITION_TARNISHED"),"Phase two resumes before all transition clauses finish");
            var line=controller.activeLine();
            if(line!=null && !last.equals(line.event().name())) {last=line.event().name();sequence.add(last);}
            if(tick==500) controller=com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueController.restore(config,controller.persistentState());
        }
        check(sequence.equals(List.of("TRANSITION_CALL","TRANSITION_TARNISHED","TRANSITION_YIELD","PHASE_TWO_VOW","PHASE_TWO_CONSORT")),
                "All selected phase-two clauses continue in combat with zero queue capacity");
        controller.beginBattle(true,700);controller.tick(700);
        check(controller.activeLine()==null,"Later battle state changes do not replay transition narration");
        var longConfig=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortCombatConfigSnapshot.Dialogue(
                true,0,12,1000,58,92,24,"participants");
        var longNarration=new com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueController(longConfig);
        longNarration.tickScene(intro,1,32,1);
        long nativeExit=(PromisedConsortSourceAssets.bank().requireClip(20010).durationMicros()+49_999)/50_000;
        check(nativeExit<1000,"Opening fixture is no longer shorter than one long subtitle");
        longNarration.beginBattle(false,nativeExit);longNarration.tick(nativeExit);
        check(longNarration.activeLine().event().name().equals("INTRO_BLADE"),"Native gravity thrust exit does not depend on subtitle completion");
        longNarration.tick(1001);
        check(longNarration.activeLine().event().name().equals("INTRO_PRAISE"),"Long caption sequence continues after native opening exit");
        var charm=PromisedConsortSourceGrab.captureDialogue(true);
        var vow=PromisedConsortSourceGrab.captureDialogue(false);
        check(charm.name().equals("GRAB_CHARM") && charm.isGrabLine(),"Existing charm selects the original love line");
        check(vow.name().equals("GRAB_VOW_BEGIN"),"First capture retains the original vow");
        controller.offer(charm,800);controller.cancelGrab();
        check(controller.activeLine()==null,"Interrupted repeated grab clears love subtitle");
        controller.offer(charm,820);
        check(controller.activeLine().startGameTick()==820,"Repeated charm subtitle is not encounter-deduplicated");
        var death=com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueEvent.DEFEATED;
        controller.offer(death,830);controller.tick(900);
        check(controller.activeLine()==null,"Death does not resume old cinematic dialogue");
        var interrupted=new com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueController(config);
        interrupted.tickScene(transition,32,32,32);interrupted.beginBattle(true,60);
        interrupted.offer(charm,100);interrupted.tick(102);
        check(interrupted.activeLine().event()==charm,"Narration waits for an active grab");
        interrupted.cancelGrab();interrupted.tick(103);
        check(interrupted.activeLine().event().name().equals("TRANSITION_TARNISHED"),"Pending narration resumes without skipping a clause");
        interrupted.offer(death,110);interrupted.tick(180);
        check(interrupted.activeLine()==null && interrupted.persistentState().transitionNarration()==null,"Death cancels pending narration");
        interrupted.configure(new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortCombatConfigSnapshot.Dialogue(
                false,0,12,70,58,92,24,"participants"));
        interrupted.tickScene(transition,172,32,400);interrupted.beginBattle(true,401);
        check(interrupted.activeLine()==null,"Disabled dialogue has no pending cinematic narration");
        var zh=com.google.gson.JsonParser.parseString(Files.readString(asset("lang/zh_cn.json"))).getAsJsonObject();
        var en=com.google.gson.JsonParser.parseString(Files.readString(asset("lang/en_us.json"))).getAsJsonObject();
        String prefix="dialogue.elder_bosses.promised_consort.";
        check(zh.get(prefix+"transition_call").getAsString().equals("……哥哥，你终于回来了。"),"Transition1+2 uses a comma");
        check(zh.get(prefix+"transition_tarnished").getAsString().equals("……褪色者啊，老旧律法之王啊。"),"Transition3+4 uses a comma");
        check(zh.get(prefix+"transition_yield").getAsString().equals("如果你对罪孽知情，并为世界烦忧，就请你让出路来。"),"Transition5+6 forms one sentence");
        check(zh.get(prefix+"defeated").getAsString().equals("拉塔恩……我们的约定，终究未能完成。"),"Existing death text is unchanged");
        check(zh.get(charm.languageKey()).getAsString().equals("让你的思绪充满爱吧。"),"Original repeated-charm Chinese text");
        check(en.get(vow.languageKey()).getAsString().equals("I promise you."),"Original English grab text");
        check(en.get(prefix+"grab_vow_end").getAsString().equals("A thousand year voyage guided by compassion."),"Original English vow continuation");
        for(var event:com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueEvent.values()) {
            check(zh.has(event.languageKey()) && en.has(event.languageKey()),"Both localizations exist for "+event);
            check(com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueEvent.fromId(event.id()).orElseThrow()==event,"Unique network event "+event);
        }
    }

    public static void main(String[] args) throws Exception {
        if(args.length>0 && args[0].equals("--source-dialogue")) {
            grabDialogueChecks();sourceDialogueChecks();
            System.out.println("Selected source dialogue / cinematic boundary / grab / persistence checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--short-recovery")) {
            shortRecoveryChecks();controllerChecks(PromisedConsortSourceAssets.bank());
            System.out.println("Short chain recovery / cadence / controller checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--arena-recovery")) {
            arenaRecoveryChecks();
            System.out.println("Logical arena recovery / structure lease cleanup / save round-trip checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--grab-damage")) {
            grabDamageChecks();
            System.out.println("Every grab damage / doubled repeated charm / instant kill selection / current config checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--gravity-format")) {
            gravityFormatChecks();meteorLandingChecks();
            System.out.println("Native HKX block clock / GeckoLib sampling / meteor landing checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--grab-combo-polish")) {
            starfallBiasChecks();grabComboPolishChecks();
            System.out.println("75% starfall bias / repeated grab damage / explicit paired and combo model pose checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--gravity-lock")) {
            gravityLockChecks();expandedLandingChecks(3015);
            System.out.println("Gravity flight distance lock / retimed clock / fixed landing checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--expanded-landings")) {
            if(args.length<2 || !args[1].equals("--blades-only")) expandedLandingChecks();
            expandedBladeChecks();
            System.out.println("Expanded arena target locks / source leap contacts / descent checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--grab-dialogue")) {
            grabDialogueChecks();
            System.out.println("Capture dialogue sequence / repeat capture / interruption checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--arena-boundary")) {
            arenaBoundaryChecks();
            if(args.length>1) {
                var boundary=new com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary(Vec3.ZERO,72);
                var gson=new com.google.gson.Gson();var export=new com.google.gson.JsonObject();
                export.add("outline",gson.toJsonTree(Arrays.stream(boundary.outline()).map(p->new double[]{p.x,p.y,p.z}).toArray(double[][]::new)));
                export.addProperty("radius",boundary.radius());
                export.addProperty("revealDistance",com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.REVEAL_DISTANCE);
                export.addProperty("arcHideDistance",com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.ARC_HIDE_DISTANCE);
                Files.writeString(Path.of(args[1]),gson.toJson(export),StandardCharsets.UTF_8);
            }
            System.out.println("Logical arena outline / player proximity / local arc / encounter lifecycle checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--combo-boundary")) {
            consortComboPathChecks();arenaBoundaryChecks();
            System.out.println("Consort combo continuous route / nearby arena outline / encounter lifecycle checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--config-priority")) {
            configPriorityChecks();
            System.out.println("Fixed skill parameters / shared warning / single cinematic clock checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--ranged-classification")) {
            rangedClassificationChecks();
            System.out.println("Distance-only default / opt-in projectiles checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--grab-light-starfall")) {
            grabLightStarfallChecks();
            System.out.println("Continuous front capture / rigid lift / player-biased landing / great light checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--great-light")) {
            greatLightChecks();
            System.out.println("Great light growth / matching damage footprint / repeated pulses / retimed clock / current save checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--ranged-height-blocks")) {
            rangedHeightBlockChecks();holyColumnChecks();
            System.out.println("Expanded vertical contacts / ranged ward / rotated arena protection / taller columns checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--stationary-transition")) {
            phaseTransitionChecks();phaseTwoNameChecks();
            System.out.println("In-place transition / fall-facing / source poses / Miquella timing checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--phase-gravity-crash")) {
            phaseGravityCrashChecks();
            System.out.println("Repaired-pose capsule crash / name timing / leap gravity checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--pose-column-repairs")) {
            holyColumnChecks();grabPresentationChecks();meteorLandingChecks();targetedPoseRepairChecks();
            System.out.println("Targeted pose / paired grab / holy column / outer starfall warning checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--arena-timing-range")) {
            arenaTimingRangeChecks();phaseTransitionChecks();
            System.out.println("Early starfall warning / arena entry / range scale / gravity fades / faster cinematic checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--holy-columns")) {
            holyColumnChecks();
            System.out.println("Holy profiles / two-stage decay / delayed halos and current config checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--grab-presentation")) {
            grabPresentationChecks();
            System.out.println("Grab local rotation / connected skin and charm material checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--starfall-position")) {
            starfallPositionChecks();
            System.out.println("Starfall centre landing / recovery and shared rig offset checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--transition-teleport")) {
            transitionTeleportChecks();
            System.out.println("Transition gate/back light and instant handoff checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--starfall-follow")) {
            starfallFollowChecks();
            System.out.println("Starfall clone/body shared-clock checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--state-transition")) {
            controllerChecks(PromisedConsortSourceAssets.bank());phaseTransitionChecks();
            System.out.println("Controller handoff / cinematic poses and beats passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--meteor-landing")) {
            meteorLandingChecks();
            System.out.println("Gravity meteor landing checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--mechanics")) {
            trajectoryOnceChecks();presentationPolishChecks();projectileBearingChecks();dashContactChecks();
            System.out.println("Meteor / timed contacts / launch bearing checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--recovery-effects")) {
            recoveryEffectsChecks();trajectoryOnceChecks();
            System.out.println("Recovery pose / holy fade / segment contact checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--presentation-polish")) {
            presentationPolishChecks();controllerChecks(PromisedConsortSourceAssets.bank());
            System.out.println("Meteor threshold / bounded landing / flat warnings / animation completion checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--combat-fixes")) {
            combatFixChecks();arenaPolishChecks();System.out.println("Meteor / ranged / clone contact checks passed: "+checks+"; no world launched.");return;
        }
        if(args.length>0 && args[0].equals("--arena-polish")) {
            arenaPolishChecks();System.out.println("Clone targeting / current config checks passed: "+checks+" checks; no Minecraft world launched.");return;
        }
        if(args.length>0 && args[0].equals("--trajectory-once")) {
            trajectoryOnceChecks();System.out.println("Trajectory segment single-contact checks passed: "+checks+" checks; no Minecraft world launched.");return;
        }
        if(args.length>0 && args[0].equals("--ground-effects")) {
            groundEffectsChecks();System.out.println("Ground areas / effects / crash persistence checks passed: "+checks+" checks; no Minecraft world launched.");return;
        }
        if(args.length>0 && (args[0].equals("--audio") || args[0].equals("--audio-export"))) {
            audioChecks(args[0].equals("--audio-export"));
            System.out.println("Source audio checks passed: "+checks+" checks; no Minecraft world launched.");return;
        }
        if(args.length>0 && args[0].equals("--incoming-performance")) {
            incomingPerformanceChecks();
            System.out.println("Incoming/ranged/FXR checks passed: "+checks+" checks; no Minecraft world launched.");return;
        }
        if(args.length>0 && args[0].equals("--priority")) {
            priorityChecks();
            System.out.println("Source priority fixes passed: "+checks+" checks; no Minecraft world launched.");return;
        }
        if(args.length>0 && args[0].equals("--execution")) {
            executionChecks(Path.of(args[1]));
            System.out.println("Source execution checks passed: "+checks+" checks; no Minecraft world launched.");return;
        }
        if (args.length>0 && args[0].equals("--playback")) {
            playbackChecks(Path.of(args[1]));
            System.out.println("Source playback checks passed: "+checks+" checks; no Minecraft world launched.");
            return;
        }
        PromisedConsortSourceBank bank;
        try (Reader input=Files.newBufferedReader(Path.of(args[0]),StandardCharsets.UTF_8)) {
            bank=PromisedConsortSourceBank.load(input);
        }
        check(bank.clips().size()==81,"81 distinct TAE contracts");
        check(bank.requireClip(20012).hkxId()==4101,"TAE import remains distinct from its HKX pose");
        check(!bank.clips().containsKey(3027) && !bank.clips().containsKey(3029),"No invented missing source states");
        sessionChecks(bank);
        controllerChecks(bank);
        attachmentChecks(Path.of(args[0]).getParent().getParent());
        hitVolumeChecks(Path.of(args[0]).getParent().getParent(),bank);
        var bloodflame = new Cursor(bank.requireClip(3014),new Actor(5,0,-1,3014,3014,412)).advance(0);
        check(bloodflame.stream().anyMatch(c->c.event().index()==52 && c.event().startMicros()<0),"Original negative pre-roll is preserved and activated at zero");
        for (var clip:bank.clips().values()) {
            var actor=new Actor(9,0,-1,clip.taeId(),clip.hkxId(),413);
            var cursor=new Cursor(clip,actor);
            var all=cursor.advance(20_000_000L);
            check(new HashSet<>(all.stream().map(Crossing::identity).toList()).size()==all.size(),"Original edges are unique");
            check(cursor.advance(20_000_000L).isEmpty(),"Same time cannot replay edges");
            check(new Cursor(clip,cursor.save()).advance(20_000_000L).isEmpty(),"Restore cannot replay edges");
        }
        Clip meteor=bank.requireClip(3017);
        Cursor meteors=new Cursor(meteor,new Actor(2,1,-1,3017,3017,413));
        meteors.advance(5_000_000);
        var launch=meteors.advance(5_200_000).stream().filter(c->c.identity().edge()==Edge.ENTER
                && c.event().type()==2 && c.event().referenceId()==265).toList();
        check(launch.size()==8,"All eight meteor launches survive a skipped service tick");
        Clip stomp=bank.requireClip(3009);
        for (int phase:List.of(412,413)) {
            var edges=new Cursor(stomp,new Actor(3,0,-1,3009,3009,phase)).advance(2_000_000);
            check(edges.stream().anyMatch(e->e.event().referenceId()==(phase==412?190:191)),"Correct phase-specific stomp");
            check(edges.stream().noneMatch(e->e.event().referenceId()==(phase==412?191:190)),"Wrong phase stomp excluded");
        }
        Clip test=new Clip(1,2,200_000,List.of(new Event(0,1,0,150_000,0,100),
                new Event(1,2,25_000,26_000,0,101),new Event(2,2,25_000,26_000,0,101)));
        Cursor cursor=new Cursor(test,new Actor(0,0,-1,1,2,413));
        check(cursor.advance(0).size()==1,"Frame-zero edge fires once");
        var step=cursor.advance(50_000);
        check(step.size()==4,"Two complete narrow spans in one tick are preserved");
        check(step.get(0).event().index()==1 && step.get(1).event().index()==2,"Equal-time source order is stable");
        cursor=new Cursor(test,cursor.save());
        check(cursor.activeSpans().size()==1,"Restored attack window remains active");
        check(cursor.cancel().size()==1 && cursor.cancel().isEmpty(),"Cancellation cleans the active span once");
        check(new Cursor(test,cursor.save()).advance(100_000).isEmpty(),"Cancelled cursor stays cancelled after restore");
        Clock clock=new Clock(100,0,1);
        check(clock.timeAt(101,.5)==75_000,"One server clock includes partial ticks");
        check(new Clock(100,20_000,2).timeAt(101,0)==120_000,"Configured speed advances the same source clock");
        check(clock.poseSecondsAt(110,0,test)==.2,"Pose sampling clamps without discarding late TAE metadata");
        int actors=0;
        for(var chain:bank.cloneChains()) for(var cue:chain.actors()) {
            actors++;
            Clip clone=bank.requireClip(cue.taeId());
            Actor actor=cue.actor(6,2,413);
            check(actor.taeId()!=chain.parentTaeId(),"Clone owns its source clip, never the parent action pose");
            var edges=new Cursor(clone,actor).advance(1_000_000);
            check(edges.stream().allMatch(c->c.identity().actor().slot()==cue.slot()),"Slot survives independent contact events");
            check(!clone.animationClip().equals(bank.requireClip(chain.parentTaeId()).animationClip()),"Independent clone HKX selection");
        }
        check(actors==23,"Four/three/four-slot source clone schedules");
        checkAi(bank);
        if (args.length>1) poseChecks(Path.of(args[1]));
        System.out.println("SourceTimelineCheck passed: "+checks+" checks; no Minecraft world launched.");
    }

    private static void grabLightStarfallChecks() {
        for(double yaw:new double[]{0,45,90,179,-179}) {
            double radians=Math.toRadians(yaw);Vec3 forward=new Vec3(-Math.sin(radians),0,Math.cos(radians)),right=new Vec3(forward.z,0,-forward.x);
            Vec3 from=new Vec3(15,20,-30),to=from.add(forward.scale(12));
            Vec3 middle=from.add(forward.scale(6));AABB target=new AABB(middle.add(-.3,0,-.3),middle.add(.3,1.8,.3));
            check(PromisedConsortSourceGrabMotion.contacts(from,to,yaw,4,3,7,10,target),"A player halfway down the dash is captured at yaw "+yaw);
            check(!PromisedConsortSourceGrabMotion.contacts(to,to,yaw,4,3,7,10,target),"Endpoint-only capture misses this player at yaw "+yaw);
            check(PromisedConsortSourceGrabMotion.bounds(from,to,4,3,7,10).intersects(target),"Broad phase retains swept front contacts");
            for(Vec3 outside:List.of(from.subtract(forward.scale(2)),middle.add(right.scale(3)))) {
                AABB box=new AABB(outside.add(-.3,0,-.3),outside.add(.3,1.8,.3));
                check(!PromisedConsortSourceGrabMotion.contacts(from,to,yaw,4,3,7,10,box),"Rear and side regions cannot capture");
            }
            AABB above=target.move(0,9.5,0),below=target.move(0,-8,0),tooHigh=target.move(0,11,0),tooLow=target.move(0,-10,0);
            check(PromisedConsortSourceGrabMotion.contacts(from,to,yaw,4,3,7,10,above),"Expanded grab height includes upper platforms");
            check(PromisedConsortSourceGrabMotion.contacts(from,to,yaw,4,3,7,10,below),"Player box overlapping the lower boundary is captured");
            check(!PromisedConsortSourceGrabMotion.contacts(from,to,yaw,4,3,7,10,tooHigh),"Grab above its expanded height is rejected");
            check(!PromisedConsortSourceGrabMotion.contacts(from,to,yaw,4,3,7,10,tooLow),"Grab below its expanded height is rejected");
        }
        check(PromisedConsortSourceGrabMotion.contacts(Vec3.ZERO,Vec3.ZERO,0,4,3,1,4,new AABB(1.45,0,1,2,1.8,2)),"Bounding-box contact captures even when player center lies outside the front width");
        check(!PromisedConsortSourceGrabMotion.contacts(Vec3.ZERO,new Vec3(12,0,12),0,4,3,1,4,new AABB(-1,0,14,0,1.8,15)),"Diagonal sweep does not capture empty corners of its broad AABB");
        Vec3 capture=new Vec3(1,4,2),floor=new Vec3(2,4,3);
        check(PromisedConsortSourceGrabMotion.position(capture,floor,0).equals(capture),"Lift begins at captured feet without a teleport");
        Vec3 peak=floor.add(0,PromisedConsortSourceGrabMotion.LIFT_HEIGHT,0);
        for(long time:new long[]{800_000,1_000_000,2_000_000,6_033_333,8_866_667})
            check(PromisedConsortSourceGrabMotion.position(capture,floor,time).equals(peak),"Held body is completely stable at "+time);
        check(PromisedConsortSourceGrabMotion.position(capture,floor,PromisedConsortSourceGrabMotion.RELEASE).equals(floor),"Release finishes with feet at the holding floor");
        Vec3 hostStart=new Vec3(0,4,0),hostNow=hostStart.add(0,.5,3);
        for(long time:new long[]{0,350_000,800_000,6_033_333,8_866_667,PromisedConsortSourceGrabMotion.RELEASE}) {
            Vec3 carried=PromisedConsortSourceGrabMotion.carriedPosition(capture,floor,time,hostStart,hostNow);
            check(carried.subtract(PromisedConsortSourceGrabMotion.position(capture,floor,time)).equals(hostNow.subtract(hostStart)),"The rigid player follows host translation without a separate bone oscillation");
        }
        double previous=capture.y;
        for(long time=0;time<=800_000;time+=50_000) {
            var point=PromisedConsortSourceGrabMotion.position(capture,floor,time);
            check(point.y>=previous && Double.isFinite(point.x+point.y+point.z),"Lift is finite and monotonic");previous=point.y;
        }
        for(long time=8_866_667;time<=PromisedConsortSourceGrabMotion.RELEASE;time+=50_000) {
            var point=PromisedConsortSourceGrabMotion.position(capture,floor,time);
            check(point.y<=previous && point.x==floor.x && point.z==floor.z,"Lowering preserves the rigid horizontal anchor");previous=point.y;
        }
        var grabWindow=PromisedConsortSourceAssets.bank().requireClip(3020).events().stream().filter(e->e.type()==1).findFirst().orElseThrow();
        check(PromisedConsortSourceGrabMotion.PATH_BEGIN<grabWindow.startMicros() && PromisedConsortSourceGrabMotion.PATH_END>grabWindow.endMicros(),"Capture covers the travelling dash rather than only the original endpoint event");
        var grabConfig=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var grabArea=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.configured(grabConfig,3020,19,new PromisedConsortSourcePose.Point(0,0,0),0);
        check(grabArea.shape()==com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.ShapeType.RECTANGLE && grabArea.width()>=3*grabConfig.range(3020),"Grab warning shares the actual frontal footprint");
        check(grabArea.contains(0,0,grabArea.length()) && !grabArea.contains(0,0,-1),"Grab warning covers the front and excludes the rear");
        starfallBiasChecks();
        var base=new PromisedConsortHolyColumns.Settings(12,114,28,8,.52,.65,.75,14,.16,12);
        var charge=base.withWidthScale(.12).limitedTo(28);
        check(charge.width()==1.44 && charge.height()==base.height(),"Restrained charge narrows the column but retains its full height");
        check(Math.abs(charge.columnTicks()-28)<1e-9 && charge.haloRadius()==1.68,"Charge span and halo match its pulse");
        for(double age:new double[]{0,10,28,33,36,40,48}) {
            var small=base.withWidthScale(.6);var fullPhase=PromisedConsortHolyColumns.envelope(base,age);var smallPhase=PromisedConsortHolyColumns.envelope(small,age);
            check(fullPhase.equals(smallPhase),"Width scaling retains two-stage fade and faint post-column halo");
        }
        greatLightChecks();
        var tail=new PromisedConsortSourceVisuals.InstanceState(null,-1,7,652263,21,1_000_000,2_100_000,false,new PromisedConsortSourcePose.Point(1,2,3),new PromisedConsortSourcePose.Point(0,1,0),-1,List.of(),3026);
        var saved=new PromisedConsortSourceVisuals.SavedState(7,List.of(tail));var gson=new com.google.gson.Gson();
        check(gson.fromJson(gson.toJson(saved),PromisedConsortSourceVisuals.SavedState.class).equals(saved),"Light role retains its source identity after its actor disappears and through save/restore");
    }

    private static void greatLightChecks() {
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var timing=PromisedConsortGreatLight.timing(config);Vec3 floor=new Vec3(31,74,-58);
        check(timing.equals(new PromisedConsortGreatLight.Timing(1_000_000,3_360_000,1_100_000,400_000,200_000)),"Current cast has one second of warning, 3.36 seconds of growth, 1.1 seconds full and 0.6 seconds of small columns");
        check(PromisedConsortGreatLight.maximumRadius(config)==33.25,"Maximum main radius is 175% of the previous 19-block footprint");
        check(Math.abs(4.2/(timing.grow()/1_000_000.0)-1.25)<1e-10,"Expansion progress is 125% of the previous speed");
        check(!PromisedConsortGreatLight.sample(config,-1).visible(),"Cast cannot appear before its birth");
        var rise=PromisedConsortGreatLight.sample(config,0);
        check(rise.stage()==PromisedConsortGreatLight.Stage.RISE && !rise.damaging() && rise.warningRadius()>0,"Ascent begins with a small non-damaging ground warning");
        var lateRise=PromisedConsortGreatLight.sample(config,timing.rise()-1);
        check(lateRise.warningRadius()>rise.warningRadius() && !lateRise.damaging(),"Ground warning expands before the column appears");
        double previous=0;
        for(long at=timing.rise();at<timing.rise()+timing.grow();at+=100_000) {
            var phase=PromisedConsortGreatLight.sample(config,at);
            check(phase.stage()==PromisedConsortGreatLight.Stage.GROW && phase.radius()>=previous,"One column grows monotonically instead of firing separate pulses");
            check(phase.warningRadius()>=phase.radius() && phase.height()==114 && phase.damaging(),"Warning encloses the current tall, damaging column");
            check(phase.contains(floor,floor.add(phase.radius()*.99,0,0)) && !phase.contains(floor,floor.add(phase.radius()+.01,0,0)),"Damage follows the currently visible width");
            previous=phase.radius();
        }
        var full=PromisedConsortGreatLight.sample(config,timing.rise()+timing.grow());
        check(full.stage()==PromisedConsortGreatLight.Stage.FULL && full.radius()==33.25 && full.warningRadius()==33.25,"Column reaches its exact full radius");
        check(PromisedConsortGreatLight.sample(config,timing.mainEnd()-1).stage()==PromisedConsortGreatLight.Stage.FULL,"Main column maintains full size until its own end");
        check(full.contains(floor,floor.add(33.24,100,0)) && !full.contains(floor,floor.add(33.26,0,0))
                && !full.contains(floor,floor.add(0,114.01,0)),"Cylinder damage has horizontal and vertical bounds");
        check(!PromisedConsortGreatLight.sample(config,timing.mainEnd()).damaging(),"Main column stops damage while the last rain columns finish");
        long warning=PromisedConsortGreatLight.rainWarning(config);
        var small=PromisedConsortGreatLight.rainSample(config,warning);
        check(small.radius()==1.75 && small.height()==30 && small.attack()==5220910 && small.damaging(),"Falling columns deal configured holy damage on landing");
        check(!PromisedConsortGreatLight.rainSample(config,warning-1).damaging(),"Airborne warning cannot damage early");
        check(PromisedConsortGreatLight.rainAltitude(config,0)==30 && PromisedConsortGreatLight.rainAltitude(config,warning)==0,"Falling column reaches its displayed floor at damage activation");
        check(small.contains(floor,floor.add(1.74,20,0)) && !small.contains(floor,floor.add(1.76,0,0)),"Rain damage matches its visible radius");
        check(PromisedConsortGreatLight.rainSample(config,warning+timing.smallHold()+100_000).alpha()<small.alpha(),"Rain fades after its full-opacity hold");
        check(!PromisedConsortGreatLight.rainSample(config,PromisedConsortGreatLight.rainDuration(config)).visible(),"Rain stops damage and visuals together");
        check(config.number("entries.act14.rain_tracking_chance")==.1,"Rain defaults to a 10% tracking chance");
        check(PromisedConsortGreatLight.withinMaximum(config,floor,floor.add(33.25,4,0)) && !PromisedConsortGreatLight.withinMaximum(config,floor,floor.add(33.26,0,0)),"Tracking only includes players inside the full cast radius");
        var seen=new HashSet<Vec3>();
        for(int i=0;i<100;i++) {
            Vec3 point=PromisedConsortGreatLight.randomLanding(floor,33.25,small.radius(),i/100.0,(i+.5)/100.0);
            check(point.subtract(floor).horizontalDistance()+small.radius()<=33.25+1e-9,"Random rain stays within the full footprint");seen.add(point);
        }
        check(seen.size()==100,"Rain uses varied positions rather than fixed rings");
        for(Vec3 player:List.of(floor,floor.add(20,12,0),floor.add(33.25,0,0))) {
            var nearby=new HashSet<Vec3>();
            for(int i=0;i<32;i++) {
                Vec3 point=PromisedConsortGreatLight.nearbyRainLanding(floor,player,33.25,small.radius(),i/32.0,(i+.5)/32.0);
                double distance=point.subtract(player).horizontalDistance();
                check(distance>=2.5-1e-8 && distance<=5+1e-8,"Tracked rain lands 2.5–5 blocks around the player");
                check(!small.contains(point,player) && point.subtract(floor).horizontalDistance()+small.radius()<=33.25+1e-8,
                        "Nearby rain neither centers on stationary players nor extends beyond the cast");
                nearby.add(point);
                Vec3 offset=point.subtract(player).multiply(1,0,1);
                check(PromisedConsortGreatLight.trackRain(config,floor,point,player.add(offset),0,warning).distanceTo(point)<1e-8,
                        "A stationary player keeps the chosen random offset throughout the warning");
            }
            check(nearby.size()>20,"Around-player rain retains a varied scatter");
        }
        Vec3 trackedPlayer=floor.add(20,12,0);
        Vec3 step=PromisedConsortGreatLight.trackRain(config,floor,floor,trackedPlayer,0,50_000);
        check(Math.abs(step.x-floor.x-.05)<1e-9 && step.y==floor.y,"Rain corrects only 0.05 blocks per source tick without following target height");
        Vec3 catchup=PromisedConsortGreatLight.trackRain(config,floor,floor,trackedPlayer,0,warning+2_000_000);
        check(Math.abs(catchup.subtract(floor).horizontalDistance()-.4)<1e-9,"Delayed ticks cannot add tracking time after the 0.4 second warning");
        Vec3 stepped=floor;
        for(long at=50_000;at<=warning;at+=50_000) stepped=PromisedConsortGreatLight.trackRain(config,floor,stepped,trackedPlayer,at-50_000,at);
        check(stepped.distanceTo(catchup)<1e-9,"Tracking strength is independent of tick subdivision");
        check(PromisedConsortGreatLight.trackRain(config,floor,stepped,trackedPlayer,warning,warning+50_000).equals(stepped),"Impact locks the landing point");
        check(PromisedConsortGreatLight.trackRain(config,floor,floor,floor.add(.01,8,0),0,50_000).equals(floor.add(.01,0,0)),"Slow tracking does not overshoot nearby players");
        check(PromisedConsortGreatLight.trackRain(config,floor,floor,trackedPlayer,50_000,50_000).equals(floor),"Zero elapsed time cannot move rain");
        Vec3 evade=floor;
        for(long at=50_000;at<=warning;at+=50_000) evade=PromisedConsortGreatLight.trackRain(config,floor,evade,floor.add(5.6*at/1_000_000.0,0,0),at-50_000,at);
        check(!small.contains(evade,floor.add(5.6*warning/1_000_000.0,0,0)),"A sprinting player can leave the tracked column before impact");
        var gone=PromisedConsortGreatLight.sample(config,timing.end());
        check(!gone.visible() && !gone.damaging() && !gone.contains(floor,floor),"No visual or damage remains at the exact end");
        var actor=new Actor(88,0,-1,3026,3026,413);var target=java.util.UUID.randomUUID();
        var contacts=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSegmentHits();
        long immunity=Math.round(config.number("hit_detection.segment_immunity_ticks")*50_000);int pulses=0;
        for(long now=timing.rise();now<timing.mainEnd();now+=50_000) {
            if(PromisedConsortGreatLight.sample(config,now).contains(floor,floor) && contacts.claim(actor,target,now,immunity)) pulses++;
        }
        check(pulses==9,"Standing in the main column receives repeated damage at the shared ten-tick interval");
        check(PromisedConsortGreatLight.randomLanding(floor,1,1,.7,.8).equals(floor),"Tiny configured footprints safely collapse to the center");
        var numbers=new java.util.HashMap<>(config.numbers());numbers.put("animations.a3026.recovery_ticks",config.number("animations.a3026.recovery_ticks")*2);
        var retimed=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(numbers,config.flags());
        for(double speed:new double[]{1,2}) {
            var clock=new PromisedConsortSourcePlayback(actor,10_000_000,speed,0,retimed.warp(3026));
            long born=clock.worldAtSource(350_000),sourceBorn=clock.sourceMicros(born);
            for(long elapsed:new long[]{0,500_000,1_100_000,3_000_000,5_500_000,6_400_000,6_900_000}) {
                long world=clock.worldAtSource(sourceBorn+elapsed);
                check(Math.abs(clock.sourceMicros(world)-sourceBorn-elapsed)<=2,"Retimed animation and cast phases share one reversible clock");
            }
            check(PromisedConsortSourcePlayback.decode(clock.encode()).equals(clock),"Synced cast clock retains action speed and configured timing");
            var point=new PromisedConsortSourcePose.Point(floor.x,floor.y,floor.z);
            var state=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceProjectiles.BulletState(9,born,actor,12,205220316,
                    new PromisedConsortSourcePose.Point(0,1,0),point,new PromisedConsortSourcePose.Point(0,0,0),born,0,java.util.Map.of(),java.util.Map.of(),0,true,
                    com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceClockState.capture(clock,born),target,new PromisedConsortSourcePose.Point(3,0,-2));
            var gson=new com.google.gson.Gson();
            check(gson.fromJson(gson.toJson(state),state.getClass()).equals(state),"Current projectile save preserves cast identity and source progress without configured time mapping");
            long shift=7_000_000;var shifted=new PromisedConsortSourcePlayback(actor,clock.startWorldMicros()+shift,speed,0,clock.warp());
            long mid=clock.worldAtSource(sourceBorn+3_000_000);
            check(shifted.sourceMicros(mid+shift)-shifted.sourceMicros(born+shift)==clock.sourceMicros(mid)-sourceBorn,"Reload shifts world time without restarting column growth");
        }
        var flags=new java.util.HashMap<>(config.flags());flags.put("hit_detection.simple_ranges",!config.flag("hit_detection.simple_ranges"));
        var alternate=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(config.numbers(),flags);
        check(PromisedConsortGreatLight.sample(alternate,3_000_000).equals(PromisedConsortGreatLight.sample(config,3_000_000)),"Both collision modes share the displayed cylinder");
        numbers=new java.util.HashMap<>(config.numbers());
        for(int id:new int[]{205220310,205220311,205220312,205220316,205220317}) numbers.put("projectiles.a"+id+".life",0.0);
        var disabled=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(numbers,config.flags());
        check(!PromisedConsortGreatLight.sample(disabled,0).visible(),"Zero phase lengths safely skip the entire cast");
    }

    private static void starfallBiasChecks() {
        Vec3 center=new Vec3(10,100,-20);
        check(PromisedConsortSourceLanding.starfallCenter(center,null,14).equals(center),"No target retains arena center");
        check(PromisedConsortSourceLanding.starfallCenter(center,new Vec3(18,160,-14),14).equals(new Vec3(16,100,-15.5)),"Starfall takes 75% of the horizontal offset without inheriting platform height");
        for(double yaw:new double[]{0,45,90,180,270}) for(double distance:new double[]{0,8,28,40,200}) {
            double radians=Math.toRadians(yaw);Vec3 offset=new Vec3(Math.cos(radians)*distance,0,Math.sin(radians)*distance);
            Vec3 landing=PromisedConsortSourceLanding.starfallCenter(center,center.add(offset),14);
            check(Math.abs(landing.subtract(center).horizontalDistance()-Math.min(distance*.75,14))<1e-9,"Player bias is capped in every arena direction");
            check(landing.y==center.y,"Starfall height remains the arena floor basis");
        }
        check(PromisedConsortSourceLanding.starfallCenter(center,center.add(200,0,0),0).equals(center),"No safe offset leaves starfall at arena center");
        double maximum=PromisedConsortSourceLanding.starfallOffsetLimit(68,33,3);
        check(maximum==32.5 && PromisedConsortSourceLanding.starfallCenter(center,center.add(40,0,0),maximum).x-center.x==30,"Expanded arena permits an outer landing beyond the previous 35% cap");
        check(PromisedConsortSourceLanding.starfallOffsetLimit(20,33,3)==0,"An oversized blast retains the arena center");
    }
    private static void grabDamageChecks() throws Exception {
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.damage(config,false).evaluate(24)==68,"First grab deals 20 plus 200% attack damage");
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.damage(config,true).evaluate(24)==136,"Repeated charm doubles the entire base damage");
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.damage(config,true).evaluate(0)==40,"The repeated grab doubles flat damage as well as the attack component");
        var numbers=new java.util.HashMap<>(config.numbers());numbers.put("grab.damage.flat",12.0);numbers.put("grab.damage.attack_ratio",3.0);
        var edited=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(numbers,config.flags());
        var restored=edited;
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.damage(restored,false).evaluate(24)==84
                && com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.damage(restored,true).evaluate(24)==168,"Custom base terms persist and are doubled together on repeated charm");
        for(boolean instantKill:new boolean[]{false,true}) for(boolean atCapture:new boolean[]{false,true}) for(boolean stillCharmed:new boolean[]{false,true}) {
            check(!com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.damageDue(9_333_332,false),"No grab damage before the paired damage gate");
            boolean resolved=false;int damage=0,kills=0;double attempted=0;
            for(long at:new long[]{9_333_333,9_333_334,9_666_667,10_000_000}) {
                if(!com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.damageDue(at,resolved))continue;
                resolved=true;
                if(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.instantKill(instantKill,atCapture,stillCharmed)) kills++;
                else {damage++;attempted=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.damage(config,atCapture && stillCharmed).evaluate(24);}
            }
            boolean lethal=instantKill && atCapture && stillCharmed;
            check(kills==(lethal?1:0) && damage==(lethal?0:1),"Every completed grab resolves once, with instant death restricted to prior charm");
            if(!lethal)check(attempted==(atCapture && stillCharmed?136:68),"First charm added during a grab keeps base damage; existing charm doubles it");
        }
        var spec=com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig.SPEC;
        for(String key:List.of("flat","attack_ratio")) {
            var value=(net.neoforged.neoforge.common.ModConfigSpec.ValueSpec)spec.getSpec().getRaw("promised_consort.skills.grab.damage."+key);
            check(value!=null && value.getDefault().equals(config.number("grab.damage."+key)) && !value.test(-1.0),"Native common config exposes the current nonnegative base grab damage terms");
        }
    }
    private static void grabComboPolishChecks() throws Exception {
        grabDamageChecks();
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var bank=PromisedConsortSourceAssets.bank();
        for(int id:new int[]{4100,20012,3033,3034,3035,3036}) {
            var clip=bank.requireClip(id);var actor=new Actor(77,0,-1,id,clip.hkxId(),413);
            var playback=new PromisedConsortSourcePlayback(actor,1_000_000,1,0,config.warp(id));
            check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourcePresentation.explicitModelPose(playback),"Paired throw and every combo segment use explicit numeric model sampling");
            var model=PromisedConsortSourceAssets.modelPose(playback.poseId());
            var doc=com.google.gson.JsonParser.parseString(Files.readString(asset(PromisedConsortSourceAssets.animationResource(playback.poseId())))).getAsJsonObject();
            var tracks=doc.getAsJsonObject("animations").getAsJsonObject(playback.animationClip()).getAsJsonObject("bones");
            for(String bone:List.of("frame_000","frame_007","frame_008","frame_054","mesh_skin_body_00_01")) {
                if(!tracks.has(bone)) continue;
                var channels=tracks.getAsJsonObject(bone);var local=model.sample(bone,0);
                if(channels.has("rotation")) {
                    var expected=channels.getAsJsonObject("rotation").entrySet().iterator().next().getValue().getAsJsonArray();
                    check(Math.abs(local.rotation().x()-expected.get(0).getAsDouble())<1e-8,"First model frame preserves authored rotation rather than an inherited segment");
                }
                if(!channels.has("scale")) check(local.scale().equals(new PromisedConsortSourcePose.Point(1,1,1)),"Unkeyed scale is reset to neutral and cannot hide the model");
            }
            for(double fraction:new double[]{.125,.5,.875}) {
                long source=(long)(clip.durationMicros()*fraction),world=playback.worldAtSource(source);
                long sampled=Math.round(playback.animationTicks(world/50_000L,(world%50_000L)/50_000.0)*50_000);
                check(Math.abs(sampled-source)<=2,"Partial-frame render pose follows the actor's retimed source clock");
                var transform=model.sample("frame_007",sampled);
                check(transform!=null && transform.scale().equals(new PromisedConsortSourcePose.Point(1,1,1)),"Body root retains unit scale throughout the throw/combo");
            }
            var sourcePose=PromisedConsortSourceAssets.pose(playback.poseId());
            var previous=sourcePose.sample(0).joint(54);
            // The light-speed opening crosses substantial distance within a
            // 60 Hz frame. Resolve the source path at 120 Hz before judging a reset.
            for(long at=8_333;at<=clip.durationMicros();at+=8_333) {
                var next=sourcePose.sample(at).joint(54);
                check(pointDistanceSquared(previous,next)<.25,"Core body remains continuous while the blades retain their authored power: "+id);
                previous=next;
            }
            var preview=new PromisedConsortSourcePlayback(new Actor(1L<<60,0,-1,id,clip.hkxId(),413),0,1);
            check(!com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourcePresentation.explicitModelPose(preview),"Extracted source previews retain their original renderer path");
        }
    }
    private static void audioChecks(boolean exportOnly) throws Exception {
        var bank=PromisedConsortSourceAssets.bank();
        var counts=new java.util.EnumMap<com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortActionSoundPlan.Sound,Integer>(com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortActionSoundPlan.Sound.class);
        var report=new com.google.gson.JsonArray();long slowest=0;int slowestTae=0;
        for(var clip:bank.clips().values().stream().sorted(java.util.Comparator.comparingInt(Clip::taeId)).toList()) {
            long begin=System.nanoTime();var plan=exportOnly?com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSoundPlan.authorBindings(clip.taeId()):com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSoundPlan.bindings(clip.taeId());
            long elapsed=System.nanoTime()-begin;if(elapsed>slowest) {slowest=elapsed;slowestTae=clip.taeId();}
            if(!exportOnly) check(plan==com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSoundPlan.bindings(clip.taeId()),"Sound plan is cached per clip");
            var authored=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSoundPlan.authorBindings(clip.taeId());
            check(plan.keySet().equals(authored.keySet()),"Packaged sound indices match original animation export");
            for(var entry:plan.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).toList()) {
                var binding=entry.getValue();var cue=binding.cue();
                var original=authored.get(entry.getKey());
                check(binding.dummyId()==original.dummyId() && cue.sound()==original.cue().sound() && cue.volume()==original.cue().volume()
                        && cue.pitch()==original.cue().pitch(),"Baked sound profile matches current source blade motion");
                var event=clip.events().stream().filter(e->e.index()==entry.getKey()).findFirst().orElseThrow();
                check(event.type()==129 || event.type()==96 || event.type()==118 || event.type()==66,"Audio binding uses original event edge");
                check(Float.isFinite(cue.volume()) && cue.volume()>0 && cue.volume()<=1.05F && Float.isFinite(cue.pitch()) && cue.pitch()>=.5 && cue.pitch()<=2,"Finite authored audio mix: "+clip.taeId()+"/"+event.index());
                if(binding.dummyId()>=0) check(!PromisedConsortSourceAssets.attachments().require(binding.dummyId()).isEmpty(),"Animated sound emitter exists");
                counts.merge(cue.sound(),1,Integer::sum);
                var row=new com.google.gson.JsonObject();row.addProperty("tae_id",clip.taeId());row.addProperty("event_index",event.index());row.addProperty("event_type",event.type());
                row.addProperty("start_micros",event.startMicros());row.addProperty("state_info",event.stateInfo());row.addProperty("sound",cue.sound().eventId());
                row.addProperty("dummy_id",binding.dummyId());row.addProperty("volume",cue.volume());row.addProperty("pitch",cue.pitch());row.addProperty("evidence",binding.evidence());report.add(row);
            }
            for(int phase:new int[]{412,413}) {
                var actor=new Actor(1,0,-1,clip.taeId(),clip.hkxId(),phase);var cursor=new Cursor(clip,actor);
                var notices=cursor.advance(clip.durationMicros()+1_000_000).stream().filter(c->c.identity().edge()==Edge.ENTER && plan.containsKey(c.event().index())).toList();
                check(notices.stream().allMatch(c->c.event().appliesTo(phase)),"Sound state follows original phase filter");
                check(notices.size()==new HashSet<>(notices.stream().map(Crossing::identity).toList()).size(),"Skipped audio frames produce unique cue identities");
                check(new Cursor(clip,cursor.save()).advance(clip.durationMicros()+1_000_000).isEmpty(),"Saved cursor does not replay sounds");
            }
        }
        var soundJson=com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/elder_bosses/sounds.json"))).getAsJsonObject();
        for(var sound:com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortActionSoundPlan.Sound.values()) {
            check(counts.getOrDefault(sound,0)>0,"Every old action timbre is integrated: "+sound);
            var name=soundJson.getAsJsonObject(sound.eventId()).getAsJsonArray("sounds").get(0).getAsJsonObject().get("name").getAsString().split(":",2)[1];
            byte[] bytes=Files.readAllBytes(Path.of("src/main/resources/assets/elder_bosses/sounds",name+".ogg"));
            check(bytes.length>1000 && new String(bytes,0,4,StandardCharsets.US_ASCII).equals("OggS"),"Registered legacy OGG is present: "+sound);
        }
        for(int id:new int[]{652200,652205,652222,652236,652263,652285,652286,652252,652253,652255,652256,652291,652292,652293})
            check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSoundPlan.projectile(id)!=null,"Visible projectile effect has audio: "+id);
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSoundPlan.projectile(-1)==null,"Invisible carrier does not duplicate its child sound");
        var actor=new Actor(9,0,2,20002,20002,413);var point=new PromisedConsortSourcePose.Point(0,0,0);
        var state=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceProjectiles.BulletState(1,0,actor,0,205220945,point,point,point,0,0,java.util.Map.of(),java.util.Map.of(),0,true,null,null,null);
        var gson=new com.google.gson.Gson();var restored=gson.fromJson(gson.toJson(state),state.getClass());
        check(restored.audioStarted() && restored.actor().equals(actor),"Bullet sound birth and clone identity survive saved state");
        var playback=new PromisedConsortSourcePlayback(new Actor(10,0,-1,3014,3014,412),0,1,0,new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeWarp(1_000_000,1_000_000,1_000_000,2_000_000,1_000_000,1_000_000));
        check(playback.worldAtSource(1_000_000)==2_000_000,"Audio notices use the same configured source warp as animations");
        var output=new com.google.gson.JsonObject();output.addProperty("schema_version",1);output.addProperty("adapter","existing project OGG to original TAE/FXR semantics; no original Wwise audio");
        output.addProperty("blade_profile_policy","original FK blade-root-relative direction at 16667us; existing authored mix formula; offline export only");
        output.addProperty("source_contract_sha256",java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of("src/main/resources/assets/elder_bosses/boss/promised_consort/source_contracts.json")))));
        output.add("event_bindings",report);
        Files.writeString(asset("boss/promised_consort/source_audio_bindings.json"),new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(output)+"\n");
        System.out.println("Audio events="+report.size()+" counts="+counts+"; slowest initial plan="+(slowest/1_000_000.0)+"ms tae="+slowestTae);
    }
    private static void rangedClassificationChecks() {
        var builder=new net.neoforged.neoforge.common.ModConfigSpec.Builder();
        new com.tonywww.elder_bosses.platforms.config.PromisedConsortConfigValues(builder);
        var spec=builder.build();
        for(String removed:List.of("damage_routing","resistance","source_multiplier","status"))
            check(spec.getSpec().get("promised_consort."+removed)==null,"Removed incoming adapter is not configurable: "+removed);
        net.neoforged.neoforge.common.ModConfigSpec.ValueSpec distance=spec.getSpec().get("promised_consort.targeting.ranged_damage_distance");
        check(distance!=null && ((Number)distance.getDefault()).doubleValue()==18,"Distant damage uses the18-block default");
        check(distance.test(12.0) && !distance.test(0.0) && !distance.test(-1.0),"Distance threshold accepts custom positive values only");
        var ranged=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortRangedConfig.defaults();
        check(ranged.enterDistance()==18,"Ranged mode entrance uses the18-block default");
        var beam=damageSource(Set.of("elder_bosses:magic"));
        check(!com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(beam,ranged,-1,18),"Unknown owner does not create a distant attack");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(beam,ranged,Math.nextDown(324.0),18),"Nearby beam remains near range");
        check(com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(beam,ranged,324,18),"Distant non-projectile damage is ranged at the threshold");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(beam,ranged,100,12),"Custom distance threshold is used");
        var projectile=damageSource(Set.of("minecraft:is_projectile"));
        check(!ranged.acceptOwnedProjectileEntity() && ranged.damageTypeTags().isEmpty(),"Projectiles and projectile tags are disabled by default");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(projectile,ranged,0,18),"A nearby projectile does not trigger ranged mode by default");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(projectile,ranged,-1,18),"An ownerless projectile does not trigger ranged mode by default");
        check(com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(projectile,ranged,324,18),"Distant projectile damage still triggers through attacker distance");
        var optIn=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortRangedConfig(true,18,5,100,80,1,80,60,100,1,true,List.of(),List.of(),List.of(),List.of());
        check(com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(projectile,optIn,0,18),"Explicit projectile opt-in restores nearby projectile classification");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(beam,optIn,0,18),"Projectile opt-in does not classify nearby non-projectile attacks");
        net.neoforged.neoforge.common.ModConfigSpec.ValueSpec toggle=spec.getSpec().get("promised_consort.ranged_counter.projectile_detection");
        check(toggle!=null && toggle.getDefault().equals(false) && toggle.test(true),"The main config exposes a disabled projectile opt-in");
        for(String excluded:List.of("non_ranged","forced_death","poison","wither","bleed_trigger","frost_trigger"))
            check(!com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.ranged(damageSource(Set.of("elder_bosses:"+excluded)),ranged,10000,18),"Distant passive/explicitly excluded damage does not trigger a reaction: "+excluded);
    }
    private static void incomingPerformanceChecks() {
        rangedClassificationChecks();
        var ffx=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.get();
        for(int id:List.of(652222,652252,652263,652285,652295)) for(var node:ffx.nodes(id)) {
            for(var action:node.actions()) {
                String name=action.get("name").getAsString();
                var original=node.actions().stream().filter(a->a.get("name").getAsString().equals(name)).findFirst().orElseThrow();
                check(node.action(name)==original,"Indexed action preserves original first-match priority");
            }
            var appearance=node.actions().stream().filter(a->a.get("appearance").getAsBoolean()).findFirst().orElse(null);
            check(node.appearance()==appearance,"Indexed appearance preserves source selection");
            var parents=ffx.nodes(id).stream().filter(p->p.path().endsWith("/Effects/0") && p.action("Appearance")==null
                    && node.path().startsWith(p.path().substring(0,p.path().length()-10)+"/Containers/")).toList();
            check(node.parents().equals(parents),"Cached parent transforms preserve source order");
            var sample=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.particle(node,.4,.7,12345);
            check(Double.isFinite(sample.x()+sample.y()+sample.z()+sample.gravity()),"Indexed emitter produces a finite trajectory");
        }
    }
    @SuppressWarnings("unchecked")
    private static net.minecraft.world.damagesource.DamageSource damageSource(Set<String> tags) {
        var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                com.tonywww.elder_bosses.platforms.PlatformResourceLocation.parse("minecraft:arrow"));
        var holder=(net.minecraft.core.Holder<net.minecraft.world.damagesource.DamageType>)java.lang.reflect.Proxy.newProxyInstance(
                SourceTimelineCheck.class.getClassLoader(),new Class[]{net.minecraft.core.Holder.class},(proxy,method,arguments)->switch(method.getName()) {
                    case "is" -> arguments[0] instanceof net.minecraft.tags.TagKey<?> tag ? tags.contains(tag.location().toString()) : arguments[0].equals(key);
                    case "unwrapKey" -> java.util.Optional.of(key);
                    case "value" -> new net.minecraft.world.damagesource.DamageType("test",0.1F);
                    case "kind" -> net.minecraft.core.Holder.Kind.REFERENCE;
                    case "isBound", "canSerializeIn" -> true;
                    case "tags" -> java.util.stream.Stream.empty();
                    case "toString" -> "incoming_check_source";
                    default -> null;
                });
        return new net.minecraft.world.damagesource.DamageSource(holder);
    }
    private static void recoveryEffectsChecks() throws Exception {
        var rig=com.google.gson.JsonParser.parseString(Files.readString(asset("boss/promised_consort/rig/source_bone_map.json"))).getAsJsonObject();
        var idle=PromisedConsortSourceAssets.pose(20).sample(0);
        for(int id:new int[]{3006,3025}) {
            var pose=PromisedConsortSourceAssets.pose(id);
            var end=pose.sample(PromisedConsortSourceAssets.bank().requireClip(id).durationMicros());
            double max=0;
            for(var value:rig.getAsJsonArray("bones")) {
                int index=value.getAsJsonObject().get("source_index").getAsInt();if(index==0) continue;
                var a=end.joint(index);var b=idle.joint(index);var root=end.joint(0);var rest=idle.joint(0);
                double x=a.x()-root.x()-b.x()+rest.x(),y=a.y()-root.y()-b.y()+rest.y(),z=a.z()-root.z()-b.z()+rest.z();
                max=Math.max(max,Math.sqrt(x*x+y*y+z*z));
            }
            check(max<.0001,"Terminal recovery matches idle joints: "+id+" error="+max);
        }
        double fadeIn=.15,fadeOut=.4,life=.7;
        double previous=0;
        for(int i=0;i<=10;i++) {
            double alpha=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.opacity(fadeIn*i/10,life,fadeIn,fadeOut);
            check(alpha>=previous && alpha<=1,"Holy fade in is bounded and monotonic");previous=alpha;
        }
        previous=1;
        for(int i=0;i<=10;i++) {
            double alpha=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.opacity(life-fadeOut+fadeOut*i/10,life,fadeIn,fadeOut);
            check(alpha<=previous && alpha>=0,"Holy fade out is bounded and monotonic");previous=alpha;
        }
        check(previous==0,"Holy effect is transparent at expiry");
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        check(defaults.number("hit_detection.trajectory_radius_multiplier")>1 && defaults.number("hit_detection.trajectory_hilt_extension")>0 && defaults.number("hit_detection.trajectory_arm_extension")>0,"Current defaults broaden sword and arm collision");
    }
    private static void trajectoryOnceChecks() {
        var hits=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSegmentHits();
        var actor=new Actor(12,0,-1,3002,3002,413);var player=new java.util.UUID(1,2);var otherPlayer=new java.util.UUID(1,3);
        long now=1_000_000,interval=500_000;
        check(hits.available(actor,player,now) && hits.claim(actor,player,now,interval),"First contact is allowed");
        // Separate windows, capsule samples and child bullet serials retain this same actor identity.
        for(int i=0;i<8;i++) check(!hits.available(actor,player,now+interval-1) && !hits.claim(actor,player,now+interval-1,interval),"All contacts share the immunity interval");
        check(hits.claim(actor,otherPlayer,now,interval),"Players have independent contact immunity");
        check(hits.expire(now+interval-1).isEmpty(),"Immunity is retained up to its boundary");
        check(hits.expire(now+interval).size()==2 && hits.claim(actor,player,now+interval,interval),"Same segment can hit again after half a second");
        var next=new Actor(12,1,-1,3003,3003,413);
        check(hits.nextSegment(next).size()==1 && hits.available(actor,player,now+interval),"Next segment removes old body immunity before timeout");
        check(hits.claim(next,player,now+interval,interval),"Next source segment can hit the same player");
        for(int slot=0;slot<4;slot++) {var clone=new Actor(12,0,slot,20002,20002,413);check(hits.claim(clone,player,now+interval,interval) && !hits.claim(clone,player,now+interval,interval),"Clone slots have independent timed immunity");}
        check(hits.claim(actor,player,now+interval,interval),"Old delayed projectile may contact after next-segment reset");
        var gson=new com.google.gson.Gson();var type=new com.google.gson.reflect.TypeToken<List<com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSegmentHits.Claim>>(){}.getType();
        List<com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSegmentHits.Claim> saved=gson.fromJson(gson.toJson(hits.save()),type);
        var restored=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSegmentHits();restored.restore(saved,2_000_000);
        check(!restored.claim(actor,player,now+interval+2_000_000,interval) && !restored.claim(next,player,now+interval+2_000_000,interval),"Save/restore shifts immunity to the resumed clock");
        // The body may have ended while its delayed bullets still carry the old actor.
        restored.retain(Set.of(actor,next));check(!restored.claim(actor,player,now+interval+2_000_000,interval),"Live delayed projectile retains timed contact immunity");
        check(restored.save().stream().allMatch(c->c.actor().equals(actor) || c.actor().equals(next)),"Finished actors are pruned");
        restored.retain(Set.of(next));check(restored.available(actor,player,now+interval+2_000_000) && !restored.available(next,player,now+interval+2_000_000),"Pruning one finished segment never resets the next");
        restored.clear();check(restored.save().isEmpty(),"Encounter cleanup releases all claims");
    }
    private static void projectileBearingChecks() {
        for(var direction:List.of(new net.minecraft.world.phys.Vec3(0,0,1),new net.minecraft.world.phys.Vec3(0,0,-1),new net.minecraft.world.phys.Vec3(1,0,0),new net.minecraft.world.phys.Vec3(-1,0,0))) {
            var down=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceProjectiles.launchDirection(direction,-30,-60);
            var up=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceProjectiles.launchDirection(direction,-30,30);
            check(Math.abs(down.y+Math.sin(Math.PI/3))<1e-8 && Math.abs(up.y-.5)<1e-8,"Local pitch stays up/down for each world facing");
            check(Math.abs(down.length()-1)<1e-8,"Launch bearing remains a unit vector");
            var yawed=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceProjectiles.launchDirection(direction,-30,0);
            check(Math.abs(yawed.dot(direction)-Math.cos(Math.PI/6))<1e-7,"Source horizontal angle is applied");
        }
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        check(defaults.flag("entries.act14.invulnerable"),"Light of Miquella defaults to invulnerable");
        check(defaults.number("hit_detection.segment_immunity_ticks")==10,"Default contact protection is half a second");
        check(defaults.flag("animations.a3028.targeted_landing") && defaults.flag("animations.a3032.targeted_landing"),"Dive and side dash retain mandatory target anchoring");
        check(defaults.number("projectiles.a205220400.flight_height")==1.4,"Holy ring remains at player contact height");
        check(defaults.number("projectiles.a205220950.shootAngleXZ")==-30,"Side dash preserves its source horizontal fan");
        check(defaults.number("visuals.meteor_size")==1.35 && !defaults.flag("grab.instant_kill_enabled"),"Source defaults match the current run preset");
    }
    private static void phaseGravityCrashChecks() {
        var bank=PromisedConsortSourceAssets.bank();var hits=PromisedConsortSourceAssets.hitVolumes();
        var origin=new PromisedConsortSourcePose.Point(0,64,0);var motion=new PromisedConsortSourceMotion.Displacement(0,0,0);
        int samples=0;
        for(int tae:new int[]{3013,3017,4100,20012}) {
            var clip=bank.requireClip(tae);
            for(int phase:new int[]{412,413}) {
                var playback=new PromisedConsortSourcePlayback(new Actor(1,0,-1,tae,clip.hkxId(),phase),0,1);
                check(PromisedConsortSourcePlayback.matchesSourcePose(clip.hkxId(),playback.poseId()),"Repair stays linked to its own original pose: "+tae);
                for(var event:clip.events()) if(event.type()==1 && event.appliesTo(phase)) {
                    for(long at:new long[]{event.startMicros(),(event.startMicros()+event.endMicros())/2,event.endMicros()-1}) {
                        for(int poseId:new int[]{playback.poseId(),clip.hkxId()}) {
                            var capsules=hits.capsules(tae,event.index(),PromisedConsortSourceAssets.attachments(),PromisedConsortSourceAssets.pose(poseId).sample(at),origin,motion,123);
                            check(!capsules.isEmpty(),"Live repaired and preview poses produce attack capsules: "+tae+" / "+phase+" / "+at);samples++;
                        }
                    }
                }
            }
        }
        check(samples>=18,"Exercises the actual attack sampling path from the crash report");
        var meteorAttack=bank.requireClip(3017).events().stream().filter(e->e.type()==1).findFirst().orElseThrow();
        boolean rejected=false;
        try {hits.capsules(3017,meteorAttack.index(),PromisedConsortSourceAssets.attachments(),PromisedConsortSourceAssets.pose(930013).sample(1_400_000),origin,motion,0);}
        catch(IllegalArgumentException expected) {rejected=true;}
        check(rejected,"An unrelated repaired animation is still rejected");
        phaseTwoNameChecks();
        for(int id:new int[]{652210,652229,652231,652235})
            check(PromisedConsortSourceFfx.gravitySkillIntensity(3015,id)==.6F,"Leap body, blades and impact are forty percent softer");
        check(PromisedConsortSourceFfx.gravitySkillIntensity(3017,652210)==1 && PromisedConsortSourceFfx.gravitySkillIntensity(3017,652285)==1,"Meteor gravity keeps its accepted intensity");
        check(PromisedConsortSourceFfx.gravitySkillIntensity(0,652235)==.6F,"Leap impact tail retains the reduced intensity");
        check(PromisedConsortSourceFfx.gravitySkillIntensity(3015,652295)==1,"Charm glyph is unaffected by the leap mix");
    }
    private static void targetedPoseRepairChecks() {
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var bank=PromisedConsortSourceAssets.bank();var idle=PromisedConsortSourceAssets.pose(20).sample(0);
        for(int tae:new int[]{3013,4100,20012}) {
            var clip=bank.requireClip(tae);var playback=new PromisedConsortSourcePlayback(new Actor(1,0,-1,tae,clip.hkxId(),413),0,1,0,config.warp(tae));
            var preview=new PromisedConsortSourcePlayback(new Actor(1L<<60,0,-1,tae,clip.hkxId(),413),0,1);
            check(preview.poseId()==clip.hkxId() && playback.poseId()!=clip.hkxId(),"Production repair preserves extracted previews: "+tae);
            if(tae!=3017) {
                var end=PromisedConsortSourceAssets.pose(playback.poseId()).sample(clip.durationMicros());
                for(int bone:new int[]{7,8,30,45,54,55,56,58,80,108,136,231}) {
                    var a=end.joint(bone);var ar=end.joint(0);var b=idle.joint(bone);var br=idle.joint(0);
                    check(pointDistanceSquared(a,new PromisedConsortSourcePose.Point(b.x()+ar.x()-br.x(),b.y()+ar.y()-br.y(),b.z()+ar.z()-br.z()))<1e-7,"Completed recovery matches idle: "+tae+" / "+bone);
                }
            }
        }
        check(PromisedConsortSourcePlayback.productionPose(3017)==3017,"Meteor uses its correctly decoded native clip without a pose join");
        for(double yaw:new double[]{0,90,210}) {
            double radians=Math.toRadians(yaw);var direction=new net.minecraft.world.phys.Vec3(Math.sin(radians),.8,Math.cos(radians)).normalize();
            var floor=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceProjectiles.lightCarrierDirection(3026,205220315,direction);
            var spread=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceProjectiles.lightCarrierDirection(3026,205220313,direction);
            check(floor.equals(new net.minecraft.world.phys.Vec3(0,-1,0)),"Small light carrier cannot drift horizontally at any facing");
            check(spread.y==0 && Math.abs(spread.length()-1)<1e-8,"Floor spread does not inherit a vertical pitch");
            check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceProjectiles.lightCarrierDirection(3017,205220315,direction).equals(direction),"Other attacks retain their launch direction");
        }
        var execution=PromisedConsortSourceExecutionData.get();double radius=0;
        for(int id:new int[]{205220441,205220442}) radius=Math.max(radius,
                com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceProjectiles.warningRadius(config,id,config.override("projectiles",id,execution.bullet(id)),3024));
        check(radius==33*config.range(3024),"Ascent warning includes the largest final starfall radius");
        var warp=config.warp(4100);long start=1_000_000;
        for(long gate:new long[]{100_000,6_033_333,9_333_333,9_666_667}) {
            long now=start+warp.gameAt(gate);
            check(Math.abs(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.pairedMicros(warp,start,now)-gate)<=1,"Paired player gates keep4100 time after host handoff");
        }
    }
    private static void holyColumnChecks() throws Exception {
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        check(config.numbers().keySet().stream().noneMatch(k->k.equals("visuals.holy_width_multiplier") || k.equals("visuals.holy_fade_in_ticks") || k.equals("visuals.holy_fade_out_ticks")),"Only the current holy schema is registered");
        var fxrs=com.google.gson.JsonParser.parseString(Files.readString(asset("boss/promised_consort/source_fxr_contracts.json"))).getAsJsonObject().getAsJsonArray("effects");
        int holy=0;
        for(var row:fxrs) {
            int id=row.getAsJsonObject().get("id").getAsInt();if(!PromisedConsortSourceFfx.isHoly(id)) continue;holy++;
            check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.PROFILES.contains(
                    com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.profile(id)),"Every holy FXR uses a configured column preset: "+id);
        }
        check(holy==32,"All 32 holy FXRs are covered");
        for(String name:com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.PROFILES) {
            var preset=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.settings(config,name);
            var first=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.envelope(preset,0);
            check(first.alpha()==.5 && first.scale()==1 && first.haloAlpha()==0,"Half opacity and full width at birth: "+name);
            check(preset.height()==config.number("visuals.holy_columns."+name+".height")*3,"Every column is twice its previously accepted height: "+name);
            check(preset.haloTicks()==config.number("visuals.holy_columns."+name+".halo_ticks")*.5,"Halo lifetime is halved: "+name);
            double alpha=1,scale=1;
            for(int step=1;step<20;step++) {
                var phase=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.envelope(preset,preset.columnTicks()*step/20);
                check(phase.alpha()<=alpha && phase.scale()<=scale && phase.haloAlpha()==0,"Column shrinks/fades monotonically without an early halo: "+name);
                alpha=phase.alpha();scale=phase.scale();
            }
            var boundary=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.envelope(preset,preset.slowTicks());
            check(Math.abs(boundary.alpha()-.5*preset.slowEndAlpha())<1e-9 && Math.abs(boundary.scale()-preset.slowEndScale())<1e-9,"No jump between slow and fast decay: "+name);
            check(preset.slowEndAlpha()/preset.fastTicks()>(1-preset.slowEndAlpha())/preset.slowTicks()
                    && preset.slowEndScale()/preset.fastTicks()>(1-preset.slowEndScale())/preset.slowTicks(),"Default second phase decays faster: "+name);
            var ring=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.envelope(preset,preset.columnTicks());
            check(ring.alpha()==0 && ring.scale()==0 && ring.haloAlpha()==.06,"Faint halo begins only after the column disappears: "+name);
            var gone=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.envelope(preset,preset.totalTicks());
            check(gone.alpha()==0 && gone.haloAlpha()==0,"Both effects disappear: "+name);
        }
        var numbers=new java.util.HashMap<>(config.numbers());numbers.put("visuals.holy_columns.impact.width",4.0);numbers.put("visuals.holy_columns.impact.fast_ticks",2.0);numbers.put("visuals.holy_columns.impact.halo_ticks",0.0);
        var edited=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(numbers,config.flags());
        var impact=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.settings(edited,"impact");
        check(impact.width()==4 && impact.fastTicks()==2,"An individual preset changes size and decay");
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.settings(edited,"weapon").equals(
                com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.settings(config,"weapon")),"Editing impact leaves weapon settings unchanged");
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.envelope(impact,impact.columnTicks()).haloAlpha()==0,"Zero halo duration cleanly disables the ring");
    }
    private static void arenaPolishChecks() throws Exception {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        check(defaults.number("visuals.meteor_size")==1.35,"Meteor display uses the current run preset");
        check(defaults.number("visuals.holy_columns.impact.width")==2,"Holy columns have an adjustable impact preset");
        check(!defaults.flag("grab.instant_kill_enabled"),"Current preset disables instant grab death");
        var flags=new java.util.HashMap<>(defaults.flags());flags.put("grab.instant_kill_enabled",false);
        var harmless=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(defaults.numbers(),flags);
        var builder=new net.neoforged.neoforge.common.ModConfigSpec.Builder();new com.tonywww.elder_bosses.platforms.config.PromisedConsortConfigValues(builder);var spec=builder.build();
        net.neoforged.neoforge.common.ModConfigSpec.ValueSpec death=spec.getSpec().get("promised_consort.encounter.rejoin_after_death");
        check(death.getDefault().equals(false),"Current preset disables encounter rejoin after death");
        net.neoforged.neoforge.common.ModConfigSpec.ValueSpec grab=spec.getSpec().get("promised_consort.skills.grab.instant_kill_enabled");
        check(grab!=null && grab.getDefault().equals(false),"Grab death switch belongs to the main common config");
        var bank=defaults.configure(PromisedConsortSourceAssets.bank());
        var zeroMotion=new PromisedConsortSourceMotion.Displacement(0,0,0);
        for(int id:new int[]{20002,20003,20004,20005,20006}) {
            var clip=bank.requireClip(id);var actor=new Actor(1,0,0,id,clip.hkxId(),413);
            var playback=new PromisedConsortSourcePlayback(actor,0,1,0,defaults.warp(id));
            var strike=clip.events().stream().filter(e->e.type()==1).findFirst().orElseThrow();
            long contact=playback.worldAtSource(strike.startMicros()),end=playback.worldAtSource(strike.endMicros());
            long begin=playback.worldAtSource(clip.events().stream().filter(e->e.type()==760).mapToLong(Event::startMicros).min().orElse(0));
            var origin=new net.minecraft.world.phys.Vec3(0,12,-24);
            var poseAtContact=PromisedConsortSourceAssets.pose(clip.hkxId());
            double sole=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.soleY(poseAtContact.sample(strike.startMicros()),poseAtContact.masterTranslationDelta(strike.startMicros()).y());
            var landing=new net.minecraft.world.phys.Vec3(0,-sole,-defaults.number(defaults.segment(id)+"target_standoff"));
            var correction=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.cloneCorrection(origin,playback.displacement(contact,0),landing);
            check(defaults.flag(defaults.segment(id)+"targeted_landing")== (id==20006),"Clone targeting matches current preset: "+id);
            check(origin.add(playback.displacement(contact,0)).add(correction).distanceToSqr(landing)<1e-15,"Airborne summon lands at corrected endpoint: "+id);
            var footprint=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.configured(defaults,id,strike.index(),
                    new PromisedConsortSourcePose.Point(0,64,landing.z),playback.yawAt(contact,0));
            check(footprint.contains(0,64,0),"Simple clone footprint hits the floor target: "+id);
            double closest=Double.POSITIVE_INFINITY;boolean hit=false;String nearest="";
            for(long at=contact;at<end;at+=2_500) {
                double amount=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.progress(at,begin,contact);
                var p=origin.add(playback.displacement(at,0)).add(correction.scale(amount));
                var master=PromisedConsortSourceAssets.pose(clip.hkxId()).masterTranslationDelta(playback.sourceMicros(at));
                double yaw=playback.yawAt(at,0),radians=Math.toRadians(yaw),sin=Math.sin(radians),cos=Math.cos(radians);
                var poseOrigin=new PromisedConsortSourcePose.Point(p.x-master.x()*cos-master.z()*sin,p.y-master.y(),p.z-master.x()*sin+master.z()*cos);
                var capsules=PromisedConsortSourceAssets.hitVolumes().capsules(id,strike.index(),PromisedConsortSourceAssets.attachments(),PromisedConsortSourceAssets.pose(clip.hkxId()).sample(playback.sourceMicros(at)),poseOrigin,zeroMotion,yaw);
                for(var c:capsules) {
                    double dist=PromisedConsortSourceCollision.distanceSquared(c.first(),c.second(),new PromisedConsortSourcePose.Point(-.3,0,-.3),new PromisedConsortSourcePose.Point(.3,1.8,.3));
                    double clearance=Math.sqrt(dist)-c.radius();if(clearance<closest) {closest=clearance;nearest=c.first()+" -> "+c.second();}hit|=dist<=c.radius()*c.radius();
                }
            }
            System.out.println("Clone "+id+": hit="+hit+"; sole="+sole+"; closest clearance="+closest+"; capsule "+nearest);
            check(hit,"Corrected original clone capsules reach the player: "+id+"; closest clearance="+closest);
        }
    }
    private static void presentationPolishChecks() {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        check(defaults.number("entries.act21.cooldown_ticks")==1200,"Current run preset repeats after a sixty-second cooldown");
        long once=com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorReadyAt("once",100,0);
        check(once==Long.MAX_VALUE,"Once mode closes the release gate");
        check(com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorReadyAt("cooldown_forced",100,0)==Long.MAX_VALUE,"Zero cooldown cannot cause an immediate repetition loop");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorAvailable(true,false,true,10000,once),"Completed meteor cannot repeatedly select itself");
        long repeat=com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorReadyAt("cooldown_forced",100,1200);
        check(repeat==1300,"Repeat cooldown starts after completion");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorAvailable(true,false,true,1299,repeat),"Repeat cannot start before cooldown");
        check(com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorAvailable(true,false,true,1300,repeat),"Explicit repeat becomes available at boundary");
        var contact=new net.minecraft.world.phys.Vec3(12,64,-8);
        var authoredContact=new net.minecraft.world.phys.Vec3(7,18,-20);
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.anchoredPosition(contact,authoredContact,authoredContact).equals(contact),"Root motion lands exactly at the fixed arena anchor");
        var approach=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.anchoredPosition(contact,net.minecraft.world.phys.Vec3.ZERO,authoredContact);
        check(approach.add(authoredContact).distanceToSqr(contact)<1e-15,"Warp compensates authored travel before contact");
        check(com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorThreshold(1600,.85)==1360,
                "First meteor gates at 85% remaining total health");
        check(com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorThresholdReached(0,1600,.85,true,.65),
                "A lethal first-phase hit stops at the higher meteor gate before the phase-two transition");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorThresholdReached(1361,1600,.85,true,.65),"First meteor does not trigger above 85%");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorThresholdReached(0,1600,.5,true,.65),"A configured lower meteor threshold waits for the phase-two health gate");
        check(com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorThresholdReached(800,1600,.5,false,.65),"A configured lower threshold can trigger in phase two");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorAvailable(true,false,false,1000,0),
                "First meteor cannot be selected before its health request");
        var outside=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.boundedPosition(
                approach.add(100,30,-200),contact,38);
        check(outside.subtract(contact).multiply(1,0,1).length()<=38.000001,"Warp and descent stay inside the arena with the boss footprint reserved");
        var landed=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.boundedPosition(
                com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.anchoredPosition(contact,authoredContact,authoredContact),contact,38);
        check(landed.equals(contact),"Absolute descent returns to the centre even when an earlier position was clamped");
        var low=new com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.Vertex(0,60,0);
        var high=new com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.Vertex(5,70,3);
        var mesh=new com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.Mesh(
                List.of(new com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.Quad(low,high,high,low)),
                List.of(new com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.Line(low,high)),List.of());
        var flat=com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.flat(mesh,64);
        check(flat.fills().get(0).first().y()==64 && flat.fills().get(0).second().y()==64
                && flat.borders().get(0).from().y()==64 && flat.borders().get(0).to().y()==64,"Warning fills and borders share one flat plane");
    }
    private static void starfallFollowChecks() throws Exception {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        int[] ids={3021,3024,20007,20008,20009,20013};
        double[][] previous={{0,116.66666,0},{85.33334,2,79.33332},{20.66666,2,79.33334},
                {23.33334,2,80},{9.33334,2,79.33332},{9.33334,2,79.33332}};
        String[] phases={"windup_ticks","active_ticks","recovery_ticks"};
        for(int i=0;i<ids.length;i++) for(int j=0;j<phases.length;j++)
            check(Math.abs(defaults.number("animations.a"+ids[i]+"."+phases[j])-previous[i][j]*.75)<1e-8,
                    "Every starfall body/clone phase uses 75% of the previous default duration");
        var changed=new java.util.HashMap<>(defaults.numbers());
        changed.put("animations.a3024.windup_ticks",defaults.number("animations.a3024.windup_ticks")*2);
        changed.put("animations.a20008.windup_ticks",defaults.number("animations.a20008.windup_ticks")*1.7);
        var custom=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(changed,defaults.flags());
        for(var config:List.of(defaults,custom)) for(double speed:List.of(1.0,2.0)) {
            var bank=config.configure(PromisedConsortSourceAssets.bank());
            long start=1_000_000,wait=16_667;
            var entry=new PromisedConsortSourceAi.Entry(21,List.of(3024),Set.of(),null,"starfall timing check");
            var session=new PromisedConsortSourceSession(bank,wait);
            var body=PromisedConsortSourcePlayback.of(session.start(entry,1,413,start,speed).started().get(0));
            long impact=body.worldAtSource(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.STARFALL_IMPACT);
            var update=session.advance(impact+100_000);
            check(update.started().size()==4,"All four starfall clones retain their independent actors");
            long last=update.events().stream().filter(n->n.crossing().identity().actor().slot()>=0
                    && n.crossing().event().type()==1 && n.crossing().identity().edge()==Edge.ENTER)
                    .mapToLong(PromisedConsortSourceSession.Notice::worldMicros).max().orElseThrow();
            check(Math.abs(impact-last-112_500)<=2,"Body lands 112.5ms after the final clone, including configured child timing and speed");
            long attack=update.events().stream().filter(n->n.crossing().identity().actor().slot()==-1
                    && n.crossing().event().type()==1 && n.crossing().identity().edge()==Edge.ENTER)
                    .mapToLong(PromisedConsortSourceSession.Notice::worldMicros).min().orElseThrow();
            check(attack>last && attack<=impact,"Body contact advances with its landing, after the final clone");
            var base=config.warp(3024);
            for(var clone:update.started()) {
                var cue=bank.cloneChains().stream().filter(c->c.parentTaeId()==3024).flatMap(c->c.actors().stream())
                        .filter(c->c.slot()==clone.actor().slot()).findFirst().orElseThrow();
                check(clone.startWorldMicros()==start+(long)Math.ceil(base.gameAt(cue.spawnSourceMicros())/speed)+wait,
                        "Clone summons keep the existing configured timing");
                check(clone.warp().equals(config.warp(clone.actor().taeId())),"Clone contact and animation retain their own configured clock");
            }
            check(PromisedConsortSourcePlayback.decode(binaryNbt(body.encode())).equals(body),"Retimed body clock survives client synchronization");
            var warp=body.warp();
            for(long source:new long[]{0,400_000,2_666_667,3_100_000,4_266_667,4_300_000,8_233_333})
                check(Math.abs(warp.sourceAt(warp.gameAt(source))-source)<=2,"Retimed event/pose clock remains reversible at "+source);
            check(warp.gameAt(8_233_333)-warp.gameAt(4_300_000)==base.gameAt(8_233_333)-base.gameAt(4_300_000),
                    "Recovery pace remains configured after the landing");
            var before=new PromisedConsortSourceSession(bank,wait);before.start(entry,1,413,start,speed);before.advance(start+1_000_000);
            var restored=new PromisedConsortSourceSession(bank,wait);restored.restore(before.save(),2_000_000);
            check(restored.snapshot(start+3_000_000).actors().get(0).sourceMicros()==before.snapshot(start+1_000_000).actors().get(0).sourceMicros(),
                    "Restored controller uses the same retimed source clock");
            long restoredLast=restored.advance(impact+2_100_000).events().stream().filter(n->n.crossing().identity().actor().slot()>=0
                    && n.crossing().event().type()==1 && n.crossing().identity().edge()==Edge.ENTER)
                    .mapToLong(PromisedConsortSourceSession.Notice::worldMicros).max().orElseThrow();
            check(Math.abs(restoredLast-last-2_000_000)<=2,
                    "Restore shifts clone landings without replaying their clocks: actual="+restoredLast+", expected="+(last+2_000_000)+", speed="+speed);
        }
        var raw=new PromisedConsortSourceSession(PromisedConsortSourceAssets.bank());
        var rawBody=raw.start(new PromisedConsortSourceAi.Entry(21,List.of(3024),Set.of(),null,"original rehearsal"),1,413,0,1);
        check(rawBody.started().get(0).warp().span()==null,"Original unconfigured rehearsal retains original timing");
    }
    private static void starfallPositionChecks() {
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var bank=config.configure(PromisedConsortSourceAssets.bank());
        var source=PromisedConsortSourceAssets.pose(3024);
        var center=new net.minecraft.world.phys.Vec3(120,64,-30);
        for(double yaw:List.of(0.0,90.0,217.0)) {
            var session=new PromisedConsortSourceSession(bank,16_667);
            var playback=PromisedConsortSourcePlayback.of(session.start(new PromisedConsortSourceAi.Entry(21,List.of(3024),Set.of(),null,"landing"),1,413,0,1).started().get(0));
            long contact=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.STARFALL_CONTACT;
            var contactMotion=playback.displacement(playback.worldAtSource(contact),yaw);
            var approachMotion=playback.displacement(playback.worldAtSource(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.STARFALL_APPROACH),yaw);
            var begin=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.starfallPosition(center,approachMotion,contactMotion,approachMotion,12,false);
            check(Math.abs(begin.subtract(center).horizontalDistance()-12)<1e-6,"Starfall enters within twelve blocks of the centre at every arena yaw");
            for(long at:new long[]{400_000,3_700_000,4_033_333,4_133_333,4_233_333,contact,4_300_000,4_966_667,5_500_000,6_283_333,6_300_000,8_233_333,8_333_333}) {
                var motion=playback.displacement(playback.worldAtSource(at),yaw);
                var p=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.starfallPosition(center,motion,contactMotion,approachMotion,12,at>=contact);
                check(p.subtract(center).horizontalDistance()<=12.000001,"Approach and recovery cannot drift to the arena edge");
                check(p.y>=center.y,"Starfall descent cannot move the actor below its contact floor");
                if(at>=contact) check(p.equals(center),"First damage contact and every recovery frame share the fixed centre despite the source reset");
                var pose=source.sample(at);double masterY=source.masterTranslationDelta(at).y();
                double authoritativeSole=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.soleY(pose,masterY);
                double renderOffset=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.starfallOffset(at);
                check(Math.abs(authoritativeSole+renderOffset)<1e-8,"Render partial-frame and authoritative full pose use the same complete-rig compensation");
            }
            for(double multiplier:List.of(0.0,.5,2.0)) {
                var scaledApproach=approachMotion.multiply(multiplier,1,multiplier);
                var scaledContact=contactMotion.multiply(multiplier,1,multiplier);
                var scaled=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.starfallPosition(center,scaledApproach,scaledContact,scaledApproach,12*multiplier,false);
                check(Math.abs(scaled.subtract(center).horizontalDistance()-12*multiplier)<1e-6,"Existing movement/range multipliers still scale the compressed approach");
            }
        }
        var jump=PromisedConsortSourceAssets.bank().motions().get(3024);
        double maximum=0;
        for(long at=4_300_000;at<=6_400_000;at+=100_000) {
            var master=source.masterTranslationDelta(at);var motion=jump.displacement(at,0);
            maximum=Math.max(maximum,new net.minecraft.world.phys.Vec3(motion.x()+master.x(),0,motion.z()-master.z()).horizontalDistance());
        }
        check(maximum>300,"Regression exercises the actual exported off-arena Master reset");
    }
    private static Object geckoField(Object value,String field) throws Exception {
        return value.getClass().getMethod(field).invoke(value);
    }
    private static double geckoCurve(List<?> frames,double tick) throws Exception {
        double total=0;
        for(Object frame:frames) {
            double length=((Number)geckoField(frame,"length")).doubleValue();total+=length;
            double end=((Number)geckoField(geckoField(frame,"endValue"),"get")).doubleValue();
            if(total>tick) {
                double start=((Number)geckoField(geckoField(frame,"startValue"),"get")).doubleValue();
                return start+(end-start)*(tick-total+length)/length;
            }
        }
        return ((Number)geckoField(geckoField(frames.get(frames.size()-1),"endValue"),"get")).doubleValue();
    }
    private static void gravityFormatChecks() throws Exception {
        var report=com.google.gson.JsonParser.parseString(Files.readString(Path.of("tools/consort/rig/gravity_meteor_conversion.json"))).getAsJsonObject();
        check(!report.get("timing_changed").getAsBoolean(),"Native block fix never retimes the source animation");
        var indices=report.getAsJsonArray("bone_indices");
        var adapter=Class.forName("software.bernie.geckolib.loading.json.typeadapter.BakedAnimationsAdapter");
        var bake=adapter.getDeclaredMethod("bakeBoneAnimations",com.google.gson.JsonObject.class);bake.setAccessible(true);
        for(int identity:new int[]{3017,3028}) {
            var evidence=report.getAsJsonObject("clips").getAsJsonObject(String.valueOf(identity));
            var compression=evidence.getAsJsonObject("compression");
            check(compression.get("max_frames_per_block").getAsInt()==256 && compression.get("transform_track_count").getAsInt()==379,
                    "Frame block size and bone track count remain distinct");
            byte[] bytes=Files.readAllBytes(asset(PromisedConsortSourceAssets.animationResource(identity)));
            check(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes))
                    .equals(evidence.get("output_sha256").getAsString()),"Native witnesses match this exact packaged animation");
            check(PromisedConsortSourcePlayback.productionPose(identity)==identity,"Production and source preview use the same native meteor pose");
            var pose=PromisedConsortSourceAssets.pose(identity);var times=evidence.getAsJsonArray("times");var nativePoses=evidence.getAsJsonArray("source");
            check(Math.abs(pose.durationMicros()-evidence.get("duration_seconds").getAsDouble()*1_000_000)<1,"HKX duration is unchanged");
            for(int f=0;f<times.size();f++) {
                var sample=pose.sample(Math.round(times.get(f).getAsDouble()*1_000_000));
                for(int bone=0;bone<indices.size();bone++) {
                    var expected=nativePoses.get(f).getAsJsonArray().get(bone).getAsJsonArray();
                    check(pointDistanceSquared(sample.joint(indices.get(bone).getAsInt()),new PromisedConsortSourcePose.Point(
                            expected.get(0).getAsDouble(),expected.get(1).getAsDouble(),expected.get(2).getAsDouble()))<.0025*.0025,
                            "Runtime FK matches independently decoded native compression clock: "+identity+" / "+f+" / "+indices.get(bone));
                }
            }
            var document=com.google.gson.JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
            var bones=document.getAsJsonObject("animations").entrySet().iterator().next().getValue().getAsJsonObject().getAsJsonObject("bones");
            Object[] baked=(Object[])bake.invoke(adapter.getConstructor().newInstance(),bones);
            var numeric=PromisedConsortSourceAssets.modelPose(identity);int waist=0;
            for(Object bone:baked) {
                String name=(String)geckoField(bone,"boneName");
                if(name.startsWith("mesh_skin_")) {if(waist++>=3)continue;}
                else if(!Set.of("frame_007","frame_008","frame_054","frame_055","frame_056").contains(name))continue;
                for(long source:new long[]{4_233_333,4_250_000,4_266_667,5_433_333,5_700_000,6_000_000,6_283_333,6_300_000,6_316_667,6_533_333,7_000_000}) {
                    var expected=numeric.sample(name,source);
                    double[][] values={{Math.toRadians(-expected.rotation().x()),Math.toRadians(-expected.rotation().y()),Math.toRadians(expected.rotation().z())},
                            {expected.position().x(),expected.position().y(),expected.position().z()},{expected.scale().x(),expected.scale().y(),expected.scale().z()}};
                    for(int channel=0;channel<3;channel++) {
                        Object stack=geckoField(bone,List.of("rotationKeyFrames","positionKeyFrames","scaleKeyFrames").get(channel));
                        for(int axis=0;axis<3;axis++) {
                            var frames=(List<?>)geckoField(stack,"xyz".charAt(axis)+"Keyframes");if(frames.isEmpty())continue;
                            check(Math.abs(geckoCurve(frames,source/50_000.0)-values[channel][axis])<1e-7,
                                    "Actual GeckoLib parser and interpolation agree with body/waist numeric pose: "+identity+" / "+name);
                        }
                    }
                }
            }
            for(var event:PromisedConsortSourceAssets.bank().requireClip(identity).events()) if(event.type()==1)
                check(!PromisedConsortSourceAssets.hitVolumes().capsules(identity,event.index(),PromisedConsortSourceAssets.attachments(),
                        pose.sample(event.startMicros()),new PromisedConsortSourcePose.Point(0,64,0),new PromisedConsortSourceMotion.Displacement(0,0,0),0).isEmpty(),
                        "Native meteor attacks keep their own pose and hit-volume mapping");
        }
        var dive=report.getAsJsonObject("clips").getAsJsonObject("3028");
        check(dive.getAsJsonArray("wrong_decode_root_y_min_max").get(1).getAsDouble()>500
                && dive.getAsJsonArray("native_root_y_min_max").get(1).getAsDouble()<12,"Reproduces the old spline extrapolation and verifies its removal");
    }
    private static void meteorLandingChecks() {
        var pose=PromisedConsortSourceAssets.pose(3017);
        var motion=PromisedConsortSourceAssets.bank().motions().get(3017);
        var warp=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults().warp(3017);
        long begin=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.GRAVITY_DESCENT_BEGIN;
        long end=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.GRAVITY_DESCENT_END;
        double beginY=motion.displacement(begin,0).y()+pose.masterTranslationDelta(begin).y();
        double endY=motion.displacement(end,0).y()+pose.masterTranslationDelta(end).y();
        double beginSole=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.soleY(pose.sample(begin),pose.masterTranslationDelta(begin).y());
        double previous=Double.NaN,maxStep=0;
        for(long tick=warp.gameAt(begin);tick<=warp.gameAt(8_000_000);tick+=50_000) {
            long source=warp.sourceAt(tick);
            double authored=motion.displacement(source,0).y()+pose.masterTranslationDelta(source).y();
            double root=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.gravityDescentY(source,authored,beginY,endY);
            double sole=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.soleY(pose.sample(source),pose.masterTranslationDelta(source).y());
            double offset=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.gravityMeteorOffset(source);
            check(Math.abs(offset-com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.gravityBodyOffset(source,beginSole,sole))<1e-9,"Foot-only render sampler agrees with the full authoritative pose");
            double visibleHeight=root-endY+sole+offset;
            check(visibleHeight>=-1e-6,"Meteor feet do not descend below the floor");
            if(Double.isFinite(previous)) {
                check(visibleHeight<=previous+1e-6,"Landing stays monotonic despite changes in the source Root/leg pose");
                maxStep=Math.max(maxStep,Math.abs(previous-visibleHeight));
            }
            if(source>=end) check(Math.abs(visibleHeight)<1e-6,"Meteor feet stay on the floor through the remaining recovery");
            previous=visibleHeight;
        }
        check(maxStep<.6,"No single-tick landing snap in the actual root/body tracks: "+maxStep);
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.gravityDescent(5_433_333)==0,"Meteor launches complete before descent adaptation");
        check(Math.abs(warp.gameAt(end)-warp.gameAt(begin)-1_500_000)<=2,"Meteor descent no longer inherits the removed tail slowdown");
    }
    private static void consortComboPathChecks() {
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var source=PromisedConsortSourceAssets.bank();var bank=config.configure(source);
        check(PromisedConsortSourceAi.entry(20,context(6.99,.4,false),()->100).sourceSegments().get(0)==3033,"Near combo uses the repaired first segment");
        check(PromisedConsortSourceAi.entry(20,context(7,.4,false),()->100).sourceSegments().get(0)==3034,"Far combo uses the repaired first segment");
        for(int id:new int[]{3033,3034}) {
            var original=source.requireClip(id);var clip=bank.requireClip(id);
            var raw=original.events().stream().filter(e->e.type()==1).findFirst().orElseThrow();
            var hit=clip.events().stream().filter(e->e.type()==1).findFirst().orElseThrow();
            long begin=original.events().stream().filter(e->e.type()==760).mapToLong(Event::startMicros).min().orElseThrow();
            check(hit.index()==raw.index() && hit.referenceId()==raw.referenceId() && hit.endMicros()==raw.endMicros(),"Combo retains attack identity, damage and strike end");
            check(hit.startMicros()==begin && begin<raw.startMicros(),"Combo contact begins with the actual root dash: "+id);
            var actor=new Actor(8,0,-1,id,clip.hkxId(),412);var cursor=new Cursor(clip,actor);
            cursor.advance(begin-1);check(!cursor.activeSpans().contains(hit),"The dash has no damage before movement");
            cursor.advance(begin+1);check(cursor.activeSpans().contains(hit),"The travelling combo can hit before its final swing");
            cursor.advance(hit.endMicros());check(!cursor.activeSpans().contains(hit),"Contact ends at the authored strike end");
            var attack=PromisedConsortSourceAssets.hitVolumes().require(id,hit.index());
            double radius=attack.primitives().stream().mapToDouble(p->config.number("attacks.a"+attack.id()+".hit"+p.slot()+"_Radius")).max().orElseThrow()
                    *config.number("hit_detection.trajectory_radius_multiplier");
            for(float yaw:new float[]{0,90,-135}) {
                var playback=new PromisedConsortSourcePlayback(actor,0,1,0,config.warp(id));
                var first=playback.displacement(playback.worldAtSource(begin),yaw);
                var last=playback.displacement(playback.worldAtSource(raw.startMicros()),yaw);
                check(first.distanceTo(last)>.5,"Real combo root motion travels far enough to require route contact");
                for(double fraction:new double[]{.25,.5,.75}) {
                    Vec3 player=first.lerp(last,fraction);boolean simple=false,trajectory=false;
                    var box=PromisedConsortSourceCollision.verticalTarget(new AABB(player.x-.3,-.01,player.z-.3,player.x+.3,1.8,player.z+.3));
                    var previous=List.<PromisedConsortSourceHitVolumes.Capsule>of();
                    for(long at=playback.worldAtSource(begin);at<playback.worldAtSource(raw.startMicros());at+=8_333) {
                        var moved=playback.displacement(at,yaw);var point=new PromisedConsortSourcePose.Point(moved.x,0,moved.z);
                        var current=List.of(PromisedConsortSourceHitVolumes.dashBody(point,4,radius));
                        for(var capsule:PromisedConsortSourceHitVolumes.sweptBlades(previous,current))
                            trajectory|=PromisedConsortSourceCollision.distanceSquared(capsule.first(),capsule.second(),new PromisedConsortSourcePose.Point(box.minX,box.minY,box.minZ),new PromisedConsortSourcePose.Point(box.maxX,box.maxY,box.maxZ))<=radius*radius;
                        previous=current;
                        simple|=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.configured(config,id,hit.index(),point,yaw).contains(player.x,0,player.z);
                        check(PromisedConsortSourceHitVolumes.charging(id,playback.sourceMicros(at)),"Body contact covers the complete dash before the original swing");
                    }
                    check(simple && trajectory,"Both hit modes cover actual combo route players: "+id+" yaw "+yaw+" fraction "+fraction);
                }
            }
            check(!PromisedConsortSourceHitVolumes.charging(id,raw.startMicros()) && !PromisedConsortSourceHitVolumes.charging(id,begin-1),"The body sweep is limited to its dash interval");
            check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceCombat.liveContact(id),"Combo uses live contact, never a stale locked blade pose");
            var claims=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceSegmentHits();var player=java.util.UUID.randomUUID();
            check(claims.claim(actor,player,0,500_000) && !claims.claim(actor,player,499_999,500_000) && claims.claim(actor,player,500_000,500_000),"Continuous route contact respects the configured half-second immunity");
        }
    }
    private static void arenaRecoveryChecks() {
        for(var rotation:net.minecraft.world.level.block.Rotation.values()) {
            var origin=new net.minecraft.core.BlockPos(120,64,-200);
            var metadata=new net.minecraft.nbt.CompoundTag();
            metadata.putInt("Format",1);metadata.putLong("Origin",origin.asLong());
            metadata.putString("Rotation",rotation.name());metadata.putString("RootHash","current-arena");
            var anchors=new net.minecraft.nbt.CompoundTag();
            for(String name:List.of("arena_origin","arena_center","boss_spawn","phase_return","meteor_departure","player_entry","fog_gate","summon_altar"))
                anchors.putLong(name,net.minecraft.core.BlockPos.ZERO.asLong());
            anchors.putLong("summon_altar",new net.minecraft.core.BlockPos(12,1,65).asLong());
            anchors.putLong("boss_spawn",new net.minecraft.core.BlockPos(0,5,-75).asLong());
            metadata.put("Anchors",anchors);
            var binding=new com.tonywww.elder_bosses.arena.PromisedConsortArenaBinding(metadata);
            var owner=java.util.UUID.randomUUID();var other=java.util.UUID.randomUUID();
            var data=new com.tonywww.elder_bosses.platforms.arena.PlatformArenaSavedData();
            check(data.claim(binding,owner),"Initial lease");
            check(!binding.logicalOnly(),"Authored arenas remain structure bindings");
            check(!data.claim(binding,other),"Recovery never steals another boss's lease");
            data=com.tonywww.elder_bosses.platforms.arena.PlatformArenaSavedData.load(data.write(new net.minecraft.nbt.CompoundTag()));
            check(data.claim(binding,owner),"Original structure lease survives reload");
            data.release(origin,other);
            check(data.occupied(origin),"An unrelated removal cannot clear the lease");
            data.release(origin,owner);
            data=com.tonywww.elder_bosses.platforms.arena.PlatformArenaSavedData.load(data.write(new net.minecraft.nbt.CompoundTag()));
            check(!data.occupied(origin),"Local recovery releases the original structure slot");
            check(data.claim(binding,other),"Original altar can summon after the displaced boss recovers elsewhere");
        }
        for(float yaw:new float[]{-137.5f,0,90,179.25f}) {
            var position=new Vec3(-120.125,64.0625,219.875);
            var logical=com.tonywww.elder_bosses.arena.PromisedConsortArenaBinding.logical(position,yaw);
            var saved=logical.save();
            check(logical.logicalOnly(),"Fallback is a logical region");
            check(!saved.contains("RootHash") && !saved.contains("Anchors") && !saved.contains("Volumes"),"Fallback needs no building template or structure anchors");
            logical=new com.tonywww.elder_bosses.arena.PromisedConsortArenaBinding(saved);
            check(logical.logicalOnly() && logical.combatCenter().equals(position),"Reload preserves exact logical center without a gate offset");
            check(logical.dormantPosition().equals(position) && logical.dormantYaw()==yaw,"Recovery preserves the boss position and heading");
            check(logical.standingAnchor("phase_return").equals(position),"Phase return uses the local center");
            check(logical.standingAnchor("meteor_default_impact").equals(position),"Starfall anchor uses the local center");
            check(!logical.protectsBlock(net.minecraft.core.BlockPos.containing(position)),"Logical region creates no structure protection volume");
            check(Math.abs(logical.divineGatePosition().subtract(position).horizontalDistance()-8)<1e-8,"Transition keeps a local presentation point without a physical gate");
        }
    }

    private static void arenaBoundaryChecks() {
        var radiusSpec=(net.neoforged.neoforge.common.ModConfigSpec.ValueSpec)com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig.SPEC.getSpec().getRaw("promised_consort.arena.logical_radius");
        double defaultRadius=((Number)radiusSpec.getDefault()).doubleValue();
        check(defaultRadius==72,"The registered default logical radius is twelve blocks below the previous eighty-four");
        for(var rotation:net.minecraft.world.level.block.Rotation.values()) {
            var metadata=new net.minecraft.nbt.CompoundTag();metadata.putInt("Format",1);
            metadata.putLong("Origin",new net.minecraft.core.BlockPos(100,50,200).asLong());
            metadata.putString("Rotation",rotation.name());metadata.putString("RootHash","current-arena");
            var anchors=new net.minecraft.nbt.CompoundTag();
            for(String name:List.of("arena_origin","arena_center","boss_spawn","phase_return","meteor_departure","player_entry","fog_gate","summon_altar"))
                anchors.putLong(name,net.minecraft.core.BlockPos.ZERO.asLong());
            anchors.putLong("arena_center",new net.minecraft.core.BlockPos(0,1,0).asLong());
            anchors.putLong("boss_spawn",new net.minecraft.core.BlockPos(0,5,-75).asLong());metadata.put("Anchors",anchors);
            var binding=new com.tonywww.elder_bosses.arena.PromisedConsortArenaBinding(metadata);
            var offset=new net.minecraft.core.BlockPos(0,0,-5).rotate(rotation);
            Vec3 structural=binding.standingAnchor("arena_center"),logical=binding.combatCenter();
            check(logical.distanceTo(structural.add(offset.getX(),0,offset.getZ()))<1e-9,"Logical center shifts five blocks toward the gate in every rotation");
            check(logical.y==structural.y,"Center shift preserves battle floor height");
            check(Math.abs(binding.divineGatePosition().subtract(structural).horizontalDistance()-82.5)<1e-9,"Center shift preserves the physical gate position");
            check(binding.save().equals(metadata),"Logical offset does not modify saved structure anchors or add settings");
            check(new com.tonywww.elder_bosses.arena.PromisedConsortArenaBinding(binding.save()).combatCenter().equals(logical),"Saved bindings derive the same center without accumulating offsets");
        }
        var center=new Vec3(43.5,76,-127);
        var boundary=new com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary(center,defaultRadius);
        check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.read(boundary.save()).equals(boundary),"Frozen center and logical radius survive the synced tag");
        check(boundary.save().getAllKeys().equals(Set.of("X","Y","Z","Radius")),"Outline sync contains only its authoritative circle");
        check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.read(new net.minecraft.nbt.CompoundTag())==null,"Unbound/reset bosses have no boundary");
        for(var state:com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortCombatState.values())
            check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.active(state)==(state.id()>0 && state.id()<7),"Outline survives combat phases and stops on reset or defeat");
        float previous=0;
        for(int i=0;i<=com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.FADE_IN_TICKS;i++) {
            float alpha=com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.opacity(0,i,true);
            check(alpha>=previous && alpha<=1,"Outline fade-in is bounded and monotonic");previous=alpha;
        }
        check(previous==1,"Outline completes its half-second fade-in");previous=1;
        for(int i=0;i<=com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.FADE_OUT_TICKS;i++) {
            float alpha=com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.opacity(1,i,false);
            check(alpha<=previous && alpha>=0,"Outline fade-out is bounded and monotonic");previous=alpha;
        }
        check(previous==0,"Outline fully disappears after combat ends");
        check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.opacity(.43f,0,false)==.43f,"Interrupted fade preserves opacity at its reversal");
        for(double radius:new double[]{1,defaultRadius,2048}) {
            var varied=new com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary(center,radius);
            Vec3[] points=varied.outline();boolean onCircle=true,finite=true,accurateChords=true;
            check(points.length>=65 && points.length<=8193,"Circle subdivision has a bounded point budget");
            check(points[0].equals(points[points.length-1]),"Ground outline closes without a seam");
            for(int i=0;i<points.length-1;i++) {
                Vec3 point=points[i];finite&=Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
                onCircle&=Math.abs(point.subtract(center).horizontalDistance()-radius)<1e-9 && point.y==center.y;
                double chordRadius=point.add(points[i+1]).scale(.5).subtract(center).horizontalDistance();
                accurateChords&=radius-chordRadius<.0013;
            }
            check(finite && onCircle,"All outline points use the frozen logical circle with no outward fog offset");
            check(accurateChords,"Straight line segments deviate from the true boundary by less than 0.0013 blocks");
            if(radius==defaultRadius) check(points.length==906,"Default arena uses half-block samples around the logical edge");
        }
        check(boundary.proximityOpacity(center)==0,"Arena center has no visible boundary");
        for(Vec3 direction:List.of(new Vec3(0,0,-1),new Vec3(1,0,0),new Vec3(0,0,1),new Vec3(-1,0,0))) {
            Vec3 edge=center.add(direction.scale(defaultRadius));
            check(boundary.proximityOpacity(edge)==1,"Standing on the actual edge shows the line in every direction");
            for(int side:new int[]{-1,1}) {
                check(boundary.proximityOpacity(edge.add(direction.scale(side*2)))==1,"Line is fully visible within two blocks on either side");
                check(Math.abs(boundary.proximityOpacity(edge.add(direction.scale(side*5)))-.5)<1e-6,"Line fades smoothly halfway through the approach band");
                check(boundary.proximityOpacity(edge.add(direction.scale(side*8)))==0,"Line is hidden eight blocks from the edge on either side");
            }
        }
        previous=1;
        for(double distance=0;distance<=8;distance+=.25) {
            float alpha=boundary.proximityOpacity(center.add(defaultRadius+distance,0,0));
            check(alpha<=previous && alpha>=0,"Walking away smoothly hides the boundary");previous=alpha;
        }
        Vec3 player=center.add(defaultRadius,0,0);
        check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.pointOpacity(player,player)==1,"Nearby arc has full local opacity");
        check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.pointOpacity(player,player.add(0,0,10))==1,"Local arc remains clear within ten blocks");
        check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.pointOpacity(player,player.add(0,0,13))==.5f,"Local arc ends have a smooth six-block feather");
        check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.pointOpacity(player,player.add(0,0,16))==0,"Distant arc is invisible");
        check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.pointOpacity(player,center.add(-defaultRadius,0,0))==0,"Approaching one edge never lights the opposite edge");
        check(com.tonywww.elder_bosses.arena.PromisedConsortArenaBoundary.pointOpacity(player,player.add(0,16,0))==0,"Vertically distant surfaces stay invisible");
    }
    private static void gravityLockChecks() {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var clip=PromisedConsortSourceAssets.bank().requireClip(3015);
        long sourceBegin=clip.events().stream().filter(e->e.type()==760).mapToLong(Event::startMicros).min().orElseThrow();
        long lastAim=clip.events().stream().filter(e->e.type()==760).mapToLong(Event::startMicros).max().orElseThrow();
        long sourceContact=clip.events().stream().filter(e->e.type()==1 && e.startMicros()>lastAim).mapToLong(Event::startMicros).min().orElseThrow();
        var base=defaults.warp(3015);
        var retimed=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeWarp(
                base.sourceWindup(),base.sourceActive(),base.sourceRecovery(),base.gameWindup()*2,base.gameActive()/2,base.gameRecovery());
        long referenceSource=-1;
        for(var warp:List.of(base,retimed)) for(double speed:new double[]{1,2}) {
            var playback=new PromisedConsortSourcePlayback(new Actor(1,0,-1,3015,clip.hkxId(),412),10_000_000,speed,0,warp);
            long begin=playback.worldAtSource(sourceBegin),contact=playback.worldAtSource(sourceContact);
            long lock=PromisedConsortSourceLanding.gravityLockAt(playback,begin,contact);
            Vec3 start=playback.displacement(begin,0),end=playback.displacement(contact,0),route=end.subtract(start).multiply(1,0,1);
            double before=playback.displacement(lock-1,0).subtract(start).dot(route)/route.lengthSqr();
            double after=playback.displacement(lock,0).subtract(start).dot(route)/route.lengthSqr();
            check(before<.6 && after>=.6,"Lock is the first microsecond at sixty percent of horizontal flight distance");
            check(lock>begin && lock<contact-GAME_TICK_MICROS,"Lock leaves a real dodge interval before impact");
            long source=playback.sourceMicros(lock);
            if(referenceSource<0) referenceSource=source;
            check(Math.abs(source-referenceSource)<=4,"Configured phase timing and playback speed preserve the distance threshold");
            double previous=-1;boolean monotone=true;
            for(int i=0;i<=128;i++) {
                long at=begin+(contact-begin)*i/128;
                double travel=playback.displacement(at,0).subtract(start).dot(route)/route.lengthSqr();
                monotone&=travel+1e-8>=previous;previous=travel;
            }
            check(monotone,"The actual gravity flight supports inversion of its horizontal advance");
            if(warp==base) check(Math.abs((double)(lock-begin)/(contact-begin)-.6)>.05,"Distance locking is not a sixty-percent timer");
        }
    }

    private static void expandedLandingChecks(int... targets) {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var original=PromisedConsortSourceAssets.bank();
        boolean all=targets.length==0;
        if(all) targets=new int[]{3010,3011,3015,3025,3028,3031,3032,20010};
        for(int tae:targets) {
            var clip=original.requireClip(tae);
            long lastAim=clip.events().stream().filter(e->e.type()==760).mapToLong(Event::startMicros)
                    .reduce(tae==3031 || tae==3032 || tae==3025?Long::min:Long::max).orElse(-1);
            var strike=clip.events().stream().filter(e->e.type()==1 && e.startMicros()>lastAim)
                    .min(java.util.Comparator.comparingLong(Event::startMicros)).orElseThrow();
            long sourceBegin=clip.events().stream().filter(e->e.type()==760).mapToLong(Event::startMicros).min().orElse(0);
            check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceCombat.liveContact(tae),"Leaping contacts use the actual actor, not an old warning: "+tae);
            for(double speed:new double[]{1,2}) for(double yaw:new double[]{0,90}) for(double distance:new double[]{20,68,130}) {
                var playback=new PromisedConsortSourcePlayback(new Actor(1,0,-1,tae,clip.hkxId(),412),0,speed,0,defaults.warp(tae));
                long contact=playback.worldAtSource(strike.startMicros());
                long lock=Math.max(0,contact-Math.round(defaults.number(defaults.segment(tae)+"target_lock_lead_ticks")*GAME_TICK_MICROS));
                long begin=Math.min(playback.worldAtSource(sourceBegin),lock);
                if(tae==3031) lock=begin;
                if(tae==3015) lock=PromisedConsortSourceLanding.gravityLockAt(playback,begin,contact);
                double angle=Math.toRadians(yaw);var direction=new Vec3(-Math.sin(angle),0,Math.cos(angle));
                var start=direction.scale(-distance*.5).add(37,tae==20010?80.04:76.04,-113);
                var player=direction.scale(distance*.5).add(37,76.04,-113);
                double gap=defaults.number(defaults.segment(tae)+"target_standoff");
                Vec3 contactOffset=PromisedConsortSourceLanding.rotateContactOffset(PromisedConsortSourceLanding.contactOffset(playback,contact),playback.yawAt(contact,yaw));
                Vec3 aim=player.subtract(direction.scale(gap)).subtract(contactOffset),locked=null,position=start,pathStart=start;
                long pathBegin=begin,through=begin;
                boolean bounded=true,aboveFloor=true,continuous=true;
                for(long now=Math.min(contact,begin+GAME_TICK_MICROS);;now=Math.min(contact,now+GAME_TICK_MICROS)) {
                    if(locked==null) {
                        // Move across the aiming window, then let the locked
                        // point stay fixed even when the player dodges later.
                        Vec3 side=new Vec3(direction.z,0,-direction.x);
                        aim=player.add(side.scale(2*PromisedConsortSourceLanding.progress(now,begin,lock))).subtract(direction.scale(gap)).subtract(contactOffset);
                        pathStart=position;pathBegin=through;
                        if(now>=lock) locked=aim;
                    }
                    Vec3 beginMotion=playback.displacement(pathBegin,yaw),endMotion=playback.displacement(contact,yaw);
                    Vec3 before=PromisedConsortSourceLanding.targetedPosition(pathStart,aim,beginMotion,playback.displacement(through,yaw),endMotion,
                            PromisedConsortSourceLanding.progress(through,pathBegin,contact),through>=contact,tae==3031);
                    continuous&=before.distanceToSqr(position)<1e-12;
                    position=PromisedConsortSourceLanding.targetedPosition(pathStart,aim,beginMotion,playback.displacement(now,yaw),endMotion,
                            PromisedConsortSourceLanding.progress(now,pathBegin,contact),now>=contact,tae==3031);
                    Vec3 offset=position.subtract(pathStart).multiply(1,0,1),route=aim.subtract(pathStart).multiply(1,0,1);
                    bounded&=offset.length()<=route.length()+1e-8 && offset.dot(route)>=-1e-8;
                    if(now<contact) aboveFloor&=position.y>76.04;
                    through=now;
                    if(now==contact) break;
                }
                String sample=tae+" / distance "+distance+" / yaw "+yaw+" / speed "+speed;
                check(continuous,"Retargeting never jumps from the position already reached: "+sample);
                check(bounded,"Long/short paths cannot overshoot the locked point: "+sample);
                check(aboveFloor,"Descent reaches the floor on contact, not before it: "+sample);
                check(locked!=null && position.distanceToSqr(locked)<1e-12,"Strike reaches the locked point at its original contact time: "+sample);
                Vec3 lockedPlayer=locked.add(direction.scale(gap)).add(contactOffset);
                var area=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.configured(defaults,tae,strike.index(),
                        new PromisedConsortSourcePose.Point(position.x,76,position.z),playback.yawAt(contact,yaw));
                check(area.contains(lockedPlayer.x,76,lockedPlayer.z),"Unscaled source footprint hits the locked floor target: "+sample);
                var sameArea=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.configured(defaults,tae,strike.index(),new PromisedConsortSourcePose.Point(0,76,0),0);
                check(area.length()==sameArea.length() && area.width()==sameArea.width() && area.height()==sameArea.height(),"Travel distance leaves the damage footprint unchanged: "+sample);
                if(tae==3015) {
                    Vec3 dodgedPlayer=lockedPlayer.add(direction.z*18,0,-direction.x*18);
                    check(!area.contains(dodgedPlayer.x,76,dodgedPlayer.z),"Moving clear after lock escapes the original landing footprint: "+sample);
                }
            }
        }
        if(!all) return;
        // The gate platform is outside the combat circle after the enlargement.
        Vec3 gate=new Vec3(0,80.04,-75),farSide=new Vec3(0,76.04,67);
        var high=PromisedConsortSourceLanding.targetedPosition(gate,farSide,Vec3.ZERO,new Vec3(0,-18,50),new Vec3(0,-20,70),.5,false,false);
        check(high.y>farSide.y,"A steep opening descent stays above the floor on its route from the gate");
        var contact=PromisedConsortSourceLanding.targetedPosition(gate,farSide,Vec3.ZERO,new Vec3(0,-20,70),new Vec3(0,-20,70),1,true,false);
        check(contact.equals(farSide),"Gate-to-far-edge contact is exact across the enlarged arena");
    }

    private static void expandedBladeChecks() {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var bank=PromisedConsortSourceAssets.bank();
        for(int tae:new int[]{3010,3011,3015,3025,3028,3031,3032,20010}) {
            var clip=bank.requireClip(tae);
            long aim=clip.events().stream().filter(e->e.type()==760).mapToLong(Event::startMicros)
                    .reduce(tae==3031 || tae==3032 || tae==3025?Long::min:Long::max).orElse(-1);
            var strike=clip.events().stream().filter(e->e.type()==1 && e.startMicros()>aim)
                    .min(java.util.Comparator.comparingLong(Event::startMicros)).orElseThrow();
            var playback=new PromisedConsortSourcePlayback(new Actor(1,0,-1,tae,clip.hkxId(),412),0,1,0,defaults.warp(tae));
            long contact=playback.worldAtSource(strike.startMicros()),end=playback.worldAtSource(strike.endMicros());
            Vec3 landing=new Vec3(0,.04,-defaults.number(defaults.segment(tae)+"target_standoff")).subtract(PromisedConsortSourceLanding.contactOffset(playback,contact));
            var pose=PromisedConsortSourceAssets.pose(playback.poseId());boolean hit=false;
            var attack=PromisedConsortSourceAssets.hitVolumes().require(tae,strike.index());
            var target=PromisedConsortSourceCollision.verticalTarget(new AABB(-.3,0,-.3,.3,1.8,.3));
            for(long world=contact;world<end && !hit;world+=8_333) {
                long source=playback.poseMicros(world);var sample=pose.sample(source);var master=pose.masterTranslationDelta(source);
                Vec3 position=PromisedConsortSourceLanding.targetedPosition(new Vec3(0,0,-130),landing,Vec3.ZERO,
                        playback.displacement(world,0),playback.displacement(contact,0),1,true,tae==3031);
                double yaw=playback.yawAt(world,0),angle=Math.toRadians(yaw),sin=Math.sin(angle),cos=Math.cos(angle);
                double offset=-com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.soleY(sample,master.y());
                var origin=new PromisedConsortSourcePose.Point(position.x-master.x()*cos-master.z()*sin,.04+offset-master.y(),position.z-master.x()*sin+master.z()*cos);
                for(var capsule:PromisedConsortSourceAssets.hitVolumes().capsules(tae,strike.index(),PromisedConsortSourceAssets.attachments(),sample,origin,
                        new PromisedConsortSourceMotion.Displacement(0,0,0),yaw)) {
                    double radius=defaults.number("attacks.a"+attack.id()+".hit"+capsule.primitiveSlot()+"_Radius")*defaults.range(tae)*defaults.number("hit_detection.trajectory_radius_multiplier");
                    var minimum=new PromisedConsortSourcePose.Point(target.minX,target.minY,target.minZ);var maximum=new PromisedConsortSourcePose.Point(target.maxX,target.maxY,target.maxZ);
                    hit|=PromisedConsortSourceCollision.distanceSquared(capsule.first(),capsule.second(),minimum,maximum)<=radius*radius;
                    // Production also includes forearm reach on this same
                    // attacking sword. Raw source capsules are only a subset.
                    int dummy=attack.primitives().stream().filter(p->p.slot()==capsule.primitiveSlot()).findFirst().orElseThrow().firstDummy();
                    int side=dummy==300 || dummy>=10 && dummy<=12?1:dummy==310 || dummy>=20 && dummy<=22?2:0;
                    if(side!=0 && defaults.number("hit_detection.trajectory_arm_extension")>0) {
                        var hilt=PromisedConsortSourceAssets.attachments().worldPoints(side==1?300:310,sample,origin,new PromisedConsortSourceMotion.Displacement(0,0,0),yaw).get(0);
                        var tip=PromisedConsortSourceAssets.attachments().worldPoints(side==1?10:20,sample,origin,new PromisedConsortSourceMotion.Displacement(0,0,0),yaw).get(0);
                        Vec3 extension=new Vec3(hilt.x()-tip.x(),hilt.y()-tip.y(),hilt.z()-tip.z()).normalize().scale(defaults.number("hit_detection.trajectory_hilt_extension"));
                        Vec3 first=new Vec3(capsule.first().x(),capsule.first().y(),capsule.first().z()),second=new Vec3(capsule.second().x(),capsule.second().y(),capsule.second().z());
                        Vec3 hiltPoint=new Vec3(hilt.x(),hilt.y(),hilt.z());
                        if(first.distanceToSqr(hiltPoint)<=second.distanceToSqr(hiltPoint)) first=first.add(extension);else second=second.add(extension);
                        hit|=PromisedConsortSourceCollision.distanceSquared(new PromisedConsortSourcePose.Point(first.x,first.y,first.z),new PromisedConsortSourcePose.Point(second.x,second.y,second.z),minimum,maximum)<=radius*radius;
                        var arm=sample.worldJoint(side==1?345:62,origin,yaw);
                        Vec3 h=new Vec3(hilt.x(),hilt.y(),hilt.z()),a=new Vec3(arm.x(),arm.y(),arm.z());
                        var armEnd=h.add(a.subtract(h).normalize().scale(Math.min(defaults.number("hit_detection.trajectory_arm_extension"),a.distanceTo(h))));
                        hit|=PromisedConsortSourceCollision.distanceSquared(hilt,new PromisedConsortSourcePose.Point(armEnd.x,armEnd.y,armEnd.z),minimum,maximum)<=radius*radius;
                    }
                }
            }
            check(hit,"Original blade capsules can hit the floor target after the long-distance landing: "+tae);
        }
    }

    private static void dashContactChecks() {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        check(defaults.flag("animations.a3031.targeted_landing"),"Forward dash target anchoring is mandatory");
        check(defaults.number("animations.a3031.target_standoff")==1.5,"Forward dash stops closer to the locked player");
        var original=PromisedConsortSourceAssets.bank();var configured=defaults.configure(original);
        var dashRaw=original.requireClip(3031).events().stream().filter(e->e.type()==1).findFirst().orElseThrow();
        var dash=configured.requireClip(3031).events().stream().filter(e->e.type()==1).findFirst().orElseThrow();
        check(dashRaw.startMicros()==2_566_667 && dash.startMicros()==2_266_667 && dash.endMicros()==dashRaw.endMicros(),"Forward dash contact starts with travel while preserving the original strike evidence");
        var dashCursor=new Cursor(configured.requireClip(3031),new Actor(1,0,-1,3031,3031,412));
        dashCursor.advance(2_300_000);
        check(dashCursor.activeSpans().contains(dash),"Forward dash can hit during travel, before its final swing");
        var start=new net.minecraft.world.phys.Vec3(0,1.5,0);
        var end=new net.minecraft.world.phys.Vec3(0,0,50);
        var locked=new net.minecraft.world.phys.Vec3(0,0,10);
        double previous=-1;
        for(int z=0;z<=55;z++) {
            var p=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.dashPosition(start,new net.minecraft.world.phys.Vec3(0,0,z),end,locked);
            check(p.z>=previous && p.z<=10 && p.y>=0 && p.y<=1.5,"Large authored dash remains monotonic and inside the locked route");previous=p.z;
        }
        var meteor=defaults.warp(3017);
        long tail=meteor.sourceWindup()+meteor.sourceActive();
        check(tail==5_433_333 && Math.abs(meteor.gameAt(tail)-tail)<=1,"Meteor launch timing remains unchanged");
        check(Math.abs(meteor.gameAt(tail+1_000_000)-meteor.gameAt(tail)-1_000_000)<=2,"Meteor recovery uses the source speed again");
        var raw=original.requireClip(3024).events().stream().filter(e->e.type()==1).findFirst().orElseThrow();
        var charge=configured.requireClip(3024).events().stream().filter(e->e.type()==1).findFirst().orElseThrow();
        check(raw.endMicros()==4_366_667,"Original meteor attack evidence remains unchanged");
        check(charge.index()==raw.index() && charge.startMicros()==raw.startMicros() && charge.endMicros()==4_966_667,"Charge contact continues through its source gate");
        var clip=configured.requireClip(3024);var cursor=new Cursor(clip,new Actor(1,0,-1,3024,clip.hkxId(),412));
        cursor.advance(4_600_000);
        check(cursor.activeSpans().contains(charge),"First-phase meteor still deals contact damage during the charge");
        cursor.advance(4_966_667);check(!cursor.activeSpans().contains(charge),"Charge contact ends before the remainder of recovery");
        var a=new PromisedConsortSourcePose.Point(0,1,0);var b=new PromisedConsortSourcePose.Point(30,1,0);
        var before=new PromisedConsortSourceHitVolumes.Capsule(0,0,a,a,2.5,0,0);
        var after=new PromisedConsortSourceHitVolumes.Capsule(0,0,b,b,2.5,0,0);
        var swept=PromisedConsortSourceHitVolumes.sweptSpheres(List.of(before),List.of(after)).get(0);
        check(PromisedConsortSourceCollision.distanceSquared(swept.first(),swept.second(),new PromisedConsortSourcePose.Point(14.7,0,-.3),new PromisedConsortSourcePose.Point(15.3,1.8,.3))<=swept.radius()*swept.radius(),"Swept charge catches a player between two distant samples");
        check(PromisedConsortSourceCollision.distanceSquared(swept.first(),swept.second(),new PromisedConsortSourcePose.Point(14.7,0,4),new PromisedConsortSourcePose.Point(15.3,1.8,4.6))>swept.radius()*swept.radius(),"Charge does not hit a player outside the configured path radius");
        var bladeBefore=new PromisedConsortSourceHitVolumes.Capsule(0,0,a,new PromisedConsortSourcePose.Point(0,1,3),.7,0,0);
        var bladeAfter=new PromisedConsortSourceHitVolumes.Capsule(0,0,b,new PromisedConsortSourcePose.Point(30,1,3),.7,0,0);
        var blades=PromisedConsortSourceHitVolumes.sweptBlades(List.of(bladeBefore),List.of(bladeAfter));
        check(blades.stream().anyMatch(c->PromisedConsortSourceCollision.distanceSquared(c.first(),c.second(),new PromisedConsortSourcePose.Point(14.7,0,-.3),new PromisedConsortSourcePose.Point(15.3,1.8,.3))<=c.radius()*c.radius()),"Swept blade catches a player between dash samples");
        check(blades.stream().noneMatch(c->PromisedConsortSourceCollision.distanceSquared(c.first(),c.second(),new PromisedConsortSourcePose.Point(14.7,0,5),new PromisedConsortSourcePose.Point(15.3,1.8,5.6))<=c.radius()*c.radius()),"Swept blade respects its contact radius");
        // Real source poses must cover players along the corrected dash, not only its endpoint.
        var playback=new PromisedConsortSourcePlayback(new Actor(1,0,-1,3031,3031,412),0,1);
        var begin=playback.displacement(dash.startMicros(),0);
        var authoredEnd=playback.displacement(dashRaw.startMicros(),0);
        var destination=new net.minecraft.world.phys.Vec3(0,authoredEnd.y,20-defaults.number("animations.a3031.target_standoff"));
        boolean routeHit=true;
        for(int playerZ:new int[]{8,12,16,20}) {
            boolean exactHit=false,simpleHit=false;
            double closest=Double.POSITIVE_INFINITY;String closestPose="";
            var beforeCaps=List.<PromisedConsortSourceHitVolumes.Capsule>of();
            for(long at=dash.startMicros();at<dash.endMicros();at+=8_333) {
                var movement=playback.displacement(at,0);
                var moved=at>=dashRaw.startMicros()?destination.add(0,movement.y-authoredEnd.y,0):
                        com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.dashPosition(begin,movement,authoredEnd,destination);
                var pose=PromisedConsortSourceAssets.pose(3031);var sample=pose.sample(at);var master=pose.masterTranslationDelta(at);
                double offset=at>=dashRaw.startMicros()?-com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.soleY(sample,master.y()):0;
                var anchor=new PromisedConsortSourcePose.Point(moved.x,moved.y-authoredEnd.y,moved.z);
                var poseOrigin=new PromisedConsortSourcePose.Point(anchor.x()-master.x(),anchor.y()+offset-master.y(),anchor.z()+master.z());
                var caps=PromisedConsortSourceAssets.hitVolumes().capsules(3031,dash.index(),PromisedConsortSourceAssets.attachments(),sample,poseOrigin,new PromisedConsortSourceMotion.Displacement(0,0,0),0).stream()
                        .map(c->new PromisedConsortSourceHitVolumes.Capsule(c.primitiveSlot(),c.sourcePointIndex(),c.first(),c.second(),defaults.number("attacks.a5220380.hit"+c.primitiveSlot()+"_Radius")*defaults.number("hit_detection.trajectory_radius_multiplier"),c.hitType(),c.priority())).toList();
                if(at<dashRaw.startMicros()) {
                    var contacts=new ArrayList<>(caps);
                    contacts.add(PromisedConsortSourceHitVolumes.dashBody(anchor,4,caps.stream().mapToDouble(PromisedConsortSourceHitVolumes.Capsule::radius).max().orElseThrow()));
                    caps=contacts;
                }
                for(var c:PromisedConsortSourceHitVolumes.sweptBlades(beforeCaps,caps)) {
                    double clearance=Math.sqrt(PromisedConsortSourceCollision.distanceSquared(c.first(),c.second(),new PromisedConsortSourcePose.Point(-.3,0,playerZ-.3),new PromisedConsortSourcePose.Point(.3,1.8,playerZ+.3)))-c.radius();
                    exactHit|=clearance<=0;
                    if(clearance<closest) {closest=clearance;closestPose=at+" body="+anchor+" blade="+c.first()+".."+c.second();}
                }
                beforeCaps=caps;
                simpleHit|=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.configured(defaults,3031,dash.index(),new PromisedConsortSourcePose.Point(anchor.x(),0,anchor.z()),0).contains(0,0,playerZ);
            }
            if(!exactHit || !simpleHit) System.out.println("Dash route z="+playerZ+" clearance="+closest+" "+closestPose);
            routeHit&=exactHit && simpleHit;
        }
        check(routeHit,"Real forward dash contacts both modes along the route and at its endpoint");
    }
    private static void combatFixChecks() {
        check(com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorAvailable(true,true,true,100,Long.MAX_VALUE),"Pending threshold request is selectable despite one-shot bookkeeping");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorAvailable(true,false,true,100,Long.MAX_VALUE),"Completed one-shot meteor stays unavailable");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorAvailable(false,true,false,100,0),"Disabled meteor never gates selection");
        check(com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortPhaseGate.meteorAvailable(true,false,true,200,200),"Repeating meteor becomes ready exactly at its cooldown boundary");
        for(long now:new long[]{50_000,5_000_000,60_000_000}) check(!PromisedConsortSourceAi.shootReady(now,0,5_000_000,true),"Continuous arrows cannot replace an in-flight reaction");
        check(!PromisedConsortSourceAi.shootReady(9_999_999,5_000_000,5_000_000,false),"Counter completion starts cooldown");
        check(PromisedConsortSourceAi.shootReady(10_000_000,5_000_000,5_000_000,false),"Cooldown expires without requiring a melee hit");
    }
    private static void groundEffectsChecks() throws Exception {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        check(defaults.flag("hit_detection.simple_ranges"),"Simple area mode is the current default");
        var flags=new java.util.HashMap<>(defaults.flags());flags.put("hit_detection.simple_ranges",false);
        var exact=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(defaults.numbers(),flags);
        check(!exact.flag("hit_detection.simple_ranges"),"Config switches to source trajectory mode");
        var builder=new net.neoforged.neoforge.common.ModConfigSpec.Builder();new com.tonywww.elder_bosses.platforms.config.PromisedConsortConfigValues(builder);var spec=builder.build();
        for(var value:com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.definition().getAsJsonArray("fields")) {
            var row=value.getAsJsonObject();String path=row.get("path").getAsString();
            if(!path.startsWith("ground_areas.") && !path.startsWith("spacing.") && !path.startsWith("visuals.") && !path.contains("simple_") && !path.endsWith("warning_length") && !path.startsWith("hit_detection.")) continue;
            net.neoforged.neoforge.common.ModConfigSpec.ValueSpec registered=spec.getSpec().get("promised_consort.skills."+path);
            check(registered!=null,"New current field registered: "+path);
            check(row.get("type").getAsString().equals("boolean")?registered.getDefault().equals(row.get("default").getAsBoolean()):((Number)registered.getDefault()).doubleValue()==row.get("default").getAsDouble(),"New default matches contract: "+path);
        }
        var keys=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.keys();
        int events=0;for(var clip:PromisedConsortSourceAssets.bank().clips().values()) for(var e:clip.events()) if(e.type()==1) {events++;check(keys.contains("a"+clip.taeId()+"_e"+e.index()),"Every original attack/grab event has an authored ground shape");}
        check(keys.size()==events && events==57,"No unmapped or surplus attack envelopes");
        var point=new PromisedConsortSourcePose.Point(10,64,10);
        var sector=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.Area(com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.ShapeType.SECTOR,point,0,8,1,120,4);
        check(sector.contains(10,64,18) && !sector.contains(10,64,18.01),"Sector radial boundary");
        check(!sector.contains(10,64,9) && !sector.contains(10,69,13),"Sector rejects rear and excessive height");
        var rectangle=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.Area(com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.ShapeType.RECTANGLE,point,90,10,4,360,4);
        check(rectangle.contains(1,64,11.9) && !rectangle.contains(1,64,12.1) && !rectangle.contains(11,64,10),"Rotated forward rectangle boundaries");
        var circle=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.Area(com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.ShapeType.CIRCLE,point,0,6,1,360,6);
        check(circle.contains(4,64,10) && !circle.contains(3.99,64,10),"Circular landing footprint boundary");
        var actor=new Actor(1,0,-1,3000,3000,412);var key=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceIndicators.Key(actor,22);
        var danger=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceIndicators.SavedDanger(key,true,point,0,0,List.of());
        var gson=new com.google.gson.Gson();var saved=new com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceIndicators.SavedState(java.util.Collections.nCopies(1000,danger));
        var state=new net.minecraft.nbt.CompoundTag();byte[] bytes=gson.toJson(saved).getBytes(StandardCharsets.UTF_8);check(bytes.length>65_535,"Large combat warning fixture exceeds string limit");state.putByteArray("State",bytes);
        var restored=gson.fromJson(new String(binaryNbt(state).getByteArray("State"),StandardCharsets.UTF_8),com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceIndicators.SavedState.class);
        check(restored.dangers().equals(saved.dangers()),"Large combat areas retain identity and locked positions without configured dimensions through binary save");
        check(!PromisedConsortSourceAssets.attachments().has(120) && PromisedConsortSourceAssets.attachments().has(300),"Crash dummy120 is absent; real sword anchor remains strict");
        String combat=Files.readString(Path.of("src/main/java/com/tonywww/elder_bosses/boss/promisedconsort/source/PromisedConsortSourceCombat.java"));
        check(combat.contains("tag.putByteArray(\"State\"") && combat.contains("getByteArray(\"State\")"),"Live combat uses byte arrays on both persistence paths");
        String visuals=Files.readString(Path.of("src/main/java/com/tonywww/elder_bosses/boss/promisedconsort/source/PromisedConsortSourceVisuals.java"));
        check(visuals.contains("frame.visualPoint(") && !visuals.contains("frame.point("),"All decorative FX/tracer anchors use the safe cosmetic resolution");
        var model=com.google.gson.JsonParser.parseString(Files.readString(asset("geo/entity/promised_consort.geo.json"))).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        int crown=0,layers=0;for(var b:model.getAsJsonArray("bones")) {var bone=b.getAsJsonObject();String name=bone.get("name").getAsString();if(name.equals("mesh_hair_volume_crown")) {crown=bone.getAsJsonArray("cubes").size();check(bone.get("parent").getAsString().equals("src_231_Miquella_Head"),"Crown follows animated Miquella head");} else if(name.startsWith("mesh_hair_volume_")) layers++;}
        check(crown==4 && layers==100,"Closed crown and additional moving hair layers packaged");
    }
    private static net.minecraft.nbt.CompoundTag binaryNbt(net.minecraft.nbt.CompoundTag tag) throws Exception {
        var bytes=new java.io.ByteArrayOutputStream();net.minecraft.nbt.NbtIo.write(tag,new java.io.DataOutputStream(bytes));
        return net.minecraft.nbt.NbtIo.read(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray())),net.minecraft.nbt.NbtAccounter.unlimitedHeap());
    }
    private static void configPriorityChecks() {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var definition=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.definition();
        check(defaults.number("hit_detection.warning_lead_ticks")==5,"One warning lead retains the current five-tick default");
        for(var value:definition.getAsJsonArray("fields")) {
            String key=value.getAsJsonObject().get("path").getAsString();
            check(!key.endsWith(".max_hits_per_target") && !key.endsWith(".target_lock_lead_ticks") && !key.endsWith(".targeted_landing")
                    && !(key.startsWith("animations.") && key.endsWith(".warning_lead_ticks"))
                    && !key.matches("animations\\.a20011\\.(windup|active|recovery)_ticks"),"Obsolete source snapshot field removed: "+key);
        }
        for(var entry:definition.getAsJsonObject("constants").entrySet()) if(entry.getKey().endsWith(".max_hits_per_target"))
            check(defaults.number(entry.getKey())==1,"All hit windows retain one hit per immunity interval: "+entry.getKey());
        for(var entry:definition.getAsJsonObject("constant_flags").entrySet())
            check(defaults.flag(entry.getKey())==entry.getValue().getAsBoolean(),"Authored landing flag is retained: "+entry.getKey());
        for(int id:new int[]{3028,3031,3032}) check(defaults.flag(defaults.segment(id)+"targeted_landing"),"Mandatory dash/dive target anchoring remains enabled: "+id);
        var clip=PromisedConsortSourceAssets.bank().requireClip(20011);
        for(int ticks:new int[]{70,140,280}) {
            var config=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(defaults.numbers(),defaults.flags(),ticks);
            var playback=new PromisedConsortSourcePlayback(new Actor(1,0,-1,20011,clip.hkxId(),413),1_000_000,1,0,config.warp(20011));
            check(playback.worldAtSource(clip.durationMicros())==1_000_000+ticks*50_000L,"Source actor ends at the sole configured cinematic duration");
            for(double stage:new double[]{1.1,1.6,2.1,4.8,6,7}) {
                long world=1_000_000+Math.round(stage/7*ticks*50_000L);
                check(Math.abs(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.seconds(playback,world)-stage)<1e-5,
                        "Body, lights, appearance, dialogue and finish share the scaled cinematic clock");
            }
        }
    }
    private static void priorityChecks() {
        var defaults=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var definition=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.definition();
        check(definition.getAsJsonObject("entries").size()==22,"Only 22 original attack entries are registered");
        check(defaults.numbers().size()+defaults.flags().size()==definition.getAsJsonArray("fields").size(),"Every field is unique and present in the encounter snapshot");
        var builder=new net.neoforged.neoforge.common.ModConfigSpec.Builder();
        new com.tonywww.elder_bosses.platforms.config.PromisedConsortConfigValues(builder);
        var spec=builder.build();
        var presentation=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(
                SourceTimelineCheck.class.getResourceAsStream("/assets/elder_bosses/config/presentation.json"),StandardCharsets.UTF_8)).getAsJsonObject();
        for(var field:definition.getAsJsonArray("fields")) {
            var row=field.getAsJsonObject();String path=row.get("path").getAsString();
            String publicPath="promised_consort.skills."+path;
            var entry=java.util.regex.Pattern.compile("entries.act(\\d+)\\.").matcher(path);
            if(entry.find()) publicPath=publicPath.replace("entries.act"+entry.group(1)+".","entries."+definition.getAsJsonObject("entries").get(entry.group(1)).getAsString()+".");
            net.neoforged.neoforge.common.ModConfigSpec.ValueSpec registered=spec.getSpec().get(publicPath);
            if(!presentation.getAsJsonObject("values").has(publicPath)) {check(registered==null,"Internal execution field is not registered: "+path);continue;}
            check(registered!=null,"Current config field is registered: "+path);
            Object actual=registered.getDefault();
            check(row.get("type").getAsString().equals("boolean")?actual.equals(row.get("default").getAsBoolean()):Math.abs(((Number)actual).doubleValue()-row.get("default").getAsDouble())<1e-9,"Registered default matches current contract: "+path);
        }
        check(spec.getSpec().get("promised_consort.skills.left_combo_cross")==null && spec.getSpec().get("promised_consort.skills.left_combo_cross_ranged")==null,"Removed project skill and ranged variant fields are not registered");
        var bank=defaults.configure(PromisedConsortSourceAssets.bank());
        for(var clip:bank.clips().values()) {
            var warp=defaults.warp(clip.taeId());
            for(long t:new long[]{0,clip.durationMicros()/2,clip.durationMicros(),clip.durationMicros()+100_000})
                check(Math.abs(warp.sourceAt(warp.gameAt(t))-t)<=1,"Current configured phase clock is reversible: "+clip.taeId());
        }
        var numbers=new java.util.LinkedHashMap<>(defaults.numbers());
        String prefix=defaults.segment(3010);
        numbers.put(prefix+"windup_ticks",defaults.number(prefix+"windup_ticks")*2);
        numbers.put(prefix+"active_ticks",defaults.number(prefix+"active_ticks")*3);
        numbers.put(prefix+"recovery_ticks",defaults.number(prefix+"recovery_ticks")*.5);
        var configured=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(numbers,defaults.flags());
        var session=new PromisedConsortSourceSession(configured.configure(PromisedConsortSourceAssets.bank()));
        var update=session.start(PromisedConsortSourceAi.entry(5,context(8,.8,false),()->100),12,412,1_000_000,1);
        var playback=PromisedConsortSourcePlayback.of(update.started().get(0));
        var warp=configured.warp(3010);var clip=bank.requireClip(3010);
        check(playback.warp().equals(warp) && PromisedConsortSourcePlayback.decode(playback.encode()).equals(playback),"Configured clock is carried atomically to client pose playback");
        long source=clip.durationMicros()/2,world=playback.worldAtSource(source);
        check(Math.abs(playback.sourceMicros(world)-source)<=1,"Configured event and pose clocks agree");
        session.advance(world);
        check(Math.abs(session.snapshot(world).actors().get(0).sourceMicros()-source)<=1,"Session cursor follows the same configured clock");
        var resumed=new PromisedConsortSourceSession(configured.configure(PromisedConsortSourceAssets.bank()));resumed.restore(session.save(),2_000_000);
        check(resumed.advance(world+2_000_000).events().isEmpty(),"Retimed restore does not replay current attack events");
        numbers.put(prefix+"active_ticks",Double.NaN);boolean rejected=false;
        try {new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(numbers,defaults.flags());}catch(IllegalArgumentException expected) {rejected=true;}
        check(rejected,"Non-finite config is rejected before execution");
        int grids=0;
        var ffx=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.get();
        for(int id:List.of(652222,652252,652263,652285,652295)) for(var node:ffx.nodes(id)) for(var action:node.actions()) {
            if(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.field(action,"totalFrames",0,1)<=1) continue;
            grids++;var cell=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.atlasCell(action,.4,.3,.2,12345);
            check(cell.u0()>=0 && cell.v0()>=0 && cell.u1()<=1 && cell.v1()<=1 && (cell.u1()-cell.u0())*(cell.v1()-cell.v0())<.99,"Original multi-frame texture selects a single sprite cell");
            check(cell.equals(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.atlasCell(action,.4,.3,.2,12345)),"Particle frame is stable for the same source seed");
        }
        check(grids>0,"Original decoded FXR sprite sheets were exercised");
        var pose=PromisedConsortSourceAssets.pose(3010);
        for(long t:new long[]{0,800_000,1_333_333,1_733_333,clip.durationMicros()}) {
            double sole=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.soleY(pose.sample(t),pose.masterTranslationDelta(t).y());
            check(Double.isFinite(sole),"Source heel and toe grounding remains finite across the jump");
        }
        for(int dummy:List.of(300,10,310,20)) check(!PromisedConsortSourceAssets.attachments().require(dummy).isEmpty(),"Full blade base/tip uses an original attachment: "+dummy);
    }

    private static void executionChecks(Path path) throws Exception {
        var bank=PromisedConsortSourceAssets.bank();var data=PromisedConsortSourceExecutionData.get();
        shootChecks(bank);
        var ffx=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.get();
        check(ffx.has(652295) && ffx.has(4080),"Original charm and bleed status FXR resources are present");
        for(var clip:bank.clips().values()) for(var event:clip.events()) if(event.type()==96 || event.type()==118) {
            int fx=PromisedConsortSourceExecutionData.integer(data.eventFields(clip.taeId(),event.index()),"FFX ID");
            check(fx<0 || ffx.has(fx),"Every positive source TAE special effect resolves: "+fx);
        }
        for(int fx:List.of(652222,652252,652263,652285,652295)) for(var node:ffx.nodes(fx)) {
            var a=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.particle(node,.4,.7,12345);
            check(Double.isFinite(a.x()+a.y()+a.z()+a.gravity()),"Decoded emitter/motion remains finite");
            check(a.equals(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.particle(node,.4,.7,12345)),"Same source emission retains deterministic position");
        }
        for(int tae:List.of(20010,20011,20012,3033,3034,6000,6002,6003,8700)) check(data.behavior(tae).exitAtEnd(),"Resolved original exit "+tae);
        check(data.behavior(30010).looping() && !data.behavior(30010).exitAtEnd(),"Cutscene wait is a loop, not a timed combat opener");
        check(data.behavior(20).looping(),"Non-riding original idle selected");
        check(!data.hasBullet(205220301),"Original missing child bullet is not fabricated");
        check(data.effectDuration(20011573)==150 && data.effectDuration(20011575)==120 && data.effectDuration(20011598)==70,"Original finite cooldown effect lifetime");
        var min=new PromisedConsortSourcePose.Point(0,0,0);var max=new PromisedConsortSourcePose.Point(1,1,1);
        check(PromisedConsortSourceCollision.distanceSquared(new PromisedConsortSourcePose.Point(-1,.5,.5),new PromisedConsortSourcePose.Point(2,.5,.5),min,max)==0,"Capsule crosses box");
        double corner=PromisedConsortSourceCollision.distanceSquared(new PromisedConsortSourcePose.Point(-.9,-.9,.5),new PromisedConsortSourcePose.Point(-.9,-.9,.5),min,max);
        check(Math.abs(corner-1.62)<1e-9,"Rounded capsule corner rejects inflated-AABB false hit");
        check(PromisedConsortSourceCollision.distanceSquared(new PromisedConsortSourcePose.Point(.5,.5,.5),new PromisedConsortSourcePose.Point(.5,.5,.5),min,max)==0,"Zero-length inside capsule");
        var motion=bank.motions().get(3017);
        check(Math.abs(motion.yawDeltaDegrees(bank.requireClip(3017).durationMicros())+180)<.01,"Extracted fourth channel keeps original signed negative pi rotation");
        var entry=PromisedConsortSourceAi.entry(18,new PromisedConsortSourceAi.Context(5,.4,false,Set.of(20011599),Set.of()),()->100);
        var session=new PromisedConsortSourceSession(bank);session.start(entry,9,413,1_000_000,1);session.advance(2_500_000);
        var json=new com.google.gson.Gson();var saved=json.fromJson(json.toJson(session.save()),PromisedConsortSourceSession.SavedState.class);
        var resumed=new PromisedConsortSourceSession(bank);resumed.restore(saved,5_000_000);
        check(resumed.advance(7_500_000).events().isEmpty(),"Saved source cursor does not replay edges at resumed time");
        var expected=session.advance(2_550_000);var actual=resumed.advance(7_550_000);
        check(expected.events().stream().map(x->x.crossing().identity()).toList().equals(actual.events().stream().map(x->x.crossing().identity()).toList()),"Source clone identities survive restore");
        check(expected.events().stream().map(x->x.worldMicros()+5_000_000).toList().equals(actual.events().stream().map(x->x.worldMicros()).toList()),"Source restore rebases clocks once");
        var player=PromisedConsortSourcePlayerPose.get();
        check(player.matrix(player.bone("Head"),1_000_000).m31()>3,"Source player body lift is preserved");
        check(player.matrix(player.bone("Head"),9_333_333).m31()<1,"Source player descent is preserved");
        try(var reader=Files.newBufferedReader(path.getParent().resolve("source_player_grab_pose.json"))) {
            var doc=com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            check(doc.getAsJsonObject("charm_death_gate").get("frame").getAsInt()==280,"Charm death uses original EZ state flag frame280");
            check(doc.getAsJsonObject("input_release_gate").get("frame").getAsInt()==290,"Player input unlock uses source frame290");
        }
    }
    private static void grabPresentationChecks() throws Exception {
        var player=PromisedConsortSourcePlayerPose.get();
        var names=List.of("Pelvis","Spine","Spine1","Head","L_UpperArm","L_Forearm","R_UpperArm","R_Forearm","L_Thigh","L_Calf","R_Thigh","R_Calf");
        var doc=com.google.gson.JsonParser.parseString(Files.readString(asset("boss/promised_consort/source_player_grab_pose.json"))).getAsJsonObject();
        var raw=doc.getAsJsonArray("frames_affine_row_major");
        for(int frame:new int[]{0,40,41,180,280}) {
            var pose=player.sample(Math.round(frame*11_000_000.0/330));
            for(String name:names) {
                int bone=player.bone(name);var expected=raw.get(frame).getAsJsonArray().get(bone).getAsJsonArray();var matrix=pose.matrix(bone);
                double error=0;for(int r=0;r<4;r++) for(int c=0;c<4;c++) error=Math.max(error,Math.abs(matrix.get(c,r)-expected.get(r*4+c).getAsDouble()));
                check(error<.0001,"Local TRS reconstruction retains the authored frame: "+name+" / "+frame+" / "+error);
            }
        }
        for(long time:new long[]{0,1_333_333,1_341_667,1_350_000,1_358_333,3_000_000,6_033_333,9_333_333,9_666_667}) {
            var sample=player.sample(time);
            for(String name:names) {
                var matrix=sample.matrix(player.bone(name));
                check(Math.abs(matrix.determinant3x3()-1)<.0001,"Fast rotations do not flatten visible body parts: "+name);
            }
            for(String[] pair:new String[][]{{"Pelvis","Head"},{"L_UpperArm","L_Elbow"},{"L_Forearm","L_Hand"},{"R_UpperArm","R_Elbow"},{"R_Forearm","R_Hand"},{"L_Thigh","L_Knee"},{"L_Calf","L_Foot"},{"R_Thigh","R_Knee"},{"R_Calf","R_Foot"}}) {
                int bone=player.bone(pair[0]),end=player.bone(pair[1]);int pixels=pair[0].equals("Pelvis")?12:6;
                var bind=player.bind(end).sub(player.bind(bone));float length=bind.length();bind.normalize();
                var x=new org.joml.Vector3f(bind).cross(new org.joml.Vector3f(0,0,1)).normalize();var z=new org.joml.Vector3f(x).cross(bind).normalize();
                var basis=new org.joml.Matrix4f().setColumn(0,new org.joml.Vector4f(x.mul(.8f),0)).setColumn(1,new org.joml.Vector4f(bind.mul(length*16/pixels),0)).setColumn(2,new org.joml.Vector4f(z.mul(.8f),0));
                var matrix=sample.segment(bone,end,basis,pixels);
                var fitted=matrix.transformPosition(new org.joml.Vector3f(0,pixels/16f,0));var expected=sample.matrix(end).getTranslation(new org.joml.Vector3f());
                check(fitted.distance(expected)<.00001,"Skin and armor segments meet their animated endpoint: "+pair[0]);
                var xx=new org.joml.Vector3f(matrix.m00(),matrix.m01(),matrix.m02());var yy=new org.joml.Vector3f(matrix.m10(),matrix.m11(),matrix.m12());var zz=new org.joml.Vector3f(matrix.m20(),matrix.m21(),matrix.m22());
                check(Math.abs(xx.dot(yy))<.00001 && Math.abs(zz.dot(yy))<.00001 && Math.abs(xx.dot(zz))<.00001,"Fitted cubes remain orthogonal through the grab");
            }
        }
        var fx=PromisedConsortSourceFfx.get();int glyphs=0;
        for(var node:fx.nodes(652295)) {
            var appearance=node.appearance();if(appearance==null || !appearance.get("name").getAsString().equals("MultiTextureBillboardEx")) continue;
            int first=(int)PromisedConsortSourceFfx.field(appearance,"layer1",0,0),glyph=first==1?(int)PromisedConsortSourceFfx.field(appearance,"layer2",0,0):first;
            check(glyph==60670,"Every charm multi-layer billboard resolves to the original glyph rather than the solid white base");glyphs++;
        }
        check(glyphs==4,"All four original charm glyph layers receive transparency adaptation");
        var shader=com.google.gson.JsonParser.parseString(Files.readString(asset("shaders/core/consort_source_mask.json"))).getAsJsonObject();
        check(shader.getAsJsonObject("blend").get("dstrgb").getAsString().equals("1-srcalpha"),"Charm mask uses normal alpha compositing");
    }
    private static void shootChecks(PromisedConsortSourceBank bank) {
        var near=PromisedConsortSourceAi.onShoot(context(8,.8,false),()->30,()->.5);
        check(!near.clearSubGoals() && near.sourceSegments().equals(List.of(3009)),"Near Shoot appends stomp without clearing old goals");
        check(PromisedConsortSourceAi.onShoot(context(8,.8,false),()->31,()->.5).sourceSegments().isEmpty(),"Near Shoot 31 does not invent a reaction");
        var walk=PromisedConsortSourceAi.onShoot(context(15,.8,false),()->70,()->.5);
        check(walk.clearSubGoals() && Math.abs(walk.approachSeconds()-1.4)<1e-9,"Medium Shoot 70 selects original .8..2 second walking goal");
        check(PromisedConsortSourceAi.onShoot(context(15.001,.8,false),()->30,()->0).approachSeconds()==.8,"Far Shoot 30 preserves its lower approach threshold");
        for(int roll:new int[]{25,26,50,51,75,76}) {
            int[] values={100,100,roll};int[] cursor={0};
            var shot=PromisedConsortSourceAi.onShoot(context(20,.4,false,20011599),()->values[cursor[0]++],()->.5);
            check(shot.sourceSegments().equals(List.of(roll<=25?3022:roll<=50?3023:roll<=75?3031:3032)),"Phase2 Shoot quartile boundary "+roll);
            check(cursor[0]==3,"Shoot keeps its unused second random roll");
        }
        var session=new PromisedConsortSourceSession(bank);
        session.start(PromisedConsortSourceAi.entry(1,context(5,.8,false),()->100),1,412,0,1);
        check(session.shoot(session.bodyActor().orElseThrow(),near),"Shoot accepts the actual body identity");
        check(session.snapshot(0).pendingSegments().equals(List.of(3001,3009)),"Shoot keeps the previous continuation before appended stomp");
        var far=new PromisedConsortSourceAi.Shoot(true,List.of(3032),Set.of(20011551),0);
        session.shoot(session.bodyActor().orElseThrow(),far);
        check(session.snapshot(0).pendingSegments().equals(List.of(3032)),"Far Shoot atomically replaces queued goals");
    }
    private static void playbackChecks(Path work) throws Exception {
        var bank=PromisedConsortSourceAssets.bank();
        check(bank.clips().size()==81,"Packaged source bank has every TAE identity");
        var rig=com.google.gson.JsonParser.parseString(Files.readString(asset("boss/promised_consort/rig/source_bone_map.json"))).getAsJsonObject();
        var bind=rig.getAsJsonArray("bones").get(0).getAsJsonObject().getAsJsonArray("bind_world_position");
        for (int tae : List.of(3010,3020,3026,20002,20012)) {
            int hkx=bank.requireClip(tae).hkxId();
            var playback=new PromisedConsortSourcePlayback(new Actor(7,2,tae==20002 ? 3 : -1,tae,hkx,413),1_025_000,1.5);
            check(PromisedConsortSourcePlayback.decode(playback.encode()).equals(playback),"Atomic actor/clock NBT roundtrip");
            check(playback.sourceMicros(1_000_000)==0,"Future actor start holds its first pose");
            check(playback.sourceMicros(1_075_000)==75_000,"Sub-tick start and speed survive sync");
            check(playback.animationTicks(21,.5)==1.5,"Client clock uses the clone's own sub-tick origin");
            check(playback.animationClip().endsWith(String.format(java.util.Locale.ROOT,"%06d",playback.poseId())),"Actor plays its production pose from the original TAE identity");
            var pose=PromisedConsortSourceAssets.pose(hkx);
            for (long local : new long[]{0,600_000,1_400_000,2_200_000}) {
                long world=playback.startWorldMicros()+(long)Math.ceil(local/playback.speed());
                long actualTime=playback.sourceMicros(world);
                var master=pose.masterTranslationDelta(actualTime);
                var joint=pose.sample(actualTime).joint(0);
                check(Math.abs(joint.x()-bind.get(0).getAsDouble()-master.x())<1e-9
                        && Math.abs(joint.y()-bind.get(1).getAsDouble()-master.y())<1e-9
                        && Math.abs(joint.z()-bind.get(2).getAsDouble()-master.z())<1e-9,
                        "Transferred Master delta matches full affine pose without removing rotation/scale");
                for (double yaw : new double[]{0,90}) {
                    var extracted=bank.motions().get(tae).displacement(actualTime,yaw);
                    var transferred=playback.displacement(world,yaw);
                    var worldJoint=pose.sample(actualTime).worldPoint(0,new PromisedConsortSourcePose.Point(
                            bind.get(0).getAsDouble(),bind.get(1).getAsDouble(),bind.get(2).getAsDouble()),
                            new PromisedConsortSourcePose.Point(0,0,0),extracted,yaw);
                    double angle=Math.toRadians(yaw);
                    double bx=bind.get(0).getAsDouble()*Math.cos(angle)+bind.get(2).getAsDouble()*Math.sin(angle);
                    double bz=bind.get(0).getAsDouble()*Math.sin(angle)-bind.get(2).getAsDouble()*Math.cos(angle);
                    check(Math.abs(worldJoint.x()-transferred.x-bx)<1e-9
                            && Math.abs(worldJoint.y()-transferred.y-bind.get(1).getAsDouble())<1e-9
                            && Math.abs(worldJoint.z()-transferred.z-bz)<1e-9,
                            "Entity transfer and compensated renderer preserve the same world Master location");
                }
            }
        }
        check(PromisedConsortSourceAssets.pose(3010).masterTranslationDelta(1_400_000).y()>2,
                "3010 body jump remains present when extractedMotion has no vertical path");
        boolean mismatch=false;
        try { new PromisedConsortSourcePlayback(new Actor(1,0,-1,20012,20012,413),0,1); }
        catch (IllegalArgumentException expected) { mismatch=true; }
        check(mismatch,"Imported TAE cannot masquerade as a different pose source");
    }

    private static void hitVolumeChecks(Path work,PromisedConsortSourceBank sourceBank) throws Exception {
        PromisedConsortSourceHitVolumes volumes;
        PromisedConsortSourceAttachments attachments;
        PromisedConsortSourcePose pose;
        try (var input=Files.newBufferedReader(asset("boss/promised_consort/combat_contracts.json"))) {
            volumes=PromisedConsortSourceHitVolumes.load(input);
        }
        try (var rig=Files.newBufferedReader(asset("boss/promised_consort/rig/source_bone_map.json"));
             var input=Files.newBufferedReader(asset("boss/promised_consort/rig/attachments.json"))) {
            attachments=PromisedConsortSourceAttachments.load(rig,input);
        }
        try (var rig=Files.newBufferedReader(asset("boss/promised_consort/rig/source_bone_map.json"));
             var geo=Files.newBufferedReader(asset("geo/entity/promised_consort.geo.json"));
             var animation=Files.newBufferedReader(asset("animations/entity/promised_consort/source_003007.animation.json"))) {
            pose=PromisedConsortSourcePose.load(rig,geo,animation,3007);
        }
        var attack=volumes.require(3007,25);
        check(attack.id()==5220170 && attack.damage().physical()==250 && attack.primitives().size()==2,"Original fast slash keeps its actual attack parameter and two sword capsules");
        var local=volumes.capsules(3007,25,attachments,pose.sample(600_000),new PromisedConsortSourcePose.Point(0,0,0),new PromisedConsortSourceMotion.Displacement(0,0,0),0);
        var moved=volumes.capsules(3007,25,attachments,pose.sample(600_000),new PromisedConsortSourcePose.Point(10,20,30),new PromisedConsortSourceMotion.Displacement(1,2,3),0);
        check(local.size()==2 && Math.abs(local.get(0).radius()-.85)<1e-9,"Original primitive radius is retained in shared world units");
        check(Math.abs(moved.get(0).first().y()-local.get(0).first().y()-22)<1e-9,"Sword collision shares body pose and exactly one entity/root vertical displacement");
        int otherEvent=sourceBank.requireClip(3010).events().stream().filter(e->e.type()==1).findFirst().orElseThrow().index();
        boolean rejected=false;
        try { volumes.capsules(3010,otherEvent,attachments,pose.sample(600_000),new PromisedConsortSourcePose.Point(0,0,0),new PromisedConsortSourceMotion.Displacement(0,0,0),0); }
        catch(IllegalArgumentException expected) { rejected=true; }
        check(rejected,"A hit window cannot silently use another actor/segment's HKX pose");
    }

    private static void attachmentChecks(Path work) throws Exception {
        PromisedConsortSourceAttachments attachments;
        try (var rig=Files.newBufferedReader(asset("boss/promised_consort/rig/source_bone_map.json"));
             var input=Files.newBufferedReader(asset("boss/promised_consort/rig/attachments.json"))) {
            attachments=PromisedConsortSourceAttachments.load(rig,input);
        }
        check(attachments.require(200).size()>1,"Repeated body dummy200 preserves every original point");
        check(attachments.require(231).get(0).sourceBone().isEmpty(),"Grab dummy231 is not Miquella head bone231");
        check(attachments.require(312).get(0).sourceBone().orElseThrow()==81,"Left sword dummy312 binds source L_Sword81");
        check(attachments.require(302).get(0).sourceBone().orElseThrow()==364,"Right sword dummy302 binds source R_Sword364");
    }

    private static void shortRecoveryChecks() {
        var settings=com.tonywww.elder_bosses.boss.promisedconsort.controller.PromisedConsortBurstCadence.Settings.defaults();
        check(settings.minimumRestTicks()==6 && settings.maximumRestTicks()==9,"Post-burst rest is now 0.3-0.45 seconds");
        for(int seed=0;seed<20;seed++) {
            var cadence=new com.tonywww.elder_bosses.boss.promisedconsort.controller.PromisedConsortBurstCadence(settings);
            cadence.start(seed);int count=cadence.remaining();
            check(count>=2 && count<=4,"Burst length changed");
            for(int i=0;i<count;i++) {
                var delay=cadence.complete(seed+i);
                check(delay.breathing()==(i==count-1),"Rest started before the burst ended");
                check(delay.ticks()>=(delay.breathing()?6:0) && delay.ticks()<=(delay.breathing()?9:2),"Wrong delay range");
            }
        }
        var bank=PromisedConsortSourceAssets.bank();
        for(int state:new int[]{412,413}) for(double speed:new double[]{.5,1,2}) {
            var session=new PromisedConsortSourceSession(bank);
            var actor=session.start(new PromisedConsortSourceAi.Entry(3,List.of(3008),Set.of(),null,""),1,state,0,speed).started().get(0).actor();
            long last=bank.requireClip(3008).events().stream().filter(e->e.appliesTo(state)
                    && (e.type()==1 || e.type()==2 || e.type()==66 || e.type()==67))
                    .mapToLong(e->e.type()==1?e.endMicros():e.startMicros()).max().orElseThrow();
            long ready=(long)Math.ceil(last/speed)+300_000;
            session.advance(ready-1);
            check(!session.recoveryReady(actor,ready-1),"Recovery ignored real-time minimum or a future hit");
            long release=Math.max(ready,(long)Math.ceil(1_166_667/speed));session.advance(release);
            check(session.recoveryReady(actor,release),"Final slash still waits for the long idle tail");
            check(release<bank.requireClip(3008).durationMicros()/speed,"Short recovery failed to save time");
            session.engineExit(actor,release);
            check(session.bodyActor().isEmpty(),"Short recovery retained the old body pose");
        }
        var queued=new PromisedConsortSourceSession(bank);
        var actor=queued.start(new PromisedConsortSourceAi.Entry(3,List.of(3008,3000),Set.of(),null,""),1,412,0,1).started().get(0).actor();
        queued.advance(2_000_000);
        check(!queued.recoveryReady(actor,2_000_000),"Recovery skipped a pending native combo segment");
    }

    private static void controllerChecks(PromisedConsortSourceBank bank) {
        class SourceHost implements PromisedConsortSourceController.Host {
            long time; int approaches,dispatched; final Set<Integer> active=new HashSet<>(Set.of(20011576));
            final Set<Integer> activated=new HashSet<>(); PromisedConsortSourceSession.Snapshot snapshot;
            PromisedConsortSourceAi.Shoot queuedShoot; int suppressedShots;
            boolean completeAtEnd,selection=true,approachReady=true,engineReady,shortRecovery;
            int completed;
            java.util.Map<Integer,Double> weights;
            public long worldMicros() { return time; }
            public PromisedConsortSourceAi.Context context() { return new PromisedConsortSourceAi.Context(5,.7,false,active,Set.of()); }
            public PromisedConsortSourceAi.Rolls rolls() { return ()->100; }
            public PromisedConsortSourceAi.CoolTime coolTime() { return (animation,seconds,weight,floor)->animation==3007 ? weight : 0; }
            public double selectionRoll() { return .5; }
            public double sourceSpeed() { return 1; }
            public boolean allowSelection() { return selection; }
            public boolean allowShortRecovery(Actor actor) { return shortRecovery; }
            public java.util.Map<Integer,Double> selectionWeights(java.util.Map<Integer,Double> original) {return weights==null?original:weights;}
            public void beginApproachOrEngineGoal(PromisedConsortSourceAi.Entry entry) { approaches++; }
            public boolean approachComplete(PromisedConsortSourceAi.Entry entry) { return approachReady; }
            public boolean engineGoalComplete(PromisedConsortSourceAi.Entry entry) { return engineReady; }
            public void bodyEntryCompleted(PromisedConsortSourceAi.Entry entry) {completed++;}
            public void dispatch(PromisedConsortSourceSession.Update update) {
                dispatched+=update.started().size()+update.events().size()+update.ended().size();
                for (var notice : update.events()) if (notice.crossing().event().referenceId()==20011552) {
                    if (notice.crossing().identity().edge()==Edge.ENTER) { active.add(20011552); activated.add(20011552); }
                    else active.remove(20011552);
                }
            }
            public Set<Integer> activatedBodyEffects() { return activated; }
            public java.util.Optional<PromisedConsortSourceAi.Shoot> pollShootReaction(boolean effectInterrupt) {
                var result=queuedShoot;queuedShoot=null;
                if(result!=null && effectInterrupt) {suppressedShots++;return java.util.Optional.empty();}
                return java.util.Optional.ofNullable(result);
            }
            public void setSourceTimer(int slot,double seconds) {}
            public boolean bodyEngineExited(Actor actor) {
                return completeAtEnd && snapshot.actors().stream().filter(a->a.actor().equals(actor))
                        .anyMatch(a->time-a.startWorldMicros()>=bank.requireClip(actor.taeId()).durationMicros());
            }
            public void synchronize(PromisedConsortSourceSession.Snapshot value) { snapshot=value; }
            void at(long value) { time=value; activated.clear(); }
        }
        var host=new SourceHost(); var controller=new PromisedConsortSourceController(host,bank);
        host.approachReady=false;
        controller.tick();
        check(host.approaches==1 && controller.entry().orElseThrow().act()==3,"Source AI selection requests its actual approach goal");
        check(host.snapshot.actors().isEmpty(),"Selection cannot start a pose before the approach adapter responds");
        host.approachReady=true;host.at(50_000); controller.tick();
        check(host.snapshot.actors().get(0).actor().taeId()==3007,"Completed approach starts exact source3007");
        controller.shoot(new PromisedConsortSourceAi.Shoot(true,List.of(),Set.of(),1.4));
        check(controller.save().shootApproach()!=null && controller.save().shootCancellation(),"A previous Shoot can queue approach through the new-attack gate");
        host.queuedShoot=new PromisedConsortSourceAi.Shoot(true,List.of(3032),Set.of(20011551),0);
        host.at(1_700_000); controller.tick();
        check(host.snapshot.actors().get(0).actor().taeId()==3008,"TAE observer plus HKS continuation gate drives quick-slash finisher");
        check(host.suppressedShots==1,"Original observed-effect Interrupt branch takes priority over same-frame Shoot");
        check(host.queuedShoot==null && !controller.save().shootCancellation(),"Suppressed Shoot is consumed without leaving a cancellation behind");
        check(controller.save().shootApproach()==null,"Effect ClearSubGoal also clears an earlier queued Shoot approach");
        check(host.snapshot.actors().get(0).sourceMicros()==0 && !host.snapshot.actors().get(0).activeEvents().isEmpty(),"New segment pre-roll enters at activation without a one-tick delay");
        int dispatched=host.dispatched; controller.tick();
        check(host.dispatched==dispatched,"Controller cannot run twice at the same server timestamp");
        host.queuedShoot=new PromisedConsortSourceAi.Shoot(true,List.of(3032),Set.of(20011551),0);
        host.at(1_750_000);host.active.add(20011577);host.activated.add(20011577);controller.tick();
        check(host.queuedShoot==null && host.suppressedShots==1,"Unobserved effect cannot suppress the next frame's Shoot");
        check(host.snapshot.pendingSegments().contains(3032) || host.snapshot.actors().stream().anyMatch(a->a.actor().taeId()==3032),"Shoot still applies through its actual new-attack gate when no observed activation wins");
        controller.cancel();
        check(host.snapshot.actors().isEmpty(),"Controller cancel synchronizes cleared actors");
        host.completeAtEnd=true;host.selection=false;
        for(int tae:new int[]{3000,3001,3002,3007,3008,3014,3015,3016,3024,20011}) {
            controller.startScript(tae);
            long end=host.time+bank.requireClip(tae).durationMicros();
            host.at(end-1);controller.tick();
            check(host.snapshot.actors().stream().anyMatch(a->a.actor().slot()==-1),"Source "+tae+" keeps its body until completion");
            host.at(end);controller.tick();
            check(controller.entry().isEmpty() && host.snapshot.actors().stream().noneMatch(a->a.actor().slot()==-1),
                    "Source "+tae+" releases its final body pose in the completion tick");
            controller.cancel();
        }
        var immediate=new SourceHost();var immediateController=new PromisedConsortSourceController(immediate,bank);
        immediateController.tick();
        check(immediate.snapshot.actors().stream().anyMatch(a->a.actor().taeId()==3007),"A ready selected attack starts in the selection tick");
        immediateController.cancel();immediate.completeAtEnd=true;immediate.selection=false;
        immediateController.startScript(20010);
        immediate.at(bank.requireClip(20010).durationMicros());immediate.selection=true;immediateController.tick();
        check(immediate.completed==1,"Opening completion releases the script before ordinary selection");
        check(immediate.snapshot.actors().stream().anyMatch(a->a.actor().taeId()==3007),"Opening hands off to a ready attack in its completion tick");
        var facing=new SourceHost();facing.engineReady=true;facing.weights=java.util.Map.of(43,100.0);
        var facingController=new PromisedConsortSourceController(facing,bank);facingController.tick();
        check(facing.approaches==8,"Repeated immediate engine goals obey the per-tick decision budget");
        var shortHost=new SourceHost();shortHost.selection=false;shortHost.shortRecovery=true;
        var shortController=new PromisedConsortSourceController(shortHost,bank);
        shortController.startEntry(new PromisedConsortSourceAi.Entry(3,List.of(3008),Set.of(),null,""));
        shortHost.at(1_000_000);shortController.tick();
        check(!shortHost.snapshot.actors().isEmpty(),"Short recovery cut through the active slash");
        shortHost.at(2_000_000);shortController.tick();
        check(shortHost.snapshot.actors().isEmpty() && shortHost.completed==1,"Completed chain did not release before its full animation duration");
    }

    private static void arenaTimingRangeChecks() throws Exception {
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        var numbers=new java.util.HashMap<>(config.numbers());numbers.put("range_percent",150.0);
        var larger=new com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot(numbers,config.flags());
        check(config.rangeFactor()==1 && larger.rangeFactor()==1.5,"One percentage controls all authored hit geometry");
        var anchor=new PromisedConsortSourcePose.Point(10,64,20);
        for(var clip:PromisedConsortSourceAssets.bank().clips().values()) {
            check(Math.abs(larger.range(clip.taeId())/config.range(clip.taeId())-1.5)<1e-10,"Range scales trajectory radii and endpoints for "+clip.taeId());
            check(larger.motionScale(clip.taeId())==config.motionScale(clip.taeId()) && larger.warp(clip.taeId()).equals(config.warp(clip.taeId())),"Range never changes root motion or event speed: "+clip.taeId());
            for(var e:clip.events()) if(e.type()==1) {
                var base=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.configured(config,clip.taeId(),e.index(),anchor,38);
                var big=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.configured(larger,clip.taeId(),e.index(),anchor,38);
                check(Math.abs(big.length()/base.length()-1.5)<1e-10 && Math.abs(big.width()/base.width()-1.5)<1e-10 && Math.abs(big.height()/base.height()-1.5)<1e-10,"Flat warnings and simple hit areas share percentage: "+clip.taeId()+"/"+e.index());
                check(big.angle()==base.angle() && big.yaw()==base.yaw() && Math.abs(big.anchor().x()-anchor.x()-(base.anchor().x()-anchor.x())*1.5)<1e-10,"Authored angle stays fixed while forward extent scales");
            }
        }
        var clip=PromisedConsortSourceAssets.bank().requireClip(3021);
        long ascent=clip.events().stream().filter(e->e.type()==96 && PromisedConsortSourceExecutionData.integer(PromisedConsortSourceExecutionData.get().eventFields(3021,e.index()),"FFX ID")==652215).mapToLong(Event::startMicros).min().orElseThrow();
        check(ascent==com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.STARFALL_ASCENT,"Warning is tied to the original ascent beat");
        for(double speed:new double[]{.5,1,2}) {
            var playback=new PromisedConsortSourcePlayback(new Actor(17,0,-1,3021,clip.hkxId(),413),9_000_000,speed,0,config.warp(3021));
            check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceLanding.warningAt(playback)-playback.worldAtSource(ascent)==750_000,"Warning delay is 0.75 real game seconds at speed "+speed);
        }
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceActivation.inside(24,32,0,0,40),"Arena circle includes its boundary");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceActivation.inside(24.01,32,0,0,40),"Players outside the arena cannot auto-start");
        long born=7_000_000,stop=born+1_000_000;
        check(PromisedConsortSourceFfx.gravityOpacity(born,stop,born)==0 && PromisedConsortSourceFfx.gravityOpacity(born,stop,born+250_000)==1,"Gravity starts transparently and reaches full strength");
        check(PromisedConsortSourceFfx.gravityOpacity(born,stop,stop)==1 && PromisedConsortSourceFfx.gravityOpacity(born,stop,stop+650_000)==0,"Gravity tails fade completely after stopping");
        double previous=0;
        for(int t=0;t<=250;t+=10) {double alpha=PromisedConsortSourceFfx.gravityOpacity(born,Long.MAX_VALUE,born+t*1000);check(alpha>=previous && alpha<=1,"Gravity fade-in is bounded and monotonic");previous=alpha;}
        previous=1;
        for(int t=0;t<=650;t+=10) {double alpha=PromisedConsortSourceFfx.gravityOpacity(born,stop,stop+t*1000);check(alpha<=previous && alpha>=0,"Gravity fade-out is bounded and monotonic");previous=alpha;}
        check(PromisedConsortSourceFfx.gravityOpacity(born,born,born+250_000)==1 && PromisedConsortSourceFfx.gravityOpacity(born,born,born+900_000)==0,"A short gravity pulse retains both smooth transitions");
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.END==7,"Default in-place cinematic completes in seven seconds");
        var gate=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.settings(config,"gate");
        var timed=gate.limitedTo((com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.LIGHT_END-com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.APPEAR)*20);
        check(Math.abs(timed.columnTicks()-94)<1e-10 && Math.abs(timed.slowTicks()/timed.fastTicks()-gate.slowTicks()/gate.fastTicks())<1e-10,"Cinematic columns finish with the in-place lighting timeline");
    }
    private static void phaseTransitionChecks() {
        var transition=PromisedConsortSourceAssets.pose(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.POSE_ID);
        var kneeling=transition.sample(1_100_000);var standing=transition.sample(6_000_000);
        double kneeHip=kneeling.joint(8).y()-com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.soleY(kneeling,0);
        double standHip=standing.joint(8).y()-com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrounding.soleY(standing,0);
        check(kneeHip<standHip-.2,"Cinematic kneel lowers the grounded pelvis: "+kneeHip+" versus "+standHip);
        double[][] beats={{0,8700,0},{1.1,8700,1.1},{1.6,8700,1.1},{4.8,8700,1.1},{6,8700,0},{7,20,0}};
        for(var beat:beats) {
            var actual=transition.sample(Math.round(beat[0]*1_000_000));
            var expected=PromisedConsortSourceAssets.pose((int)beat[1]).sample(Math.round(beat[2]*1_000_000));
            var root=actual.joint(0);var expectedRoot=expected.joint(0);
            for(int index:new int[]{7,8,43,47,54,55,56,84,85,114,115,116}) {
                var a=actual.joint(index);var b=expected.joint(index);
                double error=Math.sqrt(Math.pow(a.x()-root.x()-b.x()+expectedRoot.x(),2)+Math.pow(a.y()-root.y()-b.y()+expectedRoot.y(),2)+Math.pow(a.z()-root.z()-b.z()+expectedRoot.z(),2));
                check(error<.0001,"Cinematic preserves the source/idle pose at "+beat[0]+" bone "+index+" error "+error);
            }
        }
        double fallEnd=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.FALL_END;
        check(fallEnd<=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.LIGHT_BEGIN,"Door light waits for the in-place fall and turn");
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.END==7,"Default transition duration is seven seconds");
        for(float[] facing:new float[][]{{170,-170},{-170,170},{45,-90},{0,180}}) {
            float start=facing[0],end=facing[1];
            check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.facingCenter(start,end,0)==start,"Turn starts from the captured heading");
            float midway=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.facingCenter(start,end,fallEnd/2);
            check(Math.abs(net.minecraft.util.Mth.wrapDegrees(midway-start)-net.minecraft.util.Mth.wrapDegrees(end-start)/2)<.001,"Fall uses the short yaw arc across the angle boundary");
            check(Math.abs(net.minecraft.util.Mth.wrapDegrees(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.facingCenter(start,end,fallEnd)-end))<.001,"Fall finishes facing the center");
        }
        for(long at:new long[]{0,550_000,1_100_000,1_600_000,3_900_000,4_800_000,6_000_000,7_000_000}) {
            var root=transition.masterTranslationDelta(at);
            check(Math.abs(root.x())+Math.abs(root.y())+Math.abs(root.z())<1e-8,"Cinematic master stays in place: "+at);
        }
        transitionTeleportChecks();
        var clip=PromisedConsortSourceAssets.bank().requireClip(20011);
        var playback=new PromisedConsortSourcePlayback(new Actor(1,0,-1,20011,clip.hkxId(),413),0,1);
        check(playback.poseId()==920011 && playback.animationTicks(500,0)==140,"Cinematic pose clock clamps at the new in-place ending");
        var restored=PromisedConsortSourcePlayback.decode(playback.encode());
        check(restored.animationTicks(340,.5)==playback.animationTicks(340,.5),"Cinematic playback clock survives sync/save encoding");
        var preview=new PromisedConsortSourcePlayback(new Actor(1L<<60,0,-1,20011,clip.hkxId(),413),0,1);
        check(preview.poseId()==20011,"Source rehearsals still show the unmodified original clip");
    }

    private static void rangedHeightBlockChecks() {
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        int areas=0;
        for(var clip:PromisedConsortSourceAssets.bank().clips().values()) for(var event:clip.events()) if(event.type()==1) {
            var area=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGroundAreas.configured(config,clip.taeId(),event.index(),new PromisedConsortSourcePose.Point(0,20,0),0);
            double x=area.anchor().x(),z=area.anchor().z(),y=area.anchor().y();
            // Every supported footprint contains its near-centre forward point.
            double near=area.shape()==com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.ShapeType.RECTANGLE?.001:0;
            double radians=Math.toRadians(area.yaw());x-=Math.sin(radians)*near;z+=Math.cos(radians)*near;
            check(area.contains(x,y-6,z),"Lower targets remain in the flat footprint: "+clip.taeId()+"/"+event.index());
            check(area.contains(x,y+area.height()+5.99,z),"Higher targets remain in the flat footprint: "+clip.taeId()+"/"+event.index());
            check(!area.contains(x,y-7.01,z) && !area.contains(x,y+area.height()+6.01,z),"Vertical limits are finite: "+clip.taeId()+"/"+event.index());
            check(area.bounds().contains(x,y-6,z) && area.bounds().contains(x,y+area.height()+5.99,z),"Broad-phase includes expanded contacts");areas++;
        }
        check(areas==57,"All original attack and grab areas are covered");
        for(double y:new double[]{6.8,-7.8}) {
            var box=new net.minecraft.world.phys.AABB(0,y,-.2,1,y+1.8,.2);
            var expanded=PromisedConsortSourceCollision.verticalTarget(box);
            check(PromisedConsortSourceCollision.distanceSquared(new PromisedConsortSourcePose.Point(0,0,0),new PromisedConsortSourcePose.Point(1,0,0),
                    new PromisedConsortSourcePose.Point(expanded.minX,expanded.minY,expanded.minZ),new PromisedConsortSourcePose.Point(expanded.maxX,expanded.maxY,expanded.maxZ))<=1,"Capsules and projectiles reach targets above/below");
        }
        var far=new net.minecraft.world.phys.AABB(5,6,-.2,6,8,.2);
        var expanded=PromisedConsortSourceCollision.verticalTarget(far);
        check(PromisedConsortSourceCollision.distanceSquared(new PromisedConsortSourcePose.Point(0,0,0),new PromisedConsortSourcePose.Point(1,0,0),
                new PromisedConsortSourcePose.Point(expanded.minX,expanded.minY,expanded.minZ),new PromisedConsortSourcePose.Point(expanded.maxX,expanded.maxY,expanded.maxZ))>1,"Vertical padding does not widen horizontal trajectories");
        var ranged=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortRangedConfig.defaults();
        check(Math.abs(100*ranged.damageMultiplier()-10)<1e-10,"Default ranged ward reduces incoming damage by ninety percent");
        check(ranged.retaliationDamage(20)==9,"Counter combines flat damage and current attack damage");
        var hitbox=new net.minecraft.world.phys.AABB(-2,0,-2,2,8,2);
        check(com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.distanceSquared(hitbox,new net.minecraft.world.phys.Vec3(2,8,2))==0,"Distance starts at the actual body box");
        check(com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDamage.distanceSquared(hitbox,new net.minecraft.world.phys.Vec3(0,17,0))==81,"Distant attackers above the boss are classified consistently");
        check(com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedWard.incoming(new net.minecraft.world.phys.Vec3(5,2,0),new net.minecraft.world.phys.Vec3(-20,0,0),new net.minecraft.world.phys.Vec3(0,2,0)),"Fast incoming projectiles qualify");
        check(!com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedWard.incoming(new net.minecraft.world.phys.Vec3(5,2,0),new net.minecraft.world.phys.Vec3(20,0,0),new net.minecraft.world.phys.Vec3(0,2,0)),"Outgoing projectiles are not reflected back into the boss");
        for(var rotation:net.minecraft.world.level.block.Rotation.values()) {
            var metadata=new net.minecraft.nbt.CompoundTag();metadata.putInt("Format",1);metadata.putLong("Origin",new net.minecraft.core.BlockPos(100,50,200).asLong());metadata.putString("Rotation",rotation.name());metadata.putString("RootHash","test");
            var anchors=new net.minecraft.nbt.CompoundTag();for(String name:List.of("arena_origin","arena_center","boss_spawn","phase_return","meteor_departure","player_entry","fog_gate","summon_altar")) anchors.putLong(name,net.minecraft.core.BlockPos.ZERO.asLong());metadata.put("Anchors",anchors);
            var volumes=new net.minecraft.nbt.CompoundTag();var volume=new net.minecraft.nbt.CompoundTag();volume.putLong("Minimum",new net.minecraft.core.BlockPos(-2,-1,-3).asLong());volume.putLong("Maximum",new net.minecraft.core.BlockPos(4,5,2).asLong());volumes.put("protected_0",volume);metadata.put("Volumes",volumes);
            var binding=new com.tonywww.elder_bosses.arena.PromisedConsortArenaBinding(metadata);
            for(var local:List.of(new net.minecraft.core.BlockPos(-2,-1,-3),new net.minecraft.core.BlockPos(4,5,2),net.minecraft.core.BlockPos.ZERO))
                check(binding.protectsBlock(binding.origin().offset(local.rotate(rotation))),"Rotated structure boundaries remain protected: "+rotation);
            check(!binding.protectsBlock(binding.origin().offset(new net.minecraft.core.BlockPos(5,5,2).rotate(rotation))),"Protection does not include an unrelated obstacle: "+rotation);
        }
    }

    private static void phaseTwoNameChecks() {
        double appear=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.APPEAR;
        double visible=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.APPEAR_END;
        for(double seconds:new double[]{0,appear,visible-.000001})
            check(!com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.phaseTwoName(true,true,seconds,false,true),"Old name remains until Miquella is visible: "+seconds);
        for(double seconds:new double[]{visible,com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.TELEPORT,com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.END})
            check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.phaseTwoName(true,true,seconds,false,true),"New name appears after Miquella's fade-in: "+seconds);
        check(!com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.phaseTwoName(false,false,visible,true,true),"First phase retains its name");
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.phaseTwoName(true,false,0,false,true),"Second phase name persists outside the cinematic");
    }

    private static void transitionTeleportChecks() {
        double appear=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.APPEAR;
        double bright=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.BRIGHT_END;
        double back=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.BACK_LIGHT_BEGIN;
        double teleport=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.TELEPORT;
        check(appear<bright && bright<=back && back<teleport,"Gate appearance, brightness, back light and teleport follow the requested order");
        var config=com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortSourceConfigSnapshot.defaults();
        for(String profile:List.of("gate","back")) {
            var preset=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.settings(config,profile);
            var born=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.envelope(preset,0);
            var finished=com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortHolyColumns.envelope(preset,preset.columnTicks());
            check(born.alpha()==.5 && born.haloAlpha()==0,"Cinematic light starts half opaque: "+profile);
            check(finished.alpha()==0 && finished.haloAlpha()==.06,"Faint cinematic halo waits for column disappearance: "+profile);
        }
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.miquellaOpacity(appear)==0,"Gate Miquella fades in at appearance");
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.miquellaOpacity(teleport-.001)==1,"Gate Miquella remains fully visible up to teleport");
        check(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTransition.miquellaOpacity(teleport)==0,"Gate model disappears immediately at the back-model handoff");
    }
    private static void poseChecks(Path work) throws Exception {
        var witness=com.google.gson.JsonParser.parseString(Files.readString(Path.of("build/asset-previews/consort/rig_review_data.json"))).getAsJsonObject();
        var indices=witness.getAsJsonArray("bone_indices");
        double maximum=0;
        for (int id : new int[]{3010,3020,3026}) {
            PromisedConsortSourcePose pose;
            try (var rig=Files.newBufferedReader(asset("boss/promised_consort/rig/source_bone_map.json"));
                 var geo=Files.newBufferedReader(asset("geo/entity/promised_consort.geo.json"));
                 var animation=Files.newBufferedReader(asset("animations/entity/promised_consort/source_"+String.format("%06d",id)+".animation.json"))) {
                pose=PromisedConsortSourcePose.load(rig,geo,animation,id);
            }
            var clip=witness.getAsJsonObject("clips").getAsJsonObject(String.valueOf(id));
            var times=clip.getAsJsonArray("times"); var source=clip.getAsJsonArray("source");
            for (int f=0;f<times.size();f++) {
                var sample=pose.sample(Math.round(times.get(f).getAsDouble()*1_000_000));
                for (int b=0;b<indices.size();b++) {
                    var expected=source.get(f).getAsJsonArray().get(b).getAsJsonArray();
                    var actual=sample.joint(indices.get(b).getAsInt());
                    double error=Math.sqrt(Math.pow(actual.x()-expected.get(0).getAsDouble(),2)
                            +Math.pow(actual.y()-expected.get(1).getAsDouble(),2)+Math.pow(actual.z()-expected.get(2).getAsDouble(),2));
                    maximum=Math.max(maximum,error);
                    check(error<.0025,"Server full body pose differs from untouched HKX: "+id+"/"+f+"/"+indices.get(b)+" error="+error);
                }
            }
            var sample=pose.sample(1_000_000);
            var rig=com.google.gson.JsonParser.parseString(Files.readString(asset("boss/promised_consort/rig/source_bone_map.json"))).getAsJsonObject();
            var bind=rig.getAsJsonArray("bones").get(8).getAsJsonObject().getAsJsonArray("bind_world_position");
            var bindPoint=new PromisedConsortSourcePose.Point(bind.get(0).getAsDouble(),bind.get(1).getAsDouble(),bind.get(2).getAsDouble());
            check(sample.bindPoint(8,bindPoint).equals(sample.joint(8)),"Bone-bound collision point uses the same pelvis transform");
            var world=sample.worldPoint(8,bindPoint,new PromisedConsortSourcePose.Point(10,20,30),new PromisedConsortSourceMotion.Displacement(1,2,3),0);
            var local=sample.joint(8);
            check(Math.abs(world.y()-22-local.y())<1e-10 && Math.abs(world.z()-33+local.z())<1e-10,"World attachment adds body lift and extracted motion exactly once");
        }
        System.out.println("Server pose/HKX witnesses passed; maximum joint error="+maximum+" world units");
    }

    private static void sessionChecks(PromisedConsortSourceBank bank) {
        var motion=new PromisedConsortSourceMotion(100_000,List.of(
                new PromisedConsortSourceMotion.Sample(1,2,3,4),new PromisedConsortSourceMotion.Sample(3,6,9,8)));
        var delta=motion.displacement(50_000,0);
        check(delta.x()==1 && delta.y()==2 && delta.z()==-3,"Motion interpolates XYZ and subtracts its initial offset");
        check(motion.sample(50_000).yawRadians()==6,"Fourth motion scalar is the signed Y rotation");
        var turned=motion.displacement(50_000,90);
        check(Math.abs(turned.x()-3)<1e-10 && Math.abs(turned.z()-1)<1e-10,"Root path uses the shared canonical actor yaw basis");
        check(bank.motions().get(20).displacement(100_000,0).equals(new PromisedConsortSourceMotion.Displacement(0,0,0)),"Missing extractedMotion is a stationary actor path");
        var session=new PromisedConsortSourceSession(bank);
        var entry=PromisedConsortSourceAi.entry(3,context(5,.7,false),()->100);
        var begin=session.start(entry,1,412,0,1);
        Actor first=begin.started().get(0).actor();
        var events=session.advance(1_650_000);
        check(events.events().stream().anyMatch(n->n.crossing().event().referenceId()==20011552),"Quick slash observer effect crosses at original time");
        var follow=PromisedConsortSourceAi.onSpecialEffect(20011552,context(5,.7,false),()->100);
        check(session.interrupt(first,follow),"Observed effect can replace pending goals");
        check(session.bodyActor().orElseThrow().equals(first),"Goal rewrite does not replace the active skeleton before a gate");
        check(session.gateOpen(first,PromisedConsortSourceSession.Gate.CONTINUATION_ATTACK),"Source Jump Table23 opens quick-slash continuation");
        var transition=session.continueAtGate(first,1_650_000);
        Actor second=transition.started().get(0).actor();
        check(second.taeId()==3008 && second.segmentIndex()==1 && second.actionSequence()==1,"Cross finisher gets its own segment identity");
        check(transition.ended().get(0).reason()==PromisedConsortSourceSession.EndReason.SEGMENT_TRANSITION,"Transition emits explicit cleanup");
        check(!session.interrupt(first,follow),"Late previous-segment interrupt is rejected");
        session.advance(100_000_000);
        check(session.bodyActor().orElseThrow().equals(second),"HKX duration alone cannot end a segment or guess its TAE tail");
        check(session.engineExit(second,100_000_000).ended().size()==1,"Explicit engine exit ends the body");
        check(session.engineExit(second,100_000_000).ended().isEmpty(),"Repeated engine exit does not repeat cleanup");
        session=new PromisedConsortSourceSession(bank);
        var phased=PromisedConsortSourceAi.entry(18,context(10,.4,false,20011599),()->100);
        first=session.start(phased,2,413,1_000_000,2).started().get(0).actor();
        var cloned=session.advance(1_360_000);
        check(cloned.started().size()==1 && cloned.started().get(0).actor().taeId()==20002,"Clone owns independent20002 rather than parent3031");
        check(cloned.started().get(0).startWorldMicros()==1_350_000,"21-frame summon preserves sub-tick world time and source speed");
        var snapshots=session.snapshot(1_360_000).actors();
        check(snapshots.stream().filter(a->a.actor().slot()==0).findFirst().orElseThrow().sourceMicros()==20_000,"Clone clock compensates late20Hz delivery without replaying the parent pose");
        check(session.advance(1_360_000).started().isEmpty(),"Same tick cannot spawn a clone twice");
        var before=session.snapshot(1_360_000);
        var bad=new PromisedConsortSourceAi.Interrupt(20011551,true,List.of(3029,3035),Set.of(20011551),Set.of(),java.util.Map.of(),true,"unresolved");
        boolean rejected=false;
        try { session.interrupt(first,bad); } catch(IllegalArgumentException expected) { rejected=true; }
        check(rejected && session.snapshot(1_360_000).equals(before),"Unresolved clip rejects a whole queue change atomically");
        check(session.engineExit(first,1_360_000).ended().size()==1,"Body engine exit leaves its independently running clone alive");
        var restart=session.start(PromisedConsortSourceAi.entry(3,context(5,.7,false),()->100),3,413,1_360_000,1);
        check(restart.ended().isEmpty() && session.snapshot(1_360_000).actors().stream().anyMatch(a->a.actor().slot()==0 && a.actor().actionSequence()==2 && a.speed()==2),"Next Act preserves the previous clone sequence and speed");
        var cancellation=session.cancel(1_360_000);
        check(cancellation.ended().size()==2 && cancellation.events().stream().allMatch(n->n.crossing().identity().edge()==Edge.CANCEL),"Cancel cleans body and independent clone timelines");
        check(session.cancel(1_360_000).ended().isEmpty(),"Cancel cleanup is idempotent");
        session=new PromisedConsortSourceSession(bank);
        session.start(phased,4,413,0,1);
        var completeClones=session.advance(10_000_000);
        check(completeClones.started().size()==4 && completeClones.ended().size()==4,"A skipped update still spawns and ends all four independent3031 clone actors");
        check(completeClones.ended().stream().allMatch(e->e.reason()==PromisedConsortSourceSession.EndReason.SOURCE_CLONE_END_EFFECT),"Clone lifecycle ends by its own original effect, not parent duration");
        check(session.snapshot(10_000_000).actors().size()==1,"No clone attack window survives its source end flag");
    }

    private static PromisedConsortSourceAi.Context context(double distance,double hp,boolean behind,Integer... effects) {
        return new PromisedConsortSourceAi.Context(distance,hp,behind,Set.of(effects),Set.of());
    }
    private static void checkAi(PromisedConsortSourceBank bank) {
        var identity=(PromisedConsortSourceAi.CoolTime)(animation,seconds,weight,floor)->weight;
        var c=context(5,.8,false,20011576);
        var weights=PromisedConsortSourceAi.weights(c,identity);
        check(weights.get(1)==20 && weights.get(2)==40 && weights.get(3)==20,"Original medium-distance sword selection");
        check(weights.get(12)==0 && weights.get(17)==0 && weights.get(18)==0,"Phase-specific entries gated by effect 20011599");
        check(PromisedConsortSourceAi.entry(1,c,()->40).sourceSegments().equals(List.of(3000,3003)),"Act01 roll40 selects short branch");
        check(PromisedConsortSourceAi.entry(1,c,()->41).sourceSegments().equals(List.of(3000,3001)),"Act01 roll41 keeps queued 3001");
        for(int act:PromisedConsortSourceAi.REGISTERED_ACTS) {
            var entry=PromisedConsortSourceAi.entry(act,c,()->100);
            check(entry.sourceSegments().stream().allMatch(bank.clips()::containsKey),"Every transcribed Act resolves its own source TAE");
        }
        check(PromisedConsortSourceAi.entry(8,c,()->100).observeEffects().equals(Set.of(20011550)),"Act08 keeps original observer50, not guessed51");
        check(PromisedConsortSourceAi.entry(20,context(6.99,.4,false),()->100).sourceSegments().equals(List.of(3033,3035,3036)),"Near holy combo uses3033");
        check(PromisedConsortSourceAi.entry(20,context(7,.4,false),()->100).sourceSegments().equals(List.of(3034,3035,3036)),"Far holy combo boundary uses3034");
        check(PromisedConsortSourceAi.entry(21,c,()->100).sourceSegments().equals(List.of(3021,3024)),"Meteor ascent/return remain separate segments");
        var phase2=context(5,.4,false,20011576,20011599);
        weights=PromisedConsortSourceAi.weights(phase2,identity);
        check(weights.get(17)==0,"Medium-range grab requires effect94");
        check(PromisedConsortSourceAi.weights(context(4,.4,false,20011576,20011599),identity).get(17)==70,"Close grab does not require effect94");
        check(PromisedConsortSourceAi.weights(context(5,.4,false,20011576,20011599,20011594),identity).get(17)==30,"Effect94 enables medium-range grab");
        check(PromisedConsortSourceAi.weights(context(18,.65,false,20011576,20011599),identity).get(14)==0,"Light HP gate excludes exactly65percent");
        check(PromisedConsortSourceAi.weights(context(18,.649,false,20011576,20011599),identity).get(14)==1000,"Light becomes weighted below65percent");
        check(PromisedConsortSourceAi.weights(context(18,.5,false,20011576,20011599),identity).get(20)==0,"Holy combo excludes exactly50percent");
        check(PromisedConsortSourceAi.weights(context(18,.499,false,20011576,20011599),identity).get(20)==1000,"Holy combo below50percent remains weighted");
        check(PromisedConsortSourceAi.weights(context(18,.25,false,20011576,20011599),identity).get(21)==1000,"Meteor gate includes25percent");
        check(PromisedConsortSourceAi.weights(context(18,.25,false,20011576,20011599,20011573),identity).get(21)==0,"Meteor cooldown effect gates repeated meteor");
        check(PromisedConsortSourceAi.weights(context(5,.4,true,20011576,20011599),identity).get(43)==100,"Distant rear target selects turn");
        var charmed=new PromisedConsortSourceAi.Context(5,.2,false,Set.of(20011576,20011599),Set.of(19680));
        check(PromisedConsortSourceAi.weights(charmed,identity).get(30)==100,"Original AI checks host-player charm");
        check(PromisedConsortSourceAi.weights(new PromisedConsortSourceAi.Context(5,.2,false,Set.of(20011574,20011576),Set.of(19680)),identity).get(31)==1000,"Wait precedes host charm");
        var helperCalls=new ArrayList<String>();
        PromisedConsortSourceAi.weights(phase2,(animation,seconds,weight,floor)->{helperCalls.add(animation+":"+seconds+":"+floor);return weight;});
        check(helperCalls.size()==21 && helperCalls.contains("3017:50.0:0.0"),"All original cooldown arguments retained, including meteor zero");
        check(helperCalls.contains("6002:10.0:1.0") && helperCalls.contains("6003:10.0:1.0"),"Both step cooldown calls kept");
        var noBranch=PromisedConsortSourceAi.onSpecialEffect(20011559,context(6.01,.4,false,20011599),()->100);
        check(!noBranch.clearSubGoals() && noBranch.sourceSegments().isEmpty(),"Pull beyond6 does not invent a followup");
        check(PromisedConsortSourceAi.onSpecialEffect(20011559,context(6,.4,false,20011599),()->20).sourceSegments().equals(List.of(3013)),"Pull20percent uppercut boundary");
        check(PromisedConsortSourceAi.onSpecialEffect(20011559,context(6,.4,false,20011599),()->21).sourceSegments().equals(List.of(3016,3030)),"Pull phase2 preserves queued3030");
        check(PromisedConsortSourceAi.onSpecialEffect(20011559,context(6,.7,false),()->21).sourceSegments().equals(List.of(3016)),"Phase1 pull never invents3030");
        check(PromisedConsortSourceAi.onSpecialEffect(20011561,phase2,()->100).sourceSegments().equals(List.of(3031)),"Effect61 replaces pull queue with3031");
        check(PromisedConsortSourceAi.onSpecialEffect(20011564,context(8,.4,false,20011599),()->70).sourceSegments().equals(List.of(3032)),"Distance8 follows >=8 branch before <=8");
        check(PromisedConsortSourceAi.onSpecialEffect(20011564,context(7.99,.4,false,20011599),()->70).sourceSegments().equals(List.of(3000,3003)),"Near holy followup keeps sword pair");
        check(PromisedConsortSourceAi.onSpecialEffect(20011565,phase2,()->70).sourceSegments().equals(List.of(3020)),"Near-light70percent grab boundary");
        check(PromisedConsortSourceAi.onSpecialEffect(20011565,phase2,()->85).sourceSegments().equals(List.of(3004,3019)),"Near-light85percent sword boundary");
        check(PromisedConsortSourceAi.onSpecialEffect(20011565,phase2,()->86).sourceSegments().equals(List.of(3007,3008)),"Near-light final15percent quick swords");
        var unresolved=PromisedConsortSourceAi.onSpecialEffect(20011555,phase2,()->100);
        check(unresolved.unresolvedSegments(bank).equals(List.of(3029)),"Unresolved source3029 recorded rather than filled with nearby clip");
        check(PromisedConsortSourceAi.onSpecialEffect(20011557,context(8,.4,false,20011599),()->35).sourceSegments().equals(List.of(3022)),"Unreachable elseif<=40 is not silently repaired");
        check(PromisedConsortSourceAi.onSpecialEffect(20011562,context(6,.4,false),()->100).sourceSegments().isEmpty(),"Effect62 can clear queue without adding attack");
        check(PromisedConsortSourceAi.onSpecialEffect(20011568,charmed,()->100).sourceSegments().equals(List.of(20012)),"Charm end imports4101 through TAE20012");
        check(PromisedConsortSourceAi.choose(java.util.Map.of(1,1.0,2,0.0),.99).orElseThrow()==1,"Zero-weight action is never selected");
    }
}
