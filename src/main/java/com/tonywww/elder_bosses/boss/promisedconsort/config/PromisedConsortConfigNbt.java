package com.tonywww.elder_bosses.boss.promisedconsort.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.tonywww.elder_bosses.boss.promisedconsort.runtime.PromisedConsortActionRuntime;
import com.tonywww.elder_bosses.boss.promisedconsort.execution.PromisedConsortActionExecutor;
import com.tonywww.elder_bosses.boss.promisedconsort.dialogue.PromisedConsortDialogueController;
import com.tonywww.elder_bosses.combat.hit.PerTargetHitCounter;
import com.tonywww.elder_bosses.combat.state.StaggerTracker;

import java.util.Objects;
import java.util.Optional;
import java.util.Arrays;
import java.util.List;

public final class PromisedConsortConfigNbt {
    private static final Gson GSON = new GsonBuilder()
            .serializeSpecialFloatingPointValues()
            .create();

    private PromisedConsortConfigNbt() {
    }

    public static String writeAction(PromisedConsortActionRuntime.PersistentState state) {
        return GSON.toJson(Objects.requireNonNull(state, "state"));
    }

    public static Optional<PromisedConsortActionRuntime.PersistentState> readAction(String value) {
        return read(value, PromisedConsortActionRuntime.PersistentState.class);
    }

    public static String writeDialogue(PromisedConsortDialogueController.PersistentState state) {
        return GSON.toJson(Objects.requireNonNull(state, "state"));
    }

    public static Optional<PromisedConsortDialogueController.PersistentState> readDialogue(
            String value
    ) {
        return read(value, PromisedConsortDialogueController.PersistentState.class);
    }

    public static String writeActionExecutor(PromisedConsortActionExecutor.PersistentState state) {
        return GSON.toJson(Objects.requireNonNull(state, "state"));
    }

    public static Optional<PromisedConsortActionExecutor.PersistentState> readActionExecutor(
            String value
    ) {
        return read(value, PromisedConsortActionExecutor.PersistentState.class);
    }

    public static String writeRangedPlayers(List<com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedState.SavedPlayer> players) {
        return GSON.toJson(players);
    }

    public static List<com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedState.SavedPlayer> readRangedPlayers(String value) {
        return read(value, com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedState.SavedPlayer[].class)
                .map(Arrays::asList).orElseGet(List::of);
    }

    public static String writeHitCounts(List<PerTargetHitCounter.PersistentCount> counts) {
        return GSON.toJson(counts.toArray(PerTargetHitCounter.PersistentCount[]::new));
    }

    public static List<PerTargetHitCounter.PersistentCount> readHitCounts(String value) {
        return read(value, PerTargetHitCounter.PersistentCount[].class)
                .map(Arrays::asList)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    private record StaggerState(double phaseMaximumHealth, double stagger, long remainingDecayDelayTicks,
            long remainingStunnedTicks, long remainingImmunityTicks, boolean pendingStun, boolean rapidLimited,
            double rapidBudget, double recentRawRate, int milestoneTier, int milestoneElapsedTicks) {}

    public static String writeStagger(StaggerTracker.PersistentState s) {
        return GSON.toJson(new StaggerState(s.phaseMaximumHealth(),s.stagger(),s.remainingDecayDelayTicks(),s.remainingStunnedTicks(),
                s.remainingImmunityTicks(),s.pendingStun(),s.rapidLimited(),s.rapidBudget(),s.recentRawRate(),s.milestoneTier(),s.milestoneElapsedTicks()));
    }
    public static Optional<StaggerTracker.PersistentState> readStagger(String value, PromisedConsortCombatConfigSnapshot.Stagger rules) {
        try {
        return read(value,StaggerState.class).map(s -> {
            double capacity = s.phaseMaximumHealth()*rules.capacityHealthRatio();
            double amount = s.pendingStun()?capacity:Math.min(s.stagger(),Math.nextDown(capacity));
            return new StaggerTracker.PersistentState(s.phaseMaximumHealth(),amount,rules.damageConversionRatio(),rules.capacityHealthRatio(),
                    rules.rapidWindowTicks(),rules.rapidFraction(),rules.distanceBands(),rules.sourceDedupeTicks(),rules.decayDelayTicks(),rules.decayPerTick(),
                    rules.stunTicks(),rules.postStunImmunityTicks(),s.remainingDecayDelayTicks(),s.remainingStunnedTicks(),s.remainingImmunityTicks(),
                    s.pendingStun(),s.rapidLimited(),Math.min(s.rapidBudget(),capacity*rules.rapidFraction()),s.recentRawRate(),s.milestoneTier(),s.milestoneElapsedTicks());
        });
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    public static String writeHazards(
            List<PromisedConsortActionExecutor.PersistentHazard> hazards
    ) {
        return GSON.toJson(hazards.toArray(
                PromisedConsortActionExecutor.PersistentHazard[]::new
        ));
    }

    public static List<PromisedConsortActionExecutor.PersistentHazard> readHazards(String value) {
        return read(value, PromisedConsortActionExecutor.PersistentHazard[].class)
                .map(Arrays::asList)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    private static <T> Optional<T> read(String value, Class<T> type) {
        try {
            return Optional.ofNullable(GSON.fromJson(value, type));
        } catch (JsonParseException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
