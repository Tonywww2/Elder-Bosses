package com.tonywww.elder_bosses.platforms.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;

/** World-composite glow and depth-tested inventory glow; neither writes depth. */
public final class GreatRuneHaloRenderType extends RenderType {
    private static ShaderInstance energyShader;
    public static final RenderType HALO = create("elder_bosses_great_rune_halo",
        DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, true,
        CompositeState.builder().setShaderState(RENDERTYPE_LIGHTNING_SHADER)
            .setTransparencyState(LIGHTNING_TRANSPARENCY).setCullState(NO_CULL)
            .setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false));
    public static final RenderType ENERGY = create("elder_bosses_great_rune_energy",
        DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 65536, false, false,
        CompositeState.builder().setShaderState(new ShaderStateShard(() -> energyShader))
            .setTransparencyState(LIGHTNING_TRANSPARENCY).setCullState(NO_CULL)
            .setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false));
    public static final RenderType GUI_HALO = create("elder_bosses_great_rune_halo_gui",
        DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, true,
        CompositeState.builder().setShaderState(RENDERTYPE_LIGHTNING_SHADER)
            .setTransparencyState(LIGHTNING_TRANSPARENCY).setCullState(NO_CULL)
            .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false));
    public static final RenderType GUI_ENERGY = create("elder_bosses_great_rune_energy_gui",
        DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 65536, false, false,
        CompositeState.builder().setShaderState(new ShaderStateShard(() -> energyShader))
            .setTransparencyState(LIGHTNING_TRANSPARENCY).setCullState(NO_CULL)
            .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false));

    public static void installEnergy(ShaderInstance shader) { energyShader = shader; }
    public static boolean energyReady() { return energyShader != null; }

    private GreatRuneHaloRenderType() {
        super("elder_bosses_great_rune_halo", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 65536, false, true, () -> {}, () -> {});
    }
}
