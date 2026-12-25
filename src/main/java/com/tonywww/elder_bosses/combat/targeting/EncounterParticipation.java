package com.tonywww.elder_bosses.combat.targeting;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Per-encounter membership. Target selection and line of sight never replenish a player's allowance. */
public final class EncounterParticipation {
    public enum Exit { BOUNDARY, DIMENSION, DISCONNECT, DEATH, SPECTATOR }
    private static final int WARNING_REFRESH_TICKS = 10;
    // Outlasts every refresh, so a preview never shows the urgency of a running countdown.
    private static final int PREVIEW_TICKS = 40;

    private static final class Member {
        int spent;
        boolean outside;
        boolean seen;
        long nextWarning = Long.MIN_VALUE;
    }

    private final Map<UUID, Member> members = new HashMap<>();
    private final ObjIntConsumer<UUID> warning;
    private final Predicate<UUID> previewsEdge;
    private long previousTick = Long.MIN_VALUE;
    private boolean playerFight;
    private boolean present;

    /** The recipient gets the remaining budget, or zero to dismiss a previously shown warning.
     * Players inside are only notified while the predicate asks for an early look at the edge. */
    public EncounterParticipation(ObjIntConsumer<UUID> warning, Predicate<UUID> previewsEdge) {
        this.warning = warning;
        this.previewsEdge = previewsEdge;
    }

    private Member member(UUID id) {
        playerFight = true;
        return members.computeIfAbsent(id, ignored -> new Member());
    }

    public void join(UUID id) {
        member(id);
    }

    public void tick(ServerLevel level, Iterable<? extends LivingEntity> inside, int allowance) {
        tick(level, inside, allowance, (id, reason) -> {});
    }

    public void tick(ServerLevel level, Iterable<? extends LivingEntity> inside, int allowance,
                     BiConsumer<UUID, Exit> onExit) {
        for (LivingEntity entity : inside) {
            if (entity instanceof ServerPlayer player) member(player.getUUID()).seen = true;
        }
        advance(level.getGameTime(), allowance, id -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player == null && level.getPlayerByUUID(id) instanceof ServerPlayer local) player = local;
            if (player == null || player.isRemoved()) return Exit.DISCONNECT;
            if (!player.isAlive()) return Exit.DEATH;
            if (player.isSpectator()) return Exit.SPECTATOR;
            return player.level() == level ? Exit.BOUNDARY : Exit.DIMENSION;
        }, onExit);
    }

    private void advance(long now, int allowance, Function<UUID, Exit> classify, BiConsumer<UUID, Exit> onExit) {
        long elapsed = previousTick == Long.MIN_VALUE ? 1 : Math.max(0, now - previousTick);
        previousTick = now;
        present = false;
        var entries = members.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            Member member = entry.getValue();
            UUID id = entry.getKey();
            if (member.seen) {
                present = true;
                member.seen = false;
                member.outside = false;
                if (previewsEdge.test(id)) warn(id, member, now, PREVIEW_TICKS);
                else hideWarning(id, member);
                continue;
            }
            Exit reason = classify.apply(id);
            // Across a simulation gap only charge the interval if already outside at both ends.
            long cost = member.outside ? elapsed : 1;
            member.outside = true;
            if ((reason != Exit.BOUNDARY && reason != Exit.DIMENSION) || cost >= (long) allowance - member.spent) {
                hideWarning(id, member);
                entries.remove();
                onExit.accept(id, reason);
            } else {
                member.spent += (int) cost;
                if (reason != Exit.BOUNDARY) {
                    hideWarning(id, member);
                } else {
                    warn(id, member, now, allowance - member.spent);
                }
            }
        }
    }

    private void warn(UUID id, Member member, long now, int remainingTicks) {
        if (now < member.nextWarning) return;
        warning.accept(id, remainingTicks);
        member.nextWarning = now + WARNING_REFRESH_TICKS;
    }

    private void hideWarning(UUID id, Member member) {
        if (member.nextWarning == Long.MIN_VALUE) return;
        member.nextWarning = Long.MIN_VALUE;
        warning.accept(id, 0);
    }

    public void clearWarnings() {
        members.forEach(this::hideWarning);
    }

    public int size() { return members.size(); }
    public boolean hasPlayerInside() { return present; }

    /** An independent creature duel can run without players, but cannot prolong a player encounter. */
    public boolean shouldReset(boolean hasCreatureOpponent) {
        return members.isEmpty() && (playerFight || !hasCreatureOpponent);
    }

    public void reset() {
        clearWarnings();
        members.clear();
        playerFight = present = false;
        previousTick = Long.MIN_VALUE;
    }

    public void save(CompoundTag tag) {
        ListTag players = new ListTag();
        members.forEach((id, member) -> {
            CompoundTag data = new CompoundTag();
            data.putUUID("Player", id);
            data.putInt("Spent", member.spent);
            data.putBoolean("Outside", member.outside);
            players.add(data);
        });
        tag.put("EncounterPlayers", players);
    }

    public void load(CompoundTag tag) {
        reset();
        ListTag players = tag.getList("EncounterPlayers", Tag.TAG_COMPOUND);
        for (int i = 0; i < players.size(); i++) {
            CompoundTag data = players.getCompound(i);
            if (!data.hasUUID("Player")) continue;
            Member member = new Member();
            member.spent = Math.max(0, data.getInt("Spent"));
            member.outside = data.getBoolean("Outside");
            members.put(data.getUUID("Player"), member);
        }
        playerFight = !members.isEmpty();
    }
}
