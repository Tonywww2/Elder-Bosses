package com.tonywww.elder_bosses.client.indicator;

import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;

import java.util.ArrayList;
import java.util.List;

public final class ClientIndicatorGeometry {
    private ClientIndicatorGeometry() {
    }

    public static Mesh create(IndicatorSnapshotPacket snapshot, int maxSegmentsPerShape) {
        int segmentLimit = Math.max(3, maxSegmentsPerShape);
        MeshBuilder builder = new MeshBuilder();
        switch (snapshot.shapeType()) {
            case SECTOR -> appendSector(builder, snapshot, segmentLimit);
            case CAPSULE -> appendCapsule(builder, snapshot, segmentLimit);
            case CIRCLE, ZONE -> appendCircle(builder, snapshot, segmentLimit);
            case ANNULUS -> appendAnnulus(builder, snapshot, segmentLimit);
            case PATH -> appendPath(builder, snapshot, segmentLimit);
            case RECTANGLE -> appendRectangle(builder, snapshot);
        }
        return builder.build();
    }

    /** One warning plane, including paths whose source points have different heights. */
    public static Mesh flat(Mesh mesh, double y) {
        return new Mesh(mesh.fills().stream().map(q -> new Quad(flat(q.first(), y), flat(q.second(), y),
                        flat(q.third(), y), flat(q.fourth(), y), q.start(), q.end())).toList(),
                mesh.borders().stream().map(l -> new Line(flat(l.from(), y), flat(l.to(), y))).toList(),
                mesh.accents().stream().map(l -> new Line(flat(l.from(), y), flat(l.to(), y))).toList());
    }

    private static Vertex flat(Vertex vertex, double y) { return new Vertex(vertex.x(), y, vertex.z()); }

    private static void appendSector(
            MeshBuilder builder,
            IndicatorSnapshotPacket snapshot,
            int segmentLimit
    ) {
        double radius = snapshot.ranges().get(0);
        double arcDegrees = snapshot.ranges().get(1);
        int segments = Math.min(segmentLimit, Math.max(3, (int) Math.ceil(arcDegrees / 7.5)));
        List<Vertex> polygon = new ArrayList<>(segments + 2);
        Vertex anchor = vertex(snapshot.anchor());
        polygon.add(anchor);
        for (int index = 0; index <= segments; index++) {
            double offset = -arcDegrees * 0.5 + arcDegrees * index / segments;
            polygon.add(directedPoint(snapshot, radius, offset));
        }
        for (int index = 1; index + 1 < polygon.size(); index++) {
            builder.addQuad(anchor, anchor, polygon.get(index), polygon.get(index + 1));
        }
        builder.addLoop(polygon);
    }

    private static void appendCapsule(
            MeshBuilder builder,
            IndicatorSnapshotPacket snapshot,
            int segmentLimit
    ) {
        double yaw = Math.toRadians(snapshot.directionYawDegrees());
        appendCapsule(builder, vertex(snapshot.anchor()), -Math.sin(yaw), Math.cos(yaw),
                snapshot.ranges().get(0), snapshot.ranges().get(1) * 0.5, segmentLimit);
    }

    /** A straight front can sweep through both rounded ends without stretching the caps. */
    private static void appendCapsule(MeshBuilder builder, Vertex origin, double dx, double dz,
                                      double length, double radius, int segmentLimit) {
        int steps = (segmentLimit - 2) / 4;
        if (steps == 0) {
            // At the lowest geometry budgets even two pointed caps would exceed the limit.
            Vertex end = new Vertex(origin.x() + dx * length, origin.y(), origin.z() + dz * length);
            Vertex a = segmentLimit == 3 ? origin : side(origin, dx, dz, -radius);
            Vertex b = segmentLimit == 3 ? origin : side(origin, dx, dz, radius);
            Vertex c = side(end, dx, dz, radius), d = side(end, dx, dz, -radius);
            builder.addQuad(a, b, c, d);
            builder.addLoop(segmentLimit == 3 ? List.of(a, c, d) : List.of(a, b, c, d));
            return;
        }
        Vertex[] outline = new Vertex[4 * steps + 2];
        double span = length + 2 * radius;
        Vertex left = null, right = null;
        double previous = 0;
        for (int i = 0; i <= steps * 2 + 1; i++) {
            boolean far = i > steps;
            double angle = (far ? i - steps - 1 : i - steps) * (Math.PI / 2) / steps;
            double forward = (far ? length : 0) + Math.sin(angle) * radius;
            double width = i == 0 || i == steps * 2 + 1 ? 0 : Math.cos(angle) * radius;
            Vertex center = new Vertex(origin.x() + forward * dx, origin.y(), origin.z() + forward * dz);
            Vertex nextLeft = side(center, dx, dz, -width);
            Vertex nextRight = side(center, dx, dz, width);
            // Keep the perimeter contiguous so alternating dashes cover both sides.
            outline[i] = nextLeft;
            if (width > 0) outline[outline.length - i] = nextRight;
            double fraction = (forward + radius) / span;
            if (i > 0) {
                builder.fills.add(new Quad(left, right, nextRight, nextLeft, previous, fraction));
            }
            left = nextLeft;
            right = nextRight;
            previous = fraction;
        }
        builder.addLoop(List.of(outline));
    }

    private static Vertex side(Vertex center, double dx, double dz, double offset) {
        return new Vertex(center.x() + dz * offset, center.y(), center.z() - dx * offset);
    }

    private static void appendCircle(
            MeshBuilder builder,
            IndicatorSnapshotPacket snapshot,
            int segmentLimit
    ) {
        List<Vertex> ring = ring(
                snapshot.anchor(),
                snapshot.ranges().get(0),
            segmentLimit
        );
        builder.addFan(ring);
        builder.addLoop(ring);
        if (snapshot.indicatorId().endsWith(":rot_zone")
                && snapshot.state() == IndicatorSnapshotPacket.IndicatorState.PERSISTENT) {
            double radius = snapshot.ranges().get(0);
            for (int i = 0; i < 12; i++) {
                double degrees = i * 30;
                var tip = directedPoint(snapshot, radius - Math.min(0.38, radius * 0.12), degrees);
                builder.addLine(directedPoint(snapshot, radius, degrees - 1.6), tip);
                builder.addLine(tip, directedPoint(snapshot, radius, degrees + 1.6));
            }
        }
    }

    private static void appendAnnulus(
            MeshBuilder builder,
            IndicatorSnapshotPacket snapshot,
            int segmentLimit
    ) {
        double innerRadius = snapshot.ranges().get(0);
        double outerRadius = snapshot.ranges().get(1);
        int segments = segmentLimit;
        List<Vertex> outer = ring(snapshot.anchor(), outerRadius, segments);
        if (innerRadius == outerRadius) {
            builder.addLoop(outer);
            return;
        }
        if (innerRadius == 0.0) {
            builder.addFan(outer);
            builder.addLoop(outer);
            return;
        }

        List<Vertex> inner = ring(snapshot.anchor(), innerRadius, segments);
        for (int index = 0; index < segments; index++) {
            int next = (index + 1) % segments;
            builder.addQuad(inner.get(next), inner.get(index), outer.get(index), outer.get(next));
        }
        builder.addLoop(outer);
        builder.addLoop(inner);
    }

    private static void appendPath(
            MeshBuilder builder,
            IndicatorSnapshotPacket snapshot,
            int segmentLimit
    ) {
        List<IndicatorSnapshotPacket.Point> points = sampledPathPoints(
                snapshot.pathPoints(),
                segmentLimit
        );
        double width = snapshot.ranges().get(0);
        if (width == 0.0) {
            for (int index = 0; index + 1 < points.size(); index++) {
                builder.addLine(vertex(points.get(index)), vertex(points.get(index + 1)));
            }
            return;
        }

        double halfWidth = width * 0.5;
        if (points.size() == 2 && snapshot.indicatorId().contains(":scarlet_phantoms:")) {
            // These paths preserve flight height for the visual projection, but the real strike
            // still has capsule end caps. Keep the warning's horizontal footprint identical.
            var from = points.get(0);
            var to = points.get(1);
            double dx = to.x() - from.x(), dz = to.z() - from.z(), length = Math.hypot(dx, dz);
            if (length > 0) {
                Vertex start = flat(vertex(from), to.y());
                appendCapsule(builder, start, dx / length, dz / length, length, halfWidth, segmentLimit);
                builder.addAccent(start, vertex(to));
                return;
            }
        }
        // Traverse the sampled path at constant ground speed even when segments have unequal lengths.
        double total = 0, travelled = 0;
        for (int i = 1; i < points.size(); i++) {
            var a = points.get(i - 1);
            var b = points.get(i);
            total += Math.hypot(b.x() - a.x(), b.z() - a.z());
        }
        for (int index = 0; index + 1 < points.size(); index++) {
            IndicatorSnapshotPacket.Point from = points.get(index);
            IndicatorSnapshotPacket.Point to = points.get(index + 1);
            double deltaX = to.x() - from.x();
            double deltaZ = to.z() - from.z();
            double length = Math.hypot(deltaX, deltaZ);
            if (length == 0.0) {
                continue;
            }
            double offsetX = -deltaZ / length * halfWidth;
            double offsetZ = deltaX / length * halfWidth;
            Vertex fromLeft = new Vertex(from.x() + offsetX, from.y(), from.z() + offsetZ);
            Vertex fromRight = new Vertex(from.x() - offsetX, from.y(), from.z() - offsetZ);
            Vertex toRight = new Vertex(to.x() - offsetX, to.y(), to.z() - offsetZ);
            Vertex toLeft = new Vertex(to.x() + offsetX, to.y(), to.z() + offsetZ);
            builder.fills.add(new Quad(fromLeft, fromRight, toRight, toLeft, travelled / total, (travelled + length) / total));
            travelled += length;
            builder.addLoop(List.of(fromLeft, fromRight, toRight, toLeft));
            builder.addAccent(vertex(from), vertex(to));
        }
    }

    private static void appendRectangle(
            MeshBuilder builder,
            IndicatorSnapshotPacket snapshot
        ) {
        double length = snapshot.ranges().get(0);
        double width = snapshot.ranges().get(1);
        double halfWidth = width * 0.5;
        List<Vertex> polygon = List.of(
            localPoint(snapshot, -halfWidth, 0.0),
            localPoint(snapshot, halfWidth, 0.0),
            localPoint(snapshot, halfWidth, length),
            localPoint(snapshot, -halfWidth, length)
        );
        builder.addQuad(polygon.get(0), polygon.get(1), polygon.get(2), polygon.get(3));
        builder.addLoop(polygon);
    }

    private static List<IndicatorSnapshotPacket.Point> sampledPathPoints(
            List<IndicatorSnapshotPacket.Point> points,
            int segmentLimit
    ) {
        if (points.size() <= segmentLimit + 1) {
            return points;
        }
        List<IndicatorSnapshotPacket.Point> sampled = new ArrayList<>(segmentLimit + 1);
        int lastIndex = points.size() - 1;
        for (int index = 0; index <= segmentLimit; index++) {
            int sourceIndex = (int) Math.round((double) lastIndex * index / segmentLimit);
            sampled.add(points.get(sourceIndex));
        }
        return sampled;
    }

    private static List<Vertex> ring(
            IndicatorSnapshotPacket.Point center,
            double radius,
            int segments
    ) {
        List<Vertex> points = new ArrayList<>(segments);
        for (int index = 0; index < segments; index++) {
            double angle = Math.PI * 2.0 * index / segments;
            points.add(new Vertex(
                    center.x() + Math.cos(angle) * radius,
                    center.y(),
                    center.z() + Math.sin(angle) * radius
            ));
        }
        return points;
    }

    private static Vertex directedPoint(
            IndicatorSnapshotPacket snapshot,
            double distance,
            double yawOffsetDegrees
    ) {
        double yaw = Math.toRadians(snapshot.directionYawDegrees() + yawOffsetDegrees);
        return new Vertex(
                snapshot.anchor().x() - Math.sin(yaw) * distance,
                snapshot.anchor().y(),
                snapshot.anchor().z() + Math.cos(yaw) * distance
        );
    }

    static Vertex localPoint(
            IndicatorSnapshotPacket snapshot,
            double rightDistance,
            double forwardDistance
    ) {
        double yaw = Math.toRadians(snapshot.directionYawDegrees());
        double rightX = Math.cos(yaw);
        double rightZ = Math.sin(yaw);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        return new Vertex(
                snapshot.anchor().x() + rightX * rightDistance + forwardX * forwardDistance,
                snapshot.anchor().y(),
                snapshot.anchor().z() + rightZ * rightDistance + forwardZ * forwardDistance
        );
    }

    private static Vertex vertex(IndicatorSnapshotPacket.Point point) {
        return new Vertex(point.x(), point.y(), point.z());
    }

    public record Vertex(double x, double y, double z) {
        public Vertex towards(Vertex to, double t) {
            if (t >= 1) return to;
            if (t <= 0) return this;
            return new Vertex(x + (to.x - x) * t, y + (to.y - y) * t, z + (to.z - z) * t);
        }
    }

    /** The first/second edge grows toward fourth/third over the specified fraction of the warning. */
    public record Quad(Vertex first, Vertex second, Vertex third, Vertex fourth, double start, double end) {
        public Quad(Vertex first, Vertex second, Vertex third, Vertex fourth) {
            this(first, second, third, fourth, 0, 1);
        }

        public double fraction(double progress) {
            if (progress >= end) return 1;
            if (progress <= start) return 0;
            return (progress - start) / (end - start);
        }
    }

    public record Line(Vertex from, Vertex to) {
        double length() {
            double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    public record Mesh(List<Quad> fills, List<Line> borders, List<Line> accents) {
        public Mesh {
            fills = List.copyOf(fills);
            borders = List.copyOf(borders);
            accents = List.copyOf(accents);
        }
    }

    private static final class MeshBuilder {
        private final List<Quad> fills = new ArrayList<>();
        private final List<Line> borders = new ArrayList<>();
        private final List<Line> accents = new ArrayList<>();

        private void addFan(List<Vertex> polygon) {
            if (polygon.size() < 3) {
                return;
            }
            Vertex center = center(polygon);
            for (int index = 0; index < polygon.size(); index++) {
                Vertex current = polygon.get(index);
                Vertex next = polygon.get((index + 1) % polygon.size());
                addQuad(center, center, current, next);
            }
        }

        private void addQuad(Vertex first, Vertex second, Vertex third, Vertex fourth) {
            fills.add(new Quad(first, second, third, fourth));
        }

        private void addLoop(List<Vertex> points) {
            for (int index = 0; index < points.size(); index++) {
                addLine(points.get(index), points.get((index + 1) % points.size()));
            }
        }

        private void addLine(Vertex from, Vertex to) {
            borders.add(new Line(from, to));
        }

        private void addAccent(Vertex from, Vertex to) {
            accents.add(new Line(from, to));
        }

        private Mesh build() {
            return new Mesh(fills, borders, accents);
        }

        private static Vertex center(List<Vertex> points) {
            double x = 0.0;
            double y = 0.0;
            double z = 0.0;
            for (Vertex point : points) {
                x += point.x();
                y += point.y();
                z += point.z();
            }
            double divisor = points.size();
            return new Vertex(x / divisor, y / divisor, z / divisor);
        }
    }
}
