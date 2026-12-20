package com.tonywww.elder_bosses.mixin;

import java.util.function.Function;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Configured 2.2.3, the last release for Forge 1.20.1, validates list entries
 * with Integer.parseInt, Long.parseLong or Double.parseDouble. "Add value"
 * opens with empty text, so every numeric list (Elder Bosses has several)
 * crashes the client with NumberFormatException. Treat text that is not a
 * number as invalid, as Configured 2.6 does with tryParse; Configured then
 * shows its "not a number" hint. Absent Configured, nothing is applied.
 */
@Pseudo
@Mixin(targets = "com.mrcrayfish.configured.client.screen.list.ListType", remap = false)
public abstract class ConfiguredListTypeMixin {
    @Inject(method = "getValueParser", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void elderBosses$rejectInvalidNumber(CallbackInfoReturnable<Function<String, Object>> cir) {
        Function<String, Object> parser = cir.getReturnValue();
        if (parser == null) return;
        cir.setReturnValue(text -> {
            try {
                return parser.apply(text);
            } catch (NumberFormatException invalid) {
                return null;
            }
        });
    }
}
