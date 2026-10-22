package com.tonywww.elder_bosses.dialogue;

import java.util.Optional;

public enum DialogueEvent {
    INTRO_DREAM(0, 3, "dialogue.elder_bosses.malenia.intro_dream"),
    PLAYER_DEFEATED_P1(1, 2, "dialogue.elder_bosses.malenia.player_defeated_p1"),
    TRANSITION_RELEASE(2, 4, "dialogue.elder_bosses.malenia.transition_release"),
    PLAYER_DEFEATED_P2(3, 2, "dialogue.elder_bosses.malenia.player_defeated_p2"),
    DEFEATED(4, 5, "dialogue.elder_bosses.malenia.defeated"),
    TRANSITION_HORROR(5, 4, "dialogue.elder_bosses.malenia.transition_horror"),
    TRANSITION_ROT(6, 4, "dialogue.elder_bosses.malenia.transition_rot"),
    INTRO_AWAIT(9, 3, "dialogue.elder_bosses.malenia.intro_await"),
    INTRO_BLADE(10, 3, "dialogue.elder_bosses.malenia.intro_blade"),
    INTRO_UNDEFEATED(11, 3, "dialogue.elder_bosses.malenia.intro_undefeated");

    private final int id;
    private final int priority;
    private final String languageKey;

    DialogueEvent(int id, int priority, String languageKey) {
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

    public boolean isTransitionLine() {
        return this == TRANSITION_RELEASE || this == TRANSITION_HORROR || this == TRANSITION_ROT;
    }

    public boolean isIntroLine() {
        return this == INTRO_DREAM || this == INTRO_AWAIT || this == INTRO_BLADE || this == INTRO_UNDEFEATED;
    }

    public static Optional<DialogueEvent> fromId(int id) {
        for (DialogueEvent event : values()) {
            if (event.id == id) {
                return Optional.of(event);
            }
        }
        return Optional.empty();
    }
}
