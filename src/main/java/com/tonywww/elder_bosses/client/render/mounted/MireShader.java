package com.tonywww.elder_bosses.client.render.mounted;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;

/** A depth-tested layer below the attack warnings. Keep an ordinary textured path for shader packs. */
public final class MireShader extends RenderType {
    private static ShaderInstance program;
    private static final ShaderStateShard MIRE = new ShaderStateShard(() -> program);
    private static final ShaderStateShard TEXTURED = new ShaderStateShard(GameRenderer::getPositionTexColorShader);
    private static final RenderType BODY = layer(MIRE, true);
    private static final RenderType SURFACE = layer(MIRE, false);
    private static final RenderType PACK_BODY = layer(TEXTURED, true);
    private static final RenderType PACK_SURFACE = layer(TEXTURED, false);

    private MireShader() {
        super("unused", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
                () -> {}, () -> {});
    }

    private static RenderType layer(ShaderStateShard shader, boolean solid) {
        return create(solid ? "elder_bosses_mire_body" : "elder_bosses_mire", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS,
                32768, false, false, CompositeState.builder()
                        .setShaderState(shader)
                        .setTextureState(new TextureStateShard(
                                PlatformResourceLocation.id("textures/entity/mounted_mire.png"), false, false))
                        .setTransparencyState(solid ? NO_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(solid ? COLOR_DEPTH_WRITE : COLOR_WRITE).createCompositeState(false));
    }

    public static void install(ShaderInstance shader) {
        program = shader;
    }

    static boolean loaded() {
        return program != null;
    }

    static RenderType layer(boolean procedural, boolean solid) {
        if (procedural) return solid ? BODY : SURFACE;
        return solid ? PACK_BODY : PACK_SURFACE;
    }
}
