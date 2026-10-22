package com.tonywww.elder_bosses.boss.promisedconsort.dialogue;

import com.tonywww.elder_bosses.boss.promisedconsort.config.PromisedConsortCombatConfigSnapshot;
import com.tonywww.elder_bosses.boss.promisedconsort.domain.PromisedConsortCombatState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class PromisedConsortDialogueController {
    private static final List<PromisedConsortDialogueEvent> INTRO_LINES = List.of(
            PromisedConsortDialogueEvent.INTRO_BLADE, PromisedConsortDialogueEvent.INTRO_PRAISE,
            PromisedConsortDialogueEvent.INTRO_RETURN, PromisedConsortDialogueEvent.INTRO_CONSORT);
    private static final List<PromisedConsortDialogueEvent> TRANSITION_LINES = List.of(
            PromisedConsortDialogueEvent.TRANSITION_CALL, PromisedConsortDialogueEvent.TRANSITION_TARNISHED,
            PromisedConsortDialogueEvent.TRANSITION_YIELD, PromisedConsortDialogueEvent.PHASE_TWO_VOW,
            PromisedConsortDialogueEvent.PHASE_TWO_CONSORT);
    private static final Comparator<QueuedLine> QUEUE_ORDER = Comparator
            .comparingInt((QueuedLine line) -> line.event().priority())
            .reversed()
            .thenComparingLong(QueuedLine::sequence);

    private PromisedConsortCombatConfigSnapshot.Dialogue config;
    private final Set<PromisedConsortDialogueEvent> handledEvents =
            EnumSet.noneOf(PromisedConsortDialogueEvent.class);
    private final List<QueuedLine> queuedLines = new ArrayList<>();
    private ActiveLine activeLine;
    private long nextSequence;
    private Narration introNarration;
    private Narration transitionNarration;

    public void configure(PromisedConsortCombatConfigSnapshot.Dialogue config) {
        this.config = Objects.requireNonNull(config);
    }

    public PromisedConsortDialogueController(
            PromisedConsortCombatConfigSnapshot.Dialogue config
    ) {
        this.config = Objects.requireNonNull(config, "config");
    }

    public static PromisedConsortDialogueController restore(
            PromisedConsortCombatConfigSnapshot.Dialogue config,
            PersistentState state
    ) {
        Objects.requireNonNull(state, "state");
        PromisedConsortDialogueController controller =
                new PromisedConsortDialogueController(config);
        controller.handledEvents.addAll(state.handledEvents());
        controller.queuedLines.addAll(state.queuedLines());
        controller.queuedLines.sort(QUEUE_ORDER);
        while (controller.queuedLines.size() > config.maxQueuedLines()) {
            controller.queuedLines.remove(controller.queuedLines.size() - 1);
        }
        controller.activeLine = state.activeLine();
        controller.nextSequence = state.nextSequence();
        controller.introNarration = state.introNarration();
        controller.transitionNarration = state.transitionNarration();
        // A captured player is released on encounter reload; its dialogue ends too.
        controller.cancelGrab();
        return controller;
    }

    public void offer(PromisedConsortDialogueEvent event, long gameTick) {
        Objects.requireNonNull(event, "event");
        if (!config.enabled()) {
            return;
        }
        if (handledEvents.contains(PromisedConsortDialogueEvent.DEFEATED)) {
            return;
        }
        if (event.isGrabLine()) {
            queuedLines.removeIf(line -> line.event().isGrabLine());
            if (activeLine == null || activeLine.event() != PromisedConsortDialogueEvent.DEFEATED) {
                activeLine = new ActiveLine(event, gameTick);
            }
            return;
        }
        if (!handledEvents.add(event)) {
            return;
        }
        if (event == PromisedConsortDialogueEvent.DEFEATED) {
            queuedLines.clear();
            introNarration = null;
            transitionNarration = null;
            activeLine = new ActiveLine(event, gameTick);
            return;
        }
        if (activeLine == null
                || event.priority() > activeLine.event().priority()
                || activeLine.event().isGrabLine() && event.priority() >= activeLine.event().priority()
                || event.isIntroLine() && activeLine.event().isIntroLine()
                || event.isTransitionLine() && activeLine.event().isTransitionLine()) {
            activeLine = new ActiveLine(event, gameTick);
            return;
        }
        if (config.maxQueuedLines() == 0) {
            return;
        }
        queuedLines.add(new QueuedLine(event, nextSequence++));
        queuedLines.sort(QUEUE_ORDER);
        if (queuedLines.size() > config.maxQueuedLines()) {
            queuedLines.remove(queuedLines.size() - 1);
        }
    }

    public void tick(long gameTick) {
        if (!config.enabled()) {
            activeLine = null;
            queuedLines.clear();
            introNarration = null;
            transitionNarration = null;
            return;
        }
        if (activeLine != null && gameTick >= activeLine.startGameTick() + config.subtitleDurationTicks()) {
            activeLine = null;
        }
        // Narrative playback continues in combat; its clock never gates the boss.
        if (activeLine == null || !activeLine.event().isGrabLine()) {
            introNarration = advance(introNarration, INTRO_LINES, gameTick);
            transitionNarration = advance(transitionNarration, TRANSITION_LINES, gameTick);
        }
        if (activeLine == null && !queuedLines.isEmpty()) {
            QueuedLine next = queuedLines.remove(0);
            activeLine = new ActiveLine(next.event(), gameTick);
        }
    }

    private Narration advance(Narration narration, List<PromisedConsortDialogueEvent> lines, long gameTick) {
        if (narration == null || narration.nextLine() >= lines.size() || gameTick < narration.nextTick()
                || narration.nextLine() >= 3 && !narration.battleStarted()) return narration;
        offer(lines.get(narration.nextLine()), gameTick);
        return new Narration(gameTick + config.subtitleDurationTicks(), narration.nextLine() + 1, narration.battleStarted());
    }

    public void tickScene(PromisedConsortCombatState state, int stateTick, int appearTick, long gameTick) {
        if (state == PromisedConsortCombatState.TRANSITION || state == PromisedConsortCombatState.DEFEATED) {
            queuedLines.removeIf(line -> obsolete(line.event(), state));
            if (activeLine != null && obsolete(activeLine.event(), state)) activeLine = null;
            introNarration = null;
            if (state == PromisedConsortCombatState.DEFEATED) transitionNarration = null;
        }
        if (config.enabled() && state == PromisedConsortCombatState.INTRO && introNarration == null
                && !handledEvents.contains(PromisedConsortDialogueEvent.INTRO_BLADE)) {
            introNarration = new Narration(gameTick - stateTick + 1, 0, false);
        } else if (config.enabled() && state == PromisedConsortCombatState.TRANSITION && transitionNarration == null
                && !handledEvents.contains(PromisedConsortDialogueEvent.TRANSITION_CALL)) {
            transitionNarration = new Narration(gameTick - stateTick + Math.max(1, appearTick), 0, false);
        }
        tick(gameTick);
    }

    private static boolean obsolete(PromisedConsortDialogueEvent event, PromisedConsortCombatState state) {
        return state == PromisedConsortCombatState.DEFEATED ? event != PromisedConsortDialogueEvent.DEFEATED
                : event.isIntroLine() || event.isGrabLine() || event == PromisedConsortDialogueEvent.PLAYER_DEFEATED;
    }

    public void beginBattle(boolean phaseTwo, long gameTick) {
        if (!config.enabled()) return;
        if (phaseTwo && transitionNarration != null) {
            var n = transitionNarration;
            transitionNarration = advance(new Narration(n.nextTick(), n.nextLine(), true), TRANSITION_LINES, gameTick);
        } else if (!phaseTwo && introNarration != null) {
            var n = introNarration;
            introNarration = advance(new Narration(n.nextTick(), n.nextLine(), true), INTRO_LINES, gameTick);
        }
    }

    public ActiveLine activeLine() {
        return activeLine;
    }

    public void cancelGrab() {
        queuedLines.removeIf(line -> line.event().isGrabLine());
        if (activeLine != null && activeLine.event().isGrabLine()) {
            activeLine = null;
        }
    }

    public PersistentState persistentState() {
        return new PersistentState(handledEvents, queuedLines, activeLine, nextSequence, introNarration, transitionNarration);
    }

    public record Narration(long nextTick, int nextLine, boolean battleStarted) {}

    public record ActiveLine(PromisedConsortDialogueEvent event, long startGameTick) {
        public ActiveLine {
            Objects.requireNonNull(event, "event");
            if (startGameTick < 0L) {
                throw new IllegalArgumentException("startGameTick must be non-negative");
            }
        }
    }

    public record QueuedLine(PromisedConsortDialogueEvent event, long sequence) {
        public QueuedLine {
            Objects.requireNonNull(event, "event");
            if (sequence < 0L) {
                throw new IllegalArgumentException("sequence must be non-negative");
            }
        }
    }

    public record PersistentState(
            Set<PromisedConsortDialogueEvent> handledEvents,
            List<QueuedLine> queuedLines,
            ActiveLine activeLine,
            long nextSequence,
            Narration introNarration,
            Narration transitionNarration
    ) {
        public PersistentState {
            handledEvents = handledEvents == null ? Set.of() : Set.copyOf(handledEvents);
            queuedLines = queuedLines == null ? List.of() : List.copyOf(queuedLines);
            if (nextSequence < 0L) {
                throw new IllegalArgumentException("nextSequence must be non-negative");
            }
        }
    }
}
