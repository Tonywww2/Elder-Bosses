package com.tonywww.elder_bosses.client.indicator;

import com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.Mesh;
import com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.Vertex;
import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;

/** Map the same ink to the edges of the actual hit mesh, including the rounded ends of sweeps. */
final class IndicatorPattern {
    private IndicatorPattern() {}

    // Active areas use their skill colour and a white boundary so red
    // lasts only until impact, even on a long-lived pool.
    private static int stage(IndicatorProgress cue, double fraction) {
        return cue.active() ? 0 : IndicatorArt.stage(cue, fraction);
    }

    static void decorate(IndicatorArt art, IndicatorSnapshotPacket snapshot, Mesh mesh, IndicatorProgress cue, int alpha) {
        if (alpha <= 0) return;
        if (mesh.fills().isEmpty()) {
            double length = 0;
            for (var edge : mesh.borders()) length += edge.length();
            double remaining = length * cue.fill(), phase = 0;
            for (var edge : mesh.borders()) {
                if (edge.length() > 0) phase = side(art, edge.from(), edge.to(), remaining / edge.length(), phase, cue, alpha);
                remaining -= edge.length();
            }
            return;
        }
        switch (snapshot.shapeType()) {
            case PATH, CAPSULE, RECTANGLE -> lane(art, mesh, cue, alpha);
            case CIRCLE, ZONE, ANNULUS, SECTOR -> radial(art, snapshot, mesh, cue, alpha);
        }
    }

    private static double chain(IndicatorArt art, Vertex a, Vertex b, double phase, int ink, int alpha) {
        return art.chain(a.x(), a.y(), a.z(), b.x(), b.y(), b.z(), phase, ink, alpha);
    }

    private static double side(IndicatorArt art, Vertex a, Vertex b, double fill, double phase,
                               IndicatorProgress cue, int alpha) {
        Vertex mid = a.towards(b, fill);
        if (fill > 0) phase = chain(art, a, mid, phase, stage(cue, 0), alpha);
        if (fill < 1) phase = chain(art, mid, b, phase, 0, alpha);
        return phase;
    }

    private static void lane(IndicatorArt art, Mesh mesh, IndicatorProgress cue, int alpha) {
        var first = mesh.fills().get(0);
        var last = mesh.fills().get(mesh.fills().size() - 1);
        double left = 0, right = 0, width = 0, length = 0;
        for (var q : mesh.fills()) {
            width = Math.max(width, distance(q.first(), q.second()));
            Vertex a = q.first().towards(q.second(), .5), b = q.fourth().towards(q.third(), .5);
            length += distance(a, b);
        }
        int arrows = Math.max(1, Math.min(12, (int)(length / 4.5)));
        int next = 0;
        for (var q : mesh.fills()) {
            double t = q.fraction(cue.fill());
            left = side(art, q.first(), q.fourth(), t, left, cue, alpha);
            right = side(art, q.second(), q.third(), t, right, cue, alpha);
            if (t > 0 && t < 1) {
                art.front(q.first().towards(q.fourth(), t), q.second().towards(q.third(), t), alpha);
            }
            Vertex a = q.first().towards(q.second(), .5), b = q.fourth().towards(q.third(), .5);
            while (next < arrows && (next + .5) / arrows <= q.end()) {
                double fraction = (next++ + .5) / arrows;
                Vertex mark = a.towards(b, q.fraction(fraction));
                art.arrow(mark.x(), mark.y(), mark.z(), b.x()-a.x(), b.z()-a.z(),
                        Math.min(1.6, Math.min(length*.48, width*.46)), stage(cue, fraction), alpha);
            }
        }
        cap(art, first.first(), first.second(), first.fourth().towards(first.third(), .5),
                width, false, stage(cue, 0), alpha);
        cap(art, last.fourth(), last.third(), last.first().towards(last.second(), .5),
                width, true, stage(cue, 1), alpha);
    }

    private static double distance(Vertex a, Vertex b) {
        return Math.hypot(b.x()-a.x(), b.z()-a.z());
    }

    private static void cap(IndicatorArt art, Vertex a, Vertex b, Vertex inside, double width,
                            boolean head, int ink, int alpha) {
        Vertex at = a.towards(b, .5);
        double span = distance(a, b);
        double w = Math.min(5.2, span > .01 ? span * 1.22 : width * .65);
        if (span > w) {
            double t = .5 * (1 - w / span);
            chain(art, a, a.towards(b, t), 0, ink, alpha);
            chain(art, b, b.towards(a, t), 0, ink, alpha);
        }
        double sign = head ? 1 : -1;
        art.crest(at.x(), at.y(), at.z(), sign*(at.x()-inside.x()), sign*(at.z()-inside.z()), w, head, ink, alpha);
    }

    private static void radial(IndicatorArt art, IndicatorSnapshotPacket s, Mesh mesh, IndicatorProgress cue, int alpha) {
        boolean sector = s.shapeType() == IndicatorSnapshotPacket.ShapeType.SECTOR;
        double inner = s.shapeType() == IndicatorSnapshotPacket.ShapeType.ANNULUS ? s.ranges().get(0) : 0;
        double outer = s.ranges().get(s.shapeType() == IndicatorSnapshotPacket.ShapeType.ANNULUS ? 1 : 0);
        double span = sector ? Math.toRadians(s.ranges().get(1)) : 2*Math.PI;
        double phase = 0, inside = 0;
        for (var q : mesh.fills()) {
            phase = chain(art, q.third(), q.fourth(), phase, stage(cue, 1), alpha);
            if (inner > 0) inside = chain(art, q.second(), q.first(), inside, stage(cue, 0), alpha);
            if (cue.fill() > 0 && cue.fill() < 1) {
                art.front(q.second().towards(q.third(), cue.fill()), q.first().towards(q.fourth(), cue.fill()), alpha);
            }
        }
        if (sector && span < 2*Math.PI - .001) {
            var first = mesh.fills().get(0);
            var last = mesh.fills().get(mesh.fills().size() - 1);
            side(art, first.first(), first.third(), cue.fill(), 0, cue, alpha);
            side(art, last.first(), last.fourth(), cue.fill(), 0, cue, alpha);
        }

        double yaw = Math.toRadians(s.directionYawDegrees());
        int marks = sector ? 1 : outer >= 2.25 ? 4 : 1;
        double width = Math.min(3.25, Math.min(span * outer * .55, outer * 1.12));
        for (int i = 0; i < marks; i++) {
            double angle = yaw + 2*Math.PI*i/marks;
            double dx = -Math.sin(angle), dz = Math.cos(angle);
            var a = s.anchor();
            double mid = (inner + outer) * .5;
            art.crest(a.x()+dx*outer, a.y(), a.z()+dz*outer, dx, dz, width, true, stage(cue, 1), alpha);
            if (outer-inner > 1.25) {
                art.arrow(a.x()+dx*mid, a.y(), a.z()+dz*mid, dx, dz,
                        Math.min(width*.4, (outer-inner)*.45), stage(cue, .5), alpha);
            }
        }
    }
}
