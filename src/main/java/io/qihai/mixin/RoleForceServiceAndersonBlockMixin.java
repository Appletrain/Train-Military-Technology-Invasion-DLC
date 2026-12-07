package io.qihai.mixin;

import com.habitrain.core.api.role.v2.RoleKey;
import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 禁止角色自选卡 / 抽奖精确强制（{@code RoleForceApi.queueExact}）选择
 * 安德森员工、「最后的希望」。
 * <p>
 * Habitrain 未提供强制队列拦截 API；{@code /forceRole} 仍走
 * {@code Harpymodloader.addToForcedRoles}，不受此限制。
 */
@Mixin(targets = "com.habitrain.core.role.force.RoleForceServiceImpl", remap = false)
public class RoleForceServiceAndersonBlockMixin {

    @Inject(method = "queueExact", at = @At("HEAD"), cancellable = true, remap = false)
    private void qihai$blockAndersonEmployeeCard(ServerPlayer player, RoleKey role,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (role == null || role.location() == null) {
            return;
        }
        if (QihaiRoles.ANDERSON_EMPLOYEE_ID.equals(role.location())) {
            QihaiMod.LOGGER.info("Blocked RoleForceApi.queueExact for anderson_employee (player={})",
                    player == null ? "?" : player.getGameProfile().getName());
            cir.setReturnValue(false);
            return;
        }
        // 选择类：不可选择「最后的希望」身份
        if (QihaiRoles.LAST_HOPE_ID.equals(role.location())) {
            QihaiMod.LOGGER.info("Blocked RoleForceApi.queueExact for last_hope (player={})",
                    player == null ? "?" : player.getGameProfile().getName());
            cir.setReturnValue(false);
        }
    }
}
