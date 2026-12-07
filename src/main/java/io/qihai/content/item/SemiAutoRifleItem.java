package io.qihai.content.item;

import io.qihai.content.combat.WeaponUseRestrictions;
import io.qihai.network.SemiAutoRifleShootPayload;
import io.qihai.register.QihaiItems;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import io.wifi.starrailexpress.content.item.RevolverItem;
import io.wifi.starrailexpress.content.item.api.SREItemProperties.HeldLikeBat;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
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
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 射手步枪 — 外观沿用狙击枪模型：
 * 双手持枪；弹道同左轮；射程 100；射击音量左轮 1/15；弹容 15；间隔 2 秒；
 * 换弹 12 秒；分区伤害头 50 / 身 35 / 四肢 30。
 * 死射技能期间改为 1 发必杀，结束时弹药清除。
 * <p>
 * QH2 型（{@link QihaiItems#SEMI_AUTO_RIFLE_MK2}）：射击数据相同，不直接换弹；
 * 按 R 用背包中的射手步枪弹夹更换，耗时 2 秒。
 */
public class SemiAutoRifleItem extends Item implements HeldLikeBat {

    public static final int MAX_SHOTS = 15;
    /** 2 秒 = 40 tick */
    public static final int SHOT_COOLDOWN_TICKS = 40;
    public static final float SHOOT_RANGE = MechanicalRifleItem.SHOOT_RANGE;

    public SemiAutoRifleItem(Properties properties) {
        super(properties.stacksTo(1).durability(MAX_SHOTS));
    }

    /** 射手步枪 / QH2 型共用判定。 */
    public static boolean isSemiAutoRifle(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.is(QihaiItems.SEMI_AUTO_RIFLE) || stack.is(QihaiItems.SEMI_AUTO_RIFLE_MK2));
    }

    /** 射手步枪 QH2 型：按 R 花费 2 秒切换步枪弹夹。 */
    public static boolean isQh2(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(QihaiItems.SEMI_AUTO_RIFLE_MK2);
    }

    public static int getEffectiveMaxShots(@Nullable Player player) {
        return MAX_SHOTS;
    }

    public static int getShotCooldownTicks(@Nullable Player player) {
        return SHOT_COOLDOWN_TICKS;
    }

    public static int getShotsRemaining(ItemStack stack) {
        return getShotsRemaining(stack, null);
    }

    public static int getShotsRemaining(ItemStack stack, @Nullable Player player) {
        if (!isSemiAutoRifle(stack)) {
            return 0;
        }
        int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
        int effMax = getEffectiveMaxShots(player);
        if (player != null && remaining > effMax) {
            stack.setDamageValue(stack.getMaxDamage() - effMax);
            remaining = effMax;
        }
        return remaining;
    }

    public static boolean canShoot(ItemStack stack, Player player) {
        if (!isSemiAutoRifle(stack)) {
            return false;
        }
        if (WeaponUseRestrictions.isBlocked(player)) {
            return false;
        }
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return false;
        }
        return player.isCreative() || getShotsRemaining(stack, player) > 0;
    }

    public static float heightRatio(net.minecraft.world.entity.Entity entity, net.minecraft.world.phys.Vec3 hit) {
        return MechanicalRifleItem.heightRatio(entity, hit);
    }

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
        // 射击由左键客户端处理，右键不射击
        return InteractionResultHolder.pass(user.getItemInHand(hand));
    }

    /** 客户端：左键射击（可按住，受冷却限制，射速同机械步枪）。 */
    public static void tryShootFromKeybind(Player user) {
        ItemStack stack = user.getMainHandItem();
        if (!canShoot(stack, user) || user.isSpectator()) {
            if (!user.isCreative() && isSemiAutoRifle(stack)
                    && getShotsRemaining(stack, user) <= 0
                    && !user.getCooldowns().isOnCooldown(stack.getItem())) {
                user.displayClientMessage(
                        Component.translatable("item.qihai.semi_auto_rifle.empty")
                                .withStyle(ChatFormatting.RED),
                        true);
            }
            return;
        }
        if (!user.level().isClientSide) {
            return;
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
            hitHeightRatio = heightRatio(entityHit.getEntity(), loc);
            CrosshairaddonsCompat.arrowHit();
        }
        ClientPlayNetworking.send(new SemiAutoRifleShootPayload(
                targetId, hitX, hitY, hitZ, hitHeightRatio));
        user.setXRot(user.getXRot() - 1.5f);
        RevolverItem.spawnHandParticle();
        user.getCooldowns().addCooldown(stack.getItem(), getShotCooldownTicks(user));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents,
                                TooltipFlag tooltipFlag) {
        int remaining = getShotsRemaining(stack);
        tooltipComponents.add(Component.translatable("item.qihai.semi_auto_rifle.ammo_left", remaining)
                .withStyle(remaining > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
        if (isQh2(stack)) {
            tooltipComponents.add(Component.translatable("item.qihai.semi_auto_rifle_mk2.magazine_hint")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getShotsRemaining(stack) < MAX_SHOTS;
    }
}
