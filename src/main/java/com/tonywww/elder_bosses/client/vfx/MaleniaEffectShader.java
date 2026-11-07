package com.tonywww.elder_bosses.client.vfx;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;

public final class MaleniaEffectShader {
    private static ShaderInstance shader;
    private static ShaderInstance petalsShader;
    public static final RenderType EFFECT = EffectRenderType.createEffect(false);
    public static final RenderType PETALS = EffectRenderType.createEffect(true);
    private MaleniaEffectShader() {}
    public static void install(ShaderInstance instance) { shader = instance; }
    public static void installPetals(ShaderInstance instance) { petalsShader = instance; }
    public static boolean ready() { return shader != null; }
    public static boolean petalsReady() { return petalsShader != null; }

    private static final class EffectRenderType extends RenderType {
        private EffectRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int size,
                                 boolean crumbling, boolean sorted, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sorted, setup, clear);
        }
        private static RenderType createEffect(boolean petals) {
            var state = CompositeState.builder()
                            // A queued petal draw must never inherit a blade trail's untextured mode.
                            .setShaderState(new ShaderStateShard(() -> petals ? petalsShader : shader))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
                            .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE);
            if (petals) state.setTextureState(new TextureStateShard(
                    com.tonywww.elder_bosses.platforms.PlatformResourceLocation.id("textures/effect/malenia_aeonia_petal.png"), false, false));
            return create(petals ? "elder_bosses_malenia_petals" : "elder_bosses_malenia_effect",
                    DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS,
                    petals ? 65536 : 1536, false, true, state.createCompositeState(false));
        }
    }
}
