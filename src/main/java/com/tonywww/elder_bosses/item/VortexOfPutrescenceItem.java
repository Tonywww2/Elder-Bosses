package com.tonywww.elder_bosses.item;

import com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig;
import com.tonywww.elder_bosses.platforms.item.PlatformUseDurationItem;
import com.tonywww.elder_bosses.player.PutrescenceCombat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Reusable focus. The wave is anchored only after the full channel completes. */
public final class VortexOfPutrescenceItem extends PlatformUseDurationItem {
    public static final int CHANNEL_TICKS = 20;

    public VortexOfPutrescenceItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.isSpectator() || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    protected int configuredUseDuration() {
        return CHANNEL_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!level.isClientSide()) return;
        double t = 1.0 - (double) remaining / CHANNEL_TICKS;
        double angle = t * Math.PI * 3;
        double radius = 1.1 - .8 * t;
        for (int side = -1; side <= 1; side += 2) {
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    entity.getX() + side * radius * Math.cos(angle), entity.getY() + .12 + t * .75,
                    entity.getZ() + side * radius * Math.sin(angle), 0, .025, 0);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer caster && caster.isAlive() && !caster.isSpectator()
                && !caster.getCooldowns().isOnCooldown(this)) {
            caster.getCooldowns().addCooldown(this, PlatformEquipmentConfig.current().putrescence().vortexCooldownTicks());
            PutrescenceCombat.cast(caster);
        }
        return stack;
    }
}
