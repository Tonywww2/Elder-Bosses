package com.tonywww.elder_bosses.platforms.client;

import com.tonywww.elder_bosses.platforms.registry.ModItems;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

/** Resolved only by the client after detecting the optional Curios mod. */
public final class PlatformRuneArcClient {
    public static void register() { CuriosRendererRegistry.register(ModItems.GREAT_RUNE_ARC.get(), GreatRuneArcRenderer::new); }
}
