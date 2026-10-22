package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.platforms.client.GreatRuneHaloRenderer;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draw inventory halos after the preview entity writes depth, before its GUI projection is removed. */
@Mixin(InventoryScreen.class)
public abstract class GreatRuneInventoryPreviewMixin {
    @Inject(method="renderEntityInInventory",at=@At("HEAD"))
    private static void elderBosses$beginRunePreview(CallbackInfo ci) {GreatRuneHaloRenderer.beginGui();}

    @Inject(method="renderEntityInInventory",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/gui/GuiGraphics;flush()V",shift=At.Shift.AFTER))
    private static void elderBosses$renderRunePreview(CallbackInfo ci) {GreatRuneHaloRenderer.renderGui();}

    @Inject(method="renderEntityInInventory",at=@At("RETURN"))
    private static void elderBosses$endRunePreview(CallbackInfo ci) {GreatRuneHaloRenderer.endGui();}
}
