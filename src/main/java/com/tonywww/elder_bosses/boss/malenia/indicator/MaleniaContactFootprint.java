package com.tonywww.elder_bosses.boss.malenia.indicator;

import com.tonywww.elder_bosses.boss.malenia.execution.MaleniaServerIntent.SourceHit;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceCollision;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSpatial;

import java.util.concurrent.ConcurrentHashMap;

/** Read-only, actor-local approximation for the ground preview. Never used to resolve hits. */
record MaleniaContactFootprint(double reach, double forward, double halfWidth, double yaw, double arc) {
    private record Sample(double distance, double radius, double angle) {}
    private record Key(int clip, int event) {}
    // Only immutable bank indices and unscaled dimensions survive the first sample.
    private static final ConcurrentHashMap<Key, MaleniaContactFootprint> CACHE = new ConcurrentHashMap<>();

    static MaleniaContactFootprint of(SourceHit hit) {
        return CACHE.computeIfAbsent(new Key(hit.clip(), hit.eventIndex()), MaleniaContactFootprint::fit);
    }

    private static MaleniaContactFootprint fit(Key key) {
        var bank = MaleniaSourceBank.instance();
        var clip = bank.clip(key.clip());
        var first = clip.events().stream().filter(e -> e.index() == key.event()).findFirst().orElseThrow();
        double radius = first.attack().get("hit0_Radius").getAsDouble();
        if (radius > 1) return new MaleniaContactFootprint(radius, radius, radius, 0, 360);

        var pose = bank.pose(key.clip());
        var rest = bank.pose(20).masterTranslationDelta(0);
        double body = MaleniaSourceCollision.bodyRadius(1);
        double reach = body, forward = body, halfWidth = body;
        double minAngle = 0, maxAngle = 0;
        var outline = new java.util.ArrayList<Sample>();
        for (var event : clip.events()) {
            if (event.type() != 1 || event.attack() == null || event.start() != first.start()
                    || event.stateInfo() == 312 || event.stateInfo() != first.stateInfo()) continue;
            var attack = event.attack();
            int steps = Math.max(4, Math.min(16, (int) Math.ceil((event.end() - event.start()) * 30)));
            for (int step = 0; step <= steps; step++) {
                long time = Math.round((event.start() + (event.end() - event.start()) * step / steps) * 1_000_000);
                var sample = pose.sampleJoint(time, 129);
                var master = pose.masterTranslationDelta(time);
                for (int slot = 0; slot < 16; slot++) {
                    String prefix = "hit" + slot + "_";
                    if (!attack.has(prefix + "Radius")) break;
                    double r = attack.get(prefix + "Radius").getAsDouble();
                    if (r <= 0 || attack.get(prefix + "DmyPoly1").getAsInt() < 0) continue;
                    for (int end = 1; end <= 2; end++) {
                        int dummy = attack.get(prefix + "DmyPoly" + end).getAsInt();
                        if (dummy < 0) continue;
                        var anchor = bank.anchor(dummy);
                        var p = MaleniaSpatial.contactPoint(sample.bindPoint(anchor.bone(), anchor.point()), master, rest, 1);
                        double distance = Math.hypot(p.x(), p.z());
                        reach = Math.max(reach, distance + r);
                        forward = Math.max(forward, -p.z());
                        halfWidth = Math.max(halfWidth, Math.abs(p.x()) + r);
                        if (distance > body) outline.add(new Sample(distance, r, Math.toDegrees(Math.atan2(-p.x(), -p.z()))));
                    }
                }
            }
        }
        // A hilt passing behind the shoulder must not widen the outer blade arc to a full circle.
        for (var point : outline) {
            if (point.distance() + point.radius() < reach * 0.52) continue;
            double spread = Math.toDegrees(Math.asin(Math.min(1, point.radius() / point.distance())));
            minAngle = Math.min(minAngle, point.angle() - spread);
            maxAngle = Math.max(maxAngle, point.angle() + spread);
        }
        double arc = Math.min(360, Math.max(36, maxAngle - minAngle));
        return new MaleniaContactFootprint(reach, forward, halfWidth, (minAngle + maxAngle) / 2, arc);
    }
}
