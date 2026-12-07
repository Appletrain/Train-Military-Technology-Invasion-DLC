package io.qihai.content.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * 机械步枪开火时禁止奔跑。客户端是否正在开火由客户端入口注册，避免通用类引用客户端类型。
 */
public final class MechanicalRifleSprint {

    private static Predicate<Player> clientFiring = player -> false;

    private MechanicalRifleSprint() {
    }

    public static void setClientFiringCheck(Predicate<Player> check) {
        clientFiring = check == null ? player -> false : check;
    }

    /** 主手机械步枪且正在开火（客户端：按住使用键；服务端：射击冷却中）。 */
    public static boolean blocksSprint(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        ItemStack stack = player.getMainHandItem();
        if (!MechanicalRifleItem.isMechanicalRifle(stack)) {
            return false;
        }
        if (player.level().isClientSide()) {
            return clientFiring.test(player);
        }
        return player.getCooldowns().isOnCooldown(stack.getItem());
    }

    public static void stopSprint(Player player) {
        if (player.isSprinting()) {
            player.setSprinting(false);
        }
    }
}
