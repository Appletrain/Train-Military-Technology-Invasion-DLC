package io.qihai.content.item;

import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * 香烟 — 耐久 3；主手右键使用消耗 1 点耐久、恢复 1 点理智，冷却 5 秒。
 */
public class CigaretteItem extends Item {

    public static final int MAX_DURABILITY = 3;
    public static final int USE_COOLDOWN_TICKS = 5 * 20;
    /** 理智 0～100 显示中的 1 点 = mood +0.01。 */
    public static final float SANITY_RESTORE = 0.01f;

    public CigaretteItem(Properties properties) {
        super(properties.stacksTo(1).durability(MAX_DURABILITY));
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(
            @NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (stack.getDamageValue() >= stack.getMaxDamage()) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide) {
            if (!player.isCreative()) {
                stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            }
            SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(player);
            if (mood != null) {
                mood.addMood(SANITY_RESTORE);
            }
            player.getCooldowns().addCooldown(this, USE_COOLDOWN_TICKS);
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                    SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.35f, 1.4f);
            if (level instanceof ServerLevel serverLevel) {
                var look = player.getLookAngle();
                serverLevel.sendParticles(
                        ParticleTypes.SMOKE,
                        player.getX() + look.x * 0.4,
                        player.getEyeY() - 0.1,
                        player.getZ() + look.z * 0.4,
                        6, 0.05, 0.05, 0.05, 0.01);
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.containerMenu.broadcastChanges();
                }
            }
        } else {
            player.getCooldowns().addCooldown(this, USE_COOLDOWN_TICKS);
        }
        return InteractionResultHolder.consume(stack);
    }
}
