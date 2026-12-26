package com.tonywww.elder_bosses.client.render.region.guard;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import com.tonywww.elder_bosses.region.guard.GuardMove;
import com.tonywww.elder_bosses.region.guard.RegionGuardEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

/** Depth-tested geometry remains readable with particle settings at Minimal. */
final class GuardMarks {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private final VertexConsumer out;
    private final PoseStack.Pose pose;

    private GuardMarks(PoseStack.Pose pose, MultiBufferSource buffers) {
        this.out = buffers.getBuffer(Lines.TYPE);
        this.pose = pose;
    }

    static void render(RegionGuardEntity unit, float partialTick, PoseStack.Pose pose, MultiBufferSource buffers) {
        GuardMarks marks = new GuardMarks(pose, buffers);
        unit.anchor().ifPresent(pos -> {
            Vec3 point = Vec3.atCenterOf(pos).subtract(unit.getPosition(partialTick));
            marks.line(new Vec3(0, unit.getBbHeight() * .8, 0), point, unit.tetherLit() ? .05 : .025,
                    unit.tetherLit() ? 0xfffaca : 0xc18c46, 225);
        });
        GuardMove move = unit.moveInProgress();
        if (move == null) return;
        double age = unit.elapsed() + partialTick;
        Vec3 aim = unit.aimPoint().subtract(unit.position());
        double after = age - move.impact;
        int alpha = age >= move.lock ? 235 : 140;
        Vec3 muzzle = new Vec3(0, unit.getBbHeight() * .68, 0);
        if (move.form == GuardMove.Form.SHOT) {
            if (aim.lengthSqr() < .001) return;
            Vec3 axis = aim.subtract(muzzle).normalize();
            int color = switch (move) {
                case SHUTTLE -> 0xffaa48;
                case SEED -> 0xbcffaa;
                case BALLISTA -> 0xfffced;
                default -> 0xb6e9ff;
            };
            if (after < 0) {
                double length = aim.distanceTo(muzzle);
                for (double d = .5; d < length; d += .74) {
                    marks.line(muzzle.add(axis.scale(d)), muzzle.add(axis.scale(Math.min(length, d + .44))),
                            move == GuardMove.BALLISTA ? .049 : .025, color, alpha);
                }
                marks.ring(muzzle.add(axis.scale(.5)), .12 + .045 * Math.cos(age * .3), .025, color, alpha);
            } else {
                double d = after * move.velocity();
                if (d > move.reach) return;
                Vec3 tip = muzzle.add(axis.scale(d));
                marks.line(tip, tip.subtract(axis.scale(.83)), .04, color, 240);
                marks.line(tip, tip.subtract(axis.scale(.23)), .09, 0xfffae6, 255);
            }
            return;
        }
        if (after > 6) return;
        int fade = after < 0 ? alpha : (int) (245 * (1 - after / 6));
        Vec3 floor = aim.add(0, .066, 0);
        if (move.form == GuardMove.Form.STORM) {
            for (int i = 0; i < 4; i++) {
                Vec3 a = new Vec3(i < 2 ? -1.5 : 1.5, 0, (i == 0 || i == 3) ? -1.5 : 1.5);
                Vec3 b = new Vec3(a.z, 0, -a.x);
                Vec3 fork = a.scale(.54).add(b.scale(.16));
                marks.line(floor.add(a), floor.add(b), .035, 0xffe97c, fade);
                marks.line(floor, floor.add(fork), .045, 0xfffbda, fade);
                marks.line(floor.add(fork), floor.add(a), .031, 0xffe39b, fade);
            }
            if (after >= 0) {
                Vec3 top = floor;
                for (int i = 1; i <= 9; i++) {
                    Vec3 next = floor.add(.39 * Math.sin(i * 5), i * .87, .31 * Math.cos(i * 3));
                    marks.line(top, next, .085, 0xfffddb, fade);
                    top = next;
                }
            }
        } else if (move == GuardMove.DIVE) {
            marks.ring(floor, 1.08, .12, 0x312c43, fade);
            marks.ring(floor, 1 - .83 * Math.min(1, age / move.impact), .045, 0xe8f1ff, fade);
        } else if (move.form == GuardMove.Form.CALL) {
            marks.ring(muzzle, .33 + (age % 8) * .13, .045, 0xffdf92, fade);
        } else if (move.form == GuardMove.Form.LINE && age >= move.lock) {
            Vec3 direction = new Vec3(aim.x, 0, aim.z).normalize();
            Vec3 right = direction.cross(UP);
            int color = move == GuardMove.RIME ? 0x88e9ff : move == GuardMove.STITCH ? 0xff5746 : 0xffdd98;
            double width = move == GuardMove.CHAIN || move == GuardMove.RIME ? .99 : .52;
            for (int side = -1; side <= 1; side += 2) {
                Vec3 edge = right.scale(side * width).add(0, .088, 0);
                for (double i = .4; i < move.reach; i += .75) {
                    marks.line(edge.add(direction.scale(i)), edge.add(direction.scale(Math.min(i + .43, move.reach))),
                            after < 0 ? .025 : .07, color, fade);
                }
                if (after >= 0) {
                    Vec3 tip = edge.add(direction.scale(move.reach));
                    marks.line(muzzle, tip, .056, color, fade);
                }
            }
        } else if (move.form == GuardMove.Form.SWEEP && after >= 0) {
            int color = move == GuardMove.GALE ? 0xaffff5 : move == GuardMove.ROOTS ? 0xeb6556 : 0xffce95;
            double start = Math.atan2(aim.z, aim.x) - Math.PI / 2;
            marks.arc(new Vec3(0, .63, 0), start, Math.PI, move.reach * (.77 + after * .038), .096, color, fade);
        }
    }

    private void ring(Vec3 center, double r, double size, int rgb, int alpha) {
        arc(center, 0, 2 * Math.PI, r, size, rgb, alpha);
    }

    private void arc(Vec3 center, double start, double angle, double r, double size, int rgb, int alpha) {
        Vec3 prev = center.add(r * Math.cos(start), 0, r * Math.sin(start));
        for (int i = 1; i <= 24; i++) {
            double a = start + angle * i / 24;
            Vec3 next = center.add(r * Math.cos(a), 0, r * Math.sin(a));
            line(prev, next, size, rgb, alpha);
            prev = next;
        }
    }

    private void line(Vec3 a, Vec3 b, double width, int rgb, int alpha) {
        Vec3 direction = b.subtract(a).normalize();
        Vec3 right = Math.abs(direction.y) > .99 ? new Vec3(1, 0, 0) : direction.cross(UP).normalize();
        strip(a, b, right.scale(width), rgb, alpha);
        strip(a, b, direction.cross(right).scale(width), rgb, alpha);
    }

    private void strip(Vec3 a, Vec3 b, Vec3 offset, int rgb, int alpha) {
        vertex(a.subtract(offset), rgb, alpha);
        vertex(a.add(offset), rgb, alpha);
        vertex(b.add(offset), rgb, alpha);
        vertex(b.subtract(offset), rgb, alpha);
    }

    private void vertex(Vec3 p, int rgb, int alpha) {
        PlatformVertexConsumer.addPositionColor(out, pose, (float) p.x, (float) p.y, (float) p.z,
                rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha);
    }

    private static final class Lines extends RenderType {
        static final RenderType TYPE = create("elder_bosses_guard_marks", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 16384, false, false, CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private Lines() {
            super("unused", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                    16384, false, false, () -> {}, () -> {});
        }
    }
}
