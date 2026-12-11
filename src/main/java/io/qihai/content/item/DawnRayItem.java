package io.qihai.content.item;

import io.qihai.network.DawnRayShootC2SPayload;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import io.wifi.starrailexpress.content.item.RevolverItem;
import io.wifi.starrailexpress.content.item.api.SREItemProperties.DropWhenDead;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;

/**
 * 一缕曙光 — 左轮外观；无冷却；开火后销毁；死亡不掉落。
 */
public class DawnRayItem extends RevolverItem implements DropWhenDead {

    public DawnRayItem(Properties settings) {
        super(settings);
    }

    @Override
    public ItemStack onDrop(ServerPlayer player, ItemStack stack) {
        // 死亡清除且不生成掉落物
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(@NotNull Level world, @NotNull Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (io.qihai.content.combat.WeaponUseRestrictions.isBlocked(user)) {
            return InteractionResultHolder.fail(stack);
        }
        if (world.isClientSide) {
            // 不用 SREClient：避免专用服务端加载本类时拉到 client-only 类导致后续物品注册中断
            var role = SREGameWorldComponent.KEY.get(world).getRole(user);
            if (role != null && !role.onUseGun(user)) {
                return InteractionResultHolder.fail(stack);
            }
            HitResult collision = getGunTarget(user);
            int targetId = -1;
            if (collision instanceof EntityHitResult entityHit) {
                Entity target = entityHit.getEntity();
                if (target != null) {
                    targetId = target.getId();
                    CrosshairaddonsCompat.arrowHit();
                }
            }
            QihaiClientHooks.sendToServer(new DawnRayShootC2SPayload(targetId));
            user.setXRot(user.getXRot() - 4);
            RevolverItem.spawnHandParticle();
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public String getItemSkinType() {
        return "revolver";
    }

    @Override
    public void inventoryTick(ItemStack itemStack, Level level, Entity entity, int slot, boolean selected) {
        // 不写入 SKIN，避免创造栏取出时多组件触发解码失败
    }
}
