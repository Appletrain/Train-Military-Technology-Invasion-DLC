package io.qihai.content.item;

import io.qihai.content.combat.WeaponUseRestrictions;
import io.qihai.network.SemiAutoPistolShootPayload;
import io.qihai.register.QihaiItems;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import io.wifi.starrailexpress.content.item.RevolverItem;
import io.wifi.starrailexpress.content.item.api.SREItemProperties.HeldLikeRevolver;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.agmas.noellesroles.content.entity.CanyuesaHorseEntity;
import org.agmas.noellesroles.content.entity.MorphlingKnifeDummyEntity;
import org.agmas.noellesroles.content.entity.PigeonEntity;
import org.agmas.noellesroles.content.entity.PuppeteerBodyEntity;
import org.agmas.noellesroles.content.entity.RainbowHorseEntity;
import org.agmas.noellesroles.content.entity.SuperPigHorseEntity;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * 半自动手枪 — 外观德林加；射击音效/弹道同左轮（音量为左轮的 1/3）。
 * 射程与弹道 30 格；可射 7 次；射击间隔 0.2 秒；换弹 5 秒（切换物品中断）。
 * 命中按分区扣武器血条：头 25、身 15、四肢 10。
 * <p>
 * QH2 型（{@link QihaiItems#SEMI_AUTO_PISTOL_MK2}）：无射击间隔，但不可长按连发，须松开右键再按。
 * QH3 型（{@link QihaiItems#SEMI_AUTO_PISTOL_MK3}）：射击数据与半自动手枪相同，但不直接换弹；
 * 按 R 用背包中的手枪弹夹更换，耗时 2 秒。
 */
public class SemiAutoPistolItem extends Item implements HeldLikeRevolver {

    public static final int MAX_SHOTS = 7;
    /** 0.2 秒 = 4 tick（普通半自动手枪；QH2 不适用） */
    public static final int SHOT_COOLDOWN_TICKS = 4;
    public static final float SHOOT_RANGE = 30f;

    /** 客户端：QH2 本段右键按住期间是否已开过一枪。 */
    private static boolean qh2FiredThisPress;

    public SemiAutoPistolItem(Properties properties) {
        super(properties.stacksTo(1).durability(MAX_SHOTS));
    }

    /** 半自动手枪 / QH2 / QH3 共用判定。 */
    public static boolean isSemiAutoPistol(ItemStack stack) {
        return stack.is(QihaiItems.SEMI_AUTO_PISTOL)
                || stack.is(QihaiItems.SEMI_AUTO_PISTOL_MK2)
                || stack.is(QihaiItems.SEMI_AUTO_PISTOL_MK3);
    }

    public static boolean isQh2(ItemStack stack) {
        return stack.is(QihaiItems.SEMI_AUTO_PISTOL_MK2);
    }

    public static boolean isQh3(ItemStack stack) {
        return stack.is(QihaiItems.SEMI_AUTO_PISTOL_MK3);
    }

    /** 客户端：右键松开时重置 QH2 连发封锁。 */
    public static void clientTickUseHeld(boolean useHeld) {
        if (!useHeld) {
            qh2FiredThisPress = false;
        }
    }

    public static int getShotsRemaining(ItemStack stack) {
        if (!isSemiAutoPistol(stack)) {
            return 0;
        }
        return Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
    }

    public static boolean canShoot(ItemStack stack, Player player) {
        if (!isSemiAutoPistol(stack)) {
            return false;
        }
        if (WeaponUseRestrictions.isBlocked(player)) {
            return false;
        }
        if (!isQh2(stack) && player.getCooldowns().isOnCooldown(stack.getItem())) {
            return false;
        }
        return player.isCreative() || getShotsRemaining(stack) > 0;
    }

    /** 与左轮相同可命中实体过滤，射程 {@link #SHOOT_RANGE}。玩家改用分区碰撞箱。 */
    public static HitResult getGunTarget(Player user) {
        HitResult vanilla = ProjectileUtil.getHitResultOnViewVector(user, entity -> {
            if (entity instanceof Player player) {
                return GameUtils.isPlayerAliveAndSurvivalIgnoreShitSplit(player);
            }
            return entity instanceof PuppeteerBodyEntity
                    || entity instanceof PigeonEntity
                    || entity instanceof MorphlingKnifeDummyEntity
                    || entity instanceof RainbowHorseEntity
                    || entity instanceof CanyuesaHorseEntity
                    || entity instanceof SuperPigHorseEntity;
        }, SHOOT_RANGE);
        return io.qihai.content.combat.WeaponHitbox.refine(user, vanilla, SHOOT_RANGE);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(@NotNull Level world, @NotNull Player user,
                                                  @NotNull InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        boolean qh2 = isQh2(stack);
        if (!canShoot(stack, user)) {
            if (!user.isCreative() && getShotsRemaining(stack) <= 0
                    && (qh2 || !user.getCooldowns().isOnCooldown(stack.getItem()))) {
                user.displayClientMessage(
                        Component.translatable("item.qihai.semi_auto_pistol.empty")
                                .withStyle(ChatFormatting.RED),
                        true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (world.isClientSide) {
            if (qh2) {
                if (qh2FiredThisPress) {
                    return InteractionResultHolder.fail(stack);
                }
                qh2FiredThisPress = true;
            }
            HitResult collision = getGunTarget(user);
            int targetId = -1;
            float hitX = Float.NaN;
            float hitY = Float.NaN;
            float hitZ = Float.NaN;
            float hitHeightRatio = -1f;
            if (collision instanceof EntityHitResult entityHit) {
                targetId = entityHit.getEntity().getId();
                var loc = entityHit.getLocation();
                hitX = (float) loc.x;
                hitY = (float) loc.y;
                hitZ = (float) loc.z;
                hitHeightRatio = io.qihai.content.combat.WeaponHitZone.heightRatio(
                        entityHit.getEntity(), loc);
                CrosshairaddonsCompat.arrowHit();
            }
            QihaiClientHooks.sendToServer(new SemiAutoPistolShootPayload(
                    targetId, hitX, hitY, hitZ, hitHeightRatio));
            user.setXRot(user.getXRot() - 1);
            RevolverItem.spawnHandParticle();
            if (!qh2) {
                user.getCooldowns().addCooldown(this, SHOT_COOLDOWN_TICKS);
            }
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(this.getDescriptionId());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents,
                                TooltipFlag tooltipFlag) {
        int remaining = getShotsRemaining(stack);
        tooltipComponents.add(Component.translatable("item.qihai.semi_auto_pistol.ammo_left", remaining)
                .withStyle(remaining > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
        if (isQh3(stack)) {
            tooltipComponents.add(Component.translatable("item.qihai.semi_auto_pistol_mk3.magazine_hint")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getShotsRemaining(stack) < MAX_SHOTS;
    }
}
