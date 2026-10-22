package com.tonywww.elder_bosses.boss.promisedconsort.dialogue;

import java.util.Arrays;
import java.util.Optional;

public enum PromisedConsortDialogueEvent {
    TRANSITION_CALL(0, 4, "dialogue.elder_bosses.promised_consort.transition_call"),
    PHASE_TWO_VOW(1, 4, "dialogue.elder_bosses.promised_consort.phase_two_vow"),
    PLAYER_DEFEATED(2, 2, "dialogue.elder_bosses.promised_consort.player_defeated"),
    DEFEATED(3, 4, "dialogue.elder_bosses.promised_consort.defeated"),
    GRAB_VOW_BEGIN(4, 4, "dialogue.elder_bosses.promised_consort.grab_vow_begin"),
    GRAB_VOW_END(5, 4, "dialogue.elder_bosses.promised_consort.grab_vow_end"),
    INTRO_BLADE(6, 3, "dialogue.elder_bosses.promised_consort.intro_blade"),
    INTRO_PRAISE(7, 3, "dialogue.elder_bosses.promised_consort.intro_praise"),
    INTRO_RETURN(8, 3, "dialogue.elder_bosses.promised_consort.intro_return"),
    INTRO_CONSORT(9, 3, "dialogue.elder_bosses.promised_consort.intro_consort"),
    TRANSITION_TARNISHED(10, 4, "dialogue.elder_bosses.promised_consort.transition_tarnished"),
    TRANSITION_YIELD(11, 4, "dialogue.elder_bosses.promised_consort.transition_yield"),
    PHASE_TWO_CONSORT(12, 4, "dialogue.elder_bosses.promised_consort.phase_two_consort"),
    GRAB_CHARM(13, 4, "dialogue.elder_bosses.promised_consort.grab_charm");

    public static final String SPEAKER_LANGUAGE_KEY = "speaker.elder_bosses.miquella";

    private final int id;
    private final int priority;
    private final String languageKey;

    PromisedConsortDialogueEvent(int id, int priority, String languageKey) {
        this.id = id;
        this.priority = priority;
        this.languageKey = languageKey;
    }

    public int id() {
        return id;
    }

    public int priority() {
        return priority;
    }

    public String languageKey() {
        return languageKey;
    }

    public boolean isGrabLine() {
        return this == GRAB_VOW_BEGIN || this == GRAB_VOW_END || this == GRAB_CHARM;
    }

    public boolean isIntroLine() {
        return this == INTRO_BLADE || this == INTRO_PRAISE || this == INTRO_RETURN || this == INTRO_CONSORT;
    }

    public boolean isTransitionLine() {
        return this == TRANSITION_CALL || this == TRANSITION_TARNISHED || this == TRANSITION_YIELD
                || this == PHASE_TWO_VOW || this == PHASE_TWO_CONSORT;
    }

    public static Optional<PromisedConsortDialogueEvent> fromId(int id) {
        return Arrays.stream(values()).filter(event -> event.id == id).findFirst();
    }
}
