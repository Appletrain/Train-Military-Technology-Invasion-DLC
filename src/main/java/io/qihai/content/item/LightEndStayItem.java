package io.qihai.content.item;

import io.qihai.network.LightEndStayShootC2SPayload;
import io.qihai.register.QihaiItems;
import io.wifi.starrailexpress.content.item.DerringerItem;
import io.wifi.starrailexpress.index.SREDataComponentTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * 光末羁留 — 德林加外观；独立弹药 {@link SREDataComponentTypes#AMMO_COUNT}：
 * 上限 1；开火耗 1；服务端校验命中后装填 1（含护盾/防暴盾挡下，不超过上限）。无开火范围缓慢。
 */
public class LightEndStayItem extends DerringerItem {

    public static final int MAX_AMMO = 1;
    /** 0.5 秒最小射击间隔，防止击杀自动回弹瞬间同帧二次误触。 */
    public static final int SHOT_COOLDOWN_TICKS = 10;

    public LightEndStayItem(Properties settings) {
        super(settings);
    }

    /**
     * 发放/创造栏用：满弹物品栈。
     * <p>
     * 不预写 {@code AMMO_COUNT}：缺失时 {@link #getAmmo} 默认视为满弹，
     * 避免创造栏 {@code set_creative_mode_slot} 因多余组件解码失败而断连。
     */
    public static ItemStack createLoadedStack() {
        if (QihaiItems.LIGHT_END_STAY == null) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(QihaiItems.LIGHT_END_STAY);
    }

    public static void registerEvents() {
        // 命中装填见 {@link io.qihai.network.LightEndStayShootC2SPayload}
    }

    public static int getAmmo(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        return Mth.clamp(stack.getOrDefault(SREDataComponentTypes.AMMO_COUNT, MAX_AMMO), 0, MAX_AMMO);
    }

    public static void setAmmo(ItemStack stack, int ammo) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        stack.set(SREDataComponentTypes.AMMO_COUNT, Mth.clamp(ammo, 0, MAX_AMMO));
    }

    public static boolean hasAmmo(ItemStack stack) {
        return getAmmo(stack) > 0;
    }

    /** 消耗 1 发；无弹返回 false。 */
    public static boolean consumeAmmo(ItemStack stack) {
        int ammo = getAmmo(stack);
        if (ammo <= 0) {
            return false;
        }
        setAmmo(stack, ammo - 1);
        return true;
    }

    /** 命中后：每把光末羁留 +1 发，不超过 {@link #MAX_AMMO}。 */
    public static boolean loadOneBullet(Player player) {
        if (player == null || QihaiItems.LIGHT_END_STAY == null) {
            return false;
        }
        boolean any = false;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.is(QihaiItems.LIGHT_END_STAY)) {
                continue;
            }
            int before = getAmmo(stack);
            if (before >= MAX_AMMO) {
                continue;
            }
            setAmmo(stack, before + 1);
            inv.setItem(i, stack);
            any = true;
        }
        if (any && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.containerMenu.broadcastChanges();
        }
        return any;
    }

    /** 仅当光末羁留当前为 0 发时装填 1 发（上限仍为 {@link #MAX_AMMO}）。 */
    public static boolean reloadIfEmpty(Player player) {
        if (player == null || QihaiItems.LIGHT_END_STAY == null) {
            return false;
        }
        boolean any = false;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.is(QihaiItems.LIGHT_END_STAY)) {
                continue;
            }
            if (getAmmo(stack) != 0) {
                continue;
            }
            setAmmo(stack, 1);
            inv.setItem(i, stack);
            any = true;
        }
        if (any && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.containerMenu.broadcastChanges();
        }
        return any;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(@NotNull Level world, @NotNull Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (io.qihai.content.combat.WeaponUseRestrictions.isBlocked(user)
                || user.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        boolean canFire = hasAmmo(stack);
        if (world.isClientSide) {
            var role = io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(world).getRole(user);
            if (role != null && !role.onUseGun(user)) {
                return InteractionResultHolder.fail(stack);
            }
            HitResult collision = getGunTarget(user);
            int targetId = -1;
            if (collision instanceof EntityHitResult entityHit) {
                Entity target = entityHit.getEntity();
                if (target != null) {
                    targetId = target.getId();
                }
            }
            QihaiClientHooks.sendToServer(new LightEndStayShootC2SPayload(targetId));
            if (canFire) {
                user.setXRot(user.getXRot() - 20);
                DerringerItem.spawnHandParticle();
                user.getCooldowns().addCooldown(this, SHOT_COOLDOWN_TICKS);
            }
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
            TooltipFlag type) {
        int ammo = getAmmo(stack);
        if (ammo <= 0) {
            tooltip.add(Component.translatable("tip.qihai.light_end_stay.empty"));
        } else {
            tooltip.add(Component.translatable("tip.qihai.light_end_stay.ammo", ammo, MAX_AMMO));
        }
        // 不再使用 USED，父类德林加“已打空”提示不会出现
        super.appendHoverText(stack, context, tooltip, type);
    }

    @Override
    public String getItemSkinType() {
        // 外观由 model parent 决定；类型用 revolver（皮肤表有此项），避免 null 导致模型包装异常
        return "revolver";
    }

    @Override
    public void inventoryTick(ItemStack itemStack, Level level, Entity entity, int slot, boolean selected) {
        // 不写入 SKIN，避免创造栏取出时多组件触发解码失败
    }
}
