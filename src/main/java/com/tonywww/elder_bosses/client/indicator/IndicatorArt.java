package com.tonywww.elder_bosses.client.indicator;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleBinaryOperator;

/** Pixel coordinates in the unscaled 120x56 Aseprite ink layer. Fill geometry stays independent of UVs. */
public final class IndicatorArt {
    private static final int[] COLUMN = {6, 45, 82};
    private static final double PIXEL = .105;
    private static final double PERIOD = 10 * PIXEL;
    final List<Sprite> sprites = new ArrayList<>();

    record Sprite(double x, double y, double z, double endX, double endY, double endZ, double rx, double rz,
                  double u0, double v0, double u1, double v1, int alpha) {}

    public static int stage(IndicatorProgress cue, double fraction) {
        if (cue.red() || cue.active()) return 2;
        return cue.fill() > 0 && cue.fill() >= fraction ? 1 : 0;
    }

    /** Carry the UV phase around bends and across the white/gold boundary. */
    public double chain(double x, double z, double u, double v, double phase, int stage, int alpha) {
        return chain(x, 0, z, u, 0, v, phase, stage, alpha);
    }

    double chain(double x, double y, double z, double u, double h, double v, double phase, int stage, int alpha) {
        double length = Math.hypot(u - x, v - z);
        if (!Double.isFinite(length) || length < 1e-6 || alpha <= 0) return phase;
        double dx = (u - x) / length, dy = (h - y) / length, dz = (v - z) / length;
        int column = COLUMN[stage] + 1;
        // The first gold pair in the middle example starts ten pixels below the white pair.
        int bottom = stage == 1 ? 33 : 23;
        phase %= PERIOD;
        // A very long configured lane must not allocate an unbounded number of links.
        double stretch = Math.max(1, length / (256 * PERIOD));
        double at = 0;
        while (at < length - 1e-6) {
            double size = Math.min(length - at, (PERIOD - phase) * stretch);
            double next = at + size;
            sprites.add(new Sprite(x + dx*at, y + dy*at, z + dz*at, x + dx*next, y + dy*next, z + dz*next,
                    dz * 2 * PIXEL, -dx * 2 * PIXEL, column, bottom - phase/PIXEL,
                    column + 4, bottom - (phase + size/stretch)/PIXEL, alpha));
            phase += size/stretch;
            if (phase >= PERIOD - 1e-6) phase = 0;
            at = next;
        }
        return phase;
    }

    /** Straight two-pixel gold stroke from the lower crossbar. */
    void front(ClientIndicatorGeometry.Vertex a, ClientIndicatorGeometry.Vertex b, int alpha) {
        double dx = b.x()-a.x(), dz = b.z()-a.z(), len = Math.hypot(dx, dz);
        if (len < .01) return;
        double x = (a.x()+b.x())*.5, y = (a.y()+b.y())*.5, z = (a.z()+b.z())*.5;
        double nx = dz*.075/len, nz = -dx*.075/len;
        sprites.add(new Sprite(x-nx, y, z-nz, x+nx, y, z+nz, dx*.5, dz*.5, 52, 48, 55, 46, alpha));
    }

    public void arrow(double x, double z, double dx, double dz, double width, int stage, int alpha) {
        arrow(x, 0, z, dx, dz, width, stage, alpha);
    }

    void arrow(double x, double y, double z, double dx, double dz, double width, int stage, int alpha) {
        symbol(x, y, z, dx, dz, width, COLUMN[stage] + 10, 24, 9, 5, 2.5, alpha);
    }

    public void crest(double x, double z, double dx, double dz, double width, boolean head, int stage, int alpha) {
        crest(x, 0, z, dx, dz, width, head, stage, alpha);
    }

    void crest(double x, double y, double z, double dx, double dz, double width, boolean head, int stage, int alpha) {
        boolean pointed = head && stage != 1;
        symbol(x, y, z, dx, dz, width, COLUMN[stage], pointed ? 2 : 44, 29, pointed ? 10 : 6,
                pointed ? 6.5 : 2.5, alpha);
    }

    private void symbol(double x, double y, double z, double dx, double dz, double width,
                        int u, int v, int w, int h, double pin, int alpha) {
        double len = Math.hypot(dx, dz);
        if (width <= 0 || len < 1e-6 || alpha <= 0) return;
        dx /= len;
        dz /= len;
        double pixel = width / w;
        sprites.add(new Sprite(x - dx*(h-pin)*pixel, y, z - dz*(h-pin)*pixel, x + dx*pin*pixel, y,
                z + dz*pin*pixel, dz*width*.5, -dx*width*.5, u, v+h, u+w, v, alpha));
    }

    /** Fetch the texture buffer only after the caller finishes emitting its colour-only quads. */
    public void draw(PoseStack.Pose pose, MultiBufferSource buffers, DoubleBinaryOperator ground) {
        if (sprites.isEmpty()) return;
        VertexConsumer out = buffers.getBuffer(Layer.VISIBLE);
        for (Sprite sprite : sprites) onGround(out, pose, sprite, ground, 0, 0, 1, 1);
    }

    void draw(PoseStack.Pose pose, MultiBufferSource.BufferSource buffers, double offset,
              boolean through, double occluded) {
        if (sprites.isEmpty()) return;
        pass(pose, buffers, offset, through ? Layer.THROUGH : Layer.VISIBLE, 1);
        if (!through && occluded > 0) pass(pose, buffers, offset, Layer.HIDDEN, occluded);
    }

    private void pass(PoseStack.Pose pose, MultiBufferSource.BufferSource buffers, double offset,
                      RenderType layer, double opacity) {
        VertexConsumer out = buffers.getBuffer(layer);
        for (Sprite s : sprites) {
            int alpha = (int) Math.round(s.alpha * opacity);
            if (alpha <= 0) continue;
            quad(out, pose, s, 0, 0, 1, 1, s.y + offset, s.endY + offset, Math.min(255, alpha));
        }
        buffers.endBatch(layer);
    }

    /** Keep flat glyphs intact. Subdivide only across changes of tread, preserving the original UVs. */
    private static void onGround(VertexConsumer out, PoseStack.Pose pose, Sprite s, DoubleBinaryOperator ground,
                                 double l, double a, double r, double b) {
        double mid = (a + b) * .5;
        double x = s.x + (s.endX - s.x)*mid + s.rx*(l+r-1);
        double z = s.z + (s.endZ - s.z)*mid + s.rz*(l+r-1);
        double y = ground.applyAsDouble(x, z);
        double dx = s.rx*(r-l), dz = s.rz*(r-l);
        if (dx*dx + dz*dz > .01 && differs(ground, x, z, dx, dz, y)) {
            onGround(out, pose, s, ground, l, a, (l+r)*.5, b);
            onGround(out, pose, s, ground, (l+r)*.5, a, r, b);
            return;
        }
        dx = (s.endX - s.x)*(b-a)*.5;
        dz = (s.endZ - s.z)*(b-a)*.5;
        if (dx*dx + dz*dz > .01 && differs(ground, x, z, dx, dz, y)) {
            onGround(out, pose, s, ground, l, a, r, mid);
            onGround(out, pose, s, ground, l, mid, r, b);
            return;
        }
        if (Double.isFinite(y)) quad(out, pose, s, l, a, r, b, y, y, s.alpha);
    }

    private static boolean differs(DoubleBinaryOperator ground, double x, double z, double dx, double dz, double y) {
        return Double.compare(ground.applyAsDouble(x-dx, z-dz), y) != 0
                || Double.compare(ground.applyAsDouble(x+dx, z+dz), y) != 0;
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, Sprite s, double l, double a,
                             double r, double b, double y, double h, int alpha) {
        vertex(out, pose, s, l, a, y, alpha);
        vertex(out, pose, s, r, a, y, alpha);
        vertex(out, pose, s, r, b, h, alpha);
        vertex(out, pose, s, l, b, h, alpha);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, Sprite s,
                               double u, double v, double y, int alpha) {
        double x = s.x + (s.endX - s.x)*v + s.rx*(2*u-1);
        double z = s.z + (s.endZ - s.z)*v + s.rz*(2*u-1);
        PlatformVertexConsumer.addPositionColorUv(out, pose, (float)x, (float)y, (float)z, 255, 255, 255, alpha,
                (float)((s.u0 + (s.u1-s.u0)*u)/120), (float)((s.v0 + (s.v1-s.v0)*v)/56));
    }

    private static final class Layer extends RenderType {
        static final RenderType VISIBLE = make("visible", LEQUAL_DEPTH_TEST);
        static final RenderType THROUGH = make("through", NO_DEPTH_TEST);
        static final RenderType HIDDEN = make("hidden", GREATER_DEPTH_TEST);

        private Layer() {
            super("unused", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
                    () -> {}, () -> {});
        }

        private static RenderType make(String name, DepthTestStateShard depth) {
            return create("elder_bosses_indicator_" + name, DefaultVertexFormat.POSITION_TEX_COLOR,
                    VertexFormat.Mode.QUADS, 1536, false, false, CompositeState.builder()
                            .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
                            .setTextureState(new TextureStateShard(PlatformResourceLocation.id(
                                    "textures/indicator/attack_range.png"), false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(depth)
                            .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
    }
}
