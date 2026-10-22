package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.platforms.entity.BossHealthAttribute;
import com.tonywww.elder_bosses.platforms.entity.PlatformBossAttributes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Preserve vanilla modifier calculation, widening only a marked boss's health. */
@Mixin(AttributeInstance.class)
public abstract class BossHealthAttributeMixin implements BossHealthAttribute {
    @Unique private boolean elderBosses$bossHealth;
    @Shadow protected abstract void setDirty();

    @Override
    public void elderBosses$enableBossHealthRange() {
        if (!elderBosses$bossHealth) {
            elderBosses$bossHealth = true;
            setDirty();
        }
    }

    @Redirect(method = "calculateValue", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/attributes/Attribute;sanitizeValue(D)D"))
    private double elderBosses$healthRange(Attribute attribute, double value) {
        return elderBosses$bossHealth ? PlatformBossAttributes.sanitizeBossHealth(value) : attribute.sanitizeValue(value);
    }
}
