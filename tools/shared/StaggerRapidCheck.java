import com.tonywww.elder_bosses.combat.state.StaggerTracker;

public final class StaggerRapidCheck {
    static int checks;
    static void check(boolean pass, String message) { checks++; if (!pass) throw new AssertionError(message); }
    static void near(double actual, double expected) { check(Math.abs(actual - expected) < 1e-6, actual + " instead of " + expected); }
    static StaggerTracker<String> tracker(int window, double fraction) {
        return new StaggerTracker<>(1000, 1, .5, window, fraction,
                StaggerTracker.DEFAULT_DISTANCE_BANDS, 0, 120, 0, 70, 80);
    }
    public static void main(String[] args) {
        var rapid = tracker(240, .25);
        near(rapid.snapshot(0).capacity(), 500);
        near(rapid.applyHealthLoss("a", 1000, 0, 0).appliedIncrease(), 125);
        near(rapid.snapshot(0).stagger(), 125);
        var sameTick = tracker(240, .25);
        sameTick.applyHealthLoss("a", 1000, 0, 0);
        near(sameTick.applyHealthLoss("b", 1000, 0, 0).appliedIncrease(), 0);
        double[] stages = new double[2];
        boolean stunned = false;
        for (int tick = 1; tick <= 960; tick++) {
            if (tick % 120 == 0) rapid.applyHealthLoss("a", 1000, 0, tick);
            var snap=rapid.snapshot(tick);
            stunned |= snap.state() == StaggerTracker.StaggerState.STUNNED;
            if (tick == 240) stages[0] = snap.stagger();
            if (tick == 480) stages[1] = snap.stagger();
            check(snap.stagger() <= 125 + tick * 125.0 / 240.0 + 1e-6,
                    "Rapid stagger exceeded the 12-second budget at " + tick);
        }
        near(stages[0], 250);
        check(stages[1] >= 350 && stages[1] <= 375,
                "Dynamic reduction must pace near one quarter per window");
        check(stunned, "Continued pressure must eventually stun");

        var persisted=tracker(240,.25);
        persisted.applyHealthLoss("a",1000,0,0);
        var saved=persisted.persistentState(80);
        var restored=StaggerTracker.<String>restore(saved,80);
        near(restored.applyHealthLoss("a",1000,0,120).appliedIncrease(),
                persisted.applyHealthLoss("a",1000,0,120).appliedIncrease());
        near(restored.snapshot(120).stagger(),persisted.snapshot(120).stagger());
        var tuned=tracker(120,.2);
        near(tuned.applyHealthLoss("a",1000,0,0).appliedIncrease(),100);
        tuned.applyHealthLoss("b",1000,0,60);
        near(tuned.snapshot(60).stagger(),150);
        var paused = new StaggerTracker<String>(1000,1,.5,240,.25,
                StaggerTracker.DEFAULT_DISTANCE_BANDS,0,20,2,70,80);
        paused.applyHealthLoss("hit",40,0,0);
        near(paused.snapshot(10).stagger(),40);
        paused.pauseDecay(110);
        near(paused.snapshot(110).stagger(),40);
        near(paused.persistentState(110).remainingDecayDelayTicks(),10);
        paused.pauseDecay(110);
        near(paused.persistentState(110).remainingDecayDelayTicks(),10);
        var pausedReload=StaggerTracker.<String>restore(paused.persistentState(110),500);
        near(pausedReload.snapshot(510).stagger(),40);
        near(pausedReload.snapshot(511).stagger(),38);
        near(paused.snapshot(120).stagger(),40);
        near(paused.snapshot(121).stagger(),38);
        paused.pauseDecay(221);
        near(paused.snapshot(221).stagger(),38);
        near(paused.persistentState(221).remainingDecayDelayTicks(),0);
        near(paused.snapshot(222).stagger(),36);
        paused.pauseDecay(232);
        paused.pauseDecay(242);
        near(paused.snapshot(242).stagger(),36);
        near(paused.snapshot(243).stagger(),34);
        // The last tier can round to just under the capacity. Every tier size must still fill the meter.
        for (double fraction : new double[]{.05, .1, .2, .3, .999}) for (int health = 900; health <= 4500; health += 45) {
            var full = new StaggerTracker<String>(health, 1, .16, 1, fraction,
                    StaggerTracker.DEFAULT_DISTANCE_BANDS, 0, 120, 0, 70, 80);
            boolean broken = false;
            for (int tick = 0; tick < 100 && !broken; tick++) broken = full.applyHealthLoss("a", 1e6, 0, tick).triggered();
            check(broken, "Meter never fills with tier " + fraction + " and health " + health);
        }
        System.out.println("StaggerRapidCheck passed: "+checks);
    }
}
