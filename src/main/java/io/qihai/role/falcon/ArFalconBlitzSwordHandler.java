package io.qihai.role.falcon;

import io.qihai.QihaiMod;
import io.qihai.content.combat.WeaponHealthTracker;
import io.qihai.content.combat.WeaponUseRestrictions;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * 剑载核心钻石剑：命中对武器血条造成 {@link #HIT_DAMAGE} 点伤害；
 * 目标播放受击特效且不触发击退。
 */
public final class ArFalconBlitzSwordHandler {

    /** 剑载核心单次命中伤害 */
    public static final int HIT_DAMAGE = 35;

    /** 命中瞬间临时满击退抗性，避免 hurt 带出击退 */
    private static final AttributeModifier HIT_NO_KNOCKBACK = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "blitz_core_hit_no_knockback"),
            1.0,
            AttributeModifier.Operation.ADD_VALUE);

    private ArFalconBlitzSwordHandler() {
    }

    public static void register() {
        AttackEntityCallback.EVENT.register(ArFalconBlitzSwordHandler::onAttack);
    }

    /** 保留调用点。 */
    public static void resetShooter(UUID shooterId) {
    }

    private static InteractionResult onAttack(Player attacker, Level level, InteractionHand hand,
                                              Entity entity, EntityHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.PASS;
        }
        if (!(attacker instanceof ServerPlayer shooter) || !(entity instanceof ServerPlayer target)) {
            return InteractionResult.PASS;
        }
        if (!ArFalconBlitzRoleData.isSkillActive(shooter)) {
            return InteractionResult.PASS;
        }
        ItemStack stack = attacker.getItemInHand(hand);
        if (!ArFalconBlitzRoleData.isBlitzCoreSword(stack)) {
            return InteractionResult.PASS;
        }
        if (!PlayerParticipation.isActive(shooter) || !PlayerParticipation.isActive(target)) {
            return InteractionResult.PASS;
        }
        if (WeaponUseRestrictions.isBlocked(shooter)) {
            return InteractionResult.FAIL;
        }

        WeaponHealthTracker.applyHit(shooter, target, GameConstants.DeathReasons.KNIFE, HIT_DAMAGE);
        playHitFeedback(shooter, target);
        return InteractionResult.SUCCESS;
    }

    /**
     * 受击红屏/音效/粒子；临时满击退抗性 + 恢复速度，确保目标不会被击退。
     */
    private static void playHitFeedback(ServerPlayer attacker, ServerPlayer target) {
        if (!PlayerParticipation.isActive(target)) {
            return;
        }
        Vec3 before = target.getDeltaMovement();
        AttributeInstance attr = target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (attr != null && !attr.hasModifier(HIT_NO_KNOCKBACK.id())) {
            attr.addTransientModifier(HIT_NO_KNOCKBACK);
        }
        try {
            target.invulnerableTime = 0;
            target.hurt(target.damageSources().playerAttack(attacker), 1.0F);
        } finally {
            if (attr != null) {
                attr.removeModifier(HIT_NO_KNOCKBACK.id());
            }
            target.setDeltaMovement(before);
            target.hurtMarked = true;
        }
        if (attacker.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            serverLevel.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                    target.getX(), target.getY(0.5), target.getZ(),
                    6, 0.25, 0.35, 0.25, 0.15);
        }
    }
}
