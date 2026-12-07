package io.qihai.content.item;

import io.qihai.client.MechanicalRifleKeybinds;
import io.qihai.content.combat.WeaponUseRestrictions;
import io.qihai.network.MechanicalRifleShootPayload;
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
 * 机械步枪 / 机械步枪 QH2 型 — 双手持枪（HeldLikeBat）；弹道同左轮；射程 100 格；射击音量为左轮 1/15。
 * 弹夹 25 发；射击间隔 0.1 秒；
 * 普通机械步枪：换弹 12 秒（须手持，切换物品栏重置换弹）；
 * QH2 型：按 R 花费 2 秒切换背包中的弹夹（优先弹药更多的）。
 * 命中按分区扣武器血条：头 35、身 25、四肢 15。
 */
public class MechanicalRifleItem extends Item implements HeldLikeBat {

    public static final int MAX_SHOTS = 25;
    /** 0.1 秒 = 2 tick */
    public static final int SHOT_COOLDOWN_TICKS = 2;
    public static final float SHOOT_RANGE = 100f;

    public MechanicalRifleItem(Properties properties) {
        super(properties.stacksTo(1).durability(MAX_SHOTS));
    }

    /** 机械步枪 / QH2 型共用判定。 */
    public static boolean isMechanicalRifle(ItemStack stack) {
        return stack.is(QihaiItems.MECHANICAL_RIFLE) || stack.is(QihaiItems.MECHANICAL_RIFLE_MK2);
    }

    /** 机械步枪 QH2 型：按 R 花费 2 秒切换背包弹夹。 */
    public static boolean isQh2(ItemStack stack) {
        return stack.is(QihaiItems.MECHANICAL_RIFLE_MK2);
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
        if (!isMechanicalRifle(stack)) {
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
        if (!isMechanicalRifle(stack)) {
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

    /** 命中点在实体碰撞箱内的高度比例 {@code [0,1]}。 */
    public static float heightRatio(net.minecraft.world.entity.Entity entity, net.minecraft.world.phys.Vec3 hit) {
        return io.qihai.content.combat.WeaponHitZone.heightRatio(entity, hit);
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
        if (!canShoot(stack, user)) {
            if (!user.isCreative() && getShotsRemaining(stack, user) <= 0
                    && !user.getCooldowns().isOnCooldown(stack.getItem())) {
                user.displayClientMessage(
                        Component.translatable("item.qihai.mechanical_rifle.empty")
                                .withStyle(ChatFormatting.RED),
                        true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (world.isClientSide) {
            MechanicalRifleKeybinds.forceStopSprint(user);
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
            ClientPlayNetworking.send(new MechanicalRifleShootPayload(
                    targetId, hitX, hitY, hitZ, hitHeightRatio));
            user.setXRot(user.getXRot() - 1.5f);
            RevolverItem.spawnHandParticle();
            user.getCooldowns().addCooldown(this, getShotCooldownTicks(user));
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
        tooltipComponents.add(Component.translatable("item.qihai.mechanical_rifle.ammo_left", remaining)
                .withStyle(remaining > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getShotsRemaining(stack) < MAX_SHOTS;
    }
}
