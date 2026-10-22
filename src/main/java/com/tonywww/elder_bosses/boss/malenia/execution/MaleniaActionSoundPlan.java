package com.tonywww.elder_bosses.boss.malenia.execution;

import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import static com.tonywww.elder_bosses.boss.malenia.execution.MaleniaActionPlan.ScheduledIntent;
import static com.tonywww.elder_bosses.boss.malenia.execution.MaleniaServerIntent.*;

/** Audio follows the final combat clock, including configured speed and shortened windup. */
public final class MaleniaActionSoundPlan {
    public enum Sound {
        SLASH("slash", 40), HEAVY_SLASH("heavy_slash", 48), THRUST("thrust", 40),
        RUSH("rush", 48), WING("wing", 48), PHANTOM("phantom", 48),
        ROT_CHARGE("rot_charge", 48), BLOOM("bloom", 64), IMPACT("impact", 48), IMPALE("impale", 40);
        private final String name;
        private final int distance;
        Sound(String name, int distance) { this.name = name; this.distance = distance; }
        public String eventId() { return "entity.malenia." + name; }
        public int distance() { return distance; }
    }

    private MaleniaActionSoundPlan() {}

    public static List<ScheduledIntent> schedule(MaleniaActionId action, List<ScheduledIntent> gameplay) {
        var result = new ArrayList<ScheduledIntent>();
        var seen = new HashSet<String>();
        int lastSwing = -100;
        boolean charged = false;
        if (action == MaleniaActionId.SCARLET_AEONIA) add(result, 0, Sound.ROT_CHARGE, .85F, 1, Optional.empty());
        else if (action == MaleniaActionId.SCARLET_PHANTOMS || action == MaleniaActionId.SCARLET_PLUNGE
                || action == MaleniaActionId.FLYING_SLASH || action == MaleniaActionId.WINGED_SWEEP)
            add(result, 0, Sound.WING, .65F, 1, Optional.empty());
        for (var event : gameplay.stream().sorted(Comparator.comparingInt(ScheduledIntent::actionTick)).toList()) {
            int tick = event.actionTick();
            var intent = event.intent();
            if (intent instanceof SourceHit hit && seen.add(hit.hit().hitIdSuffix())) {
                int cue = Math.max(0, tick - (action == MaleniaActionId.KICK || action == MaleniaActionId.SCARLET_AEONIA ? 0 : 1));
                if (cue - lastSwing < (action == MaleniaActionId.WATERFOWL_DANCE ? 5 : 2)) continue;
                Sound sound = switch (action) {
                    case THRUST -> Sound.THRUST;
                    case KICK, SCARLET_AEONIA -> Sound.IMPACT;
                    case WATERFOWL_DANCE -> Sound.RUSH;
                    case UPWARD_COMBO, SCARLET_PLUNGE, WINGED_SWEEP -> Sound.HEAVY_SLASH;
                    default -> Sound.SLASH;
                };
                add(result, cue, sound, action == MaleniaActionId.WATERFOWL_DANCE ? .65F : .85F,
                        1 + (hit.eventIndex() % 3 - 1) * .045F,
                        action == MaleniaActionId.SCARLET_AEONIA ? Optional.of("aeonia_impact") : Optional.empty());
                if (action == MaleniaActionId.SCARLET_AEONIA)
                    add(result, Math.max(0,tick-6), Sound.RUSH, .75F, .8F, Optional.empty());
                if (action == MaleniaActionId.SCARLET_PLUNGE && lastSwing >= 0)
                    add(result, tick, Sound.IMPACT, .8F, .95F, Optional.empty());
                lastSwing = cue;
            } else if (intent instanceof Grab && !charged) {
                add(result, Math.max(0, tick - 2), Sound.THRUST, .7F, .9F, Optional.empty());
                charged = true;
            } else if (intent instanceof LockPhantom phantom) {
                add(result, tick, Sound.PHANTOM, .7F, 1, Optional.of("phantom_" + (phantom.phantomIndex() + 1) + "_origin"));
            } else if (intent instanceof PhantomStrike strike && seen.add(strike.hit().hitIdSuffix())) {
                add(result, Math.max(0, tick - 1), strike.attackKind() == PhantomAttackKind.THRUST ? Sound.THRUST : Sound.SLASH,
                        .55F, 1.12F, Optional.of("phantom_" + (strike.strikeIndex() + 1) + "_origin"));
            } else if (action == MaleniaActionId.SCARLET_AEONIA && intent instanceof HitCircle circle) {
                add(result, tick, Sound.BLOOM, 1.1F, 1, circle.centerPointId());
            }
        }
        return List.copyOf(result);
    }

    private static void add(List<ScheduledIntent> output, int tick, Sound sound, float volume, float pitch, Optional<String> point) {
        output.add(new ScheduledIntent(tick, new PlaySound(sound, volume, pitch, point)));
    }
}
