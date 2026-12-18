package io.qihai.mixin;

import com.habitrain.core.api.role.v2.RoleChangeCause;
import com.habitrain.core.api.role.v2.RoleChangeOptions;
import com.habitrain.core.api.role.v2.RoleChangeResult;
import com.habitrain.core.api.role.v2.RoleKey;
import com.habitrain.core.role.change.RoleChangeServiceImpl;
import io.qihai.role.lasthope.LastHopeRoleChangeGuard;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 「最后的希望」存活时拦截 Habitrain {@code RoleChangeApi} 的局中改身份入口。
 */
@Mixin(value = RoleChangeServiceImpl.class, remap = false)
public abstract class LastHopeRoleChangeApiLockMixin {

    @Inject(
            method = "transform(Lnet/minecraft/server/level/ServerPlayer;Lcom/habitrain/core/api/role/v2/RoleKey;Lcom/habitrain/core/api/role/v2/RoleChangeCause;Lcom/habitrain/core/api/role/v2/RoleChangeOptions;)Lcom/habitrain/core/api/role/v2/RoleChangeResult;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private void qihai$blockAliveLastHopeTransform(
            ServerPlayer player,
            RoleKey role,
            RoleChangeCause cause,
            RoleChangeOptions options,
            CallbackInfoReturnable<RoleChangeResult> cir) {
        if (LastHopeRoleChangeGuard.shouldBlock(player, role == null ? null : role.location())) {
            cir.setReturnValue(RoleChangeResult.failure(
                    "last hope identity locked while alive",
                    cause == null ? RoleChangeCause.CONVERSION : cause,
                    "SAFETY_CHECK"));
        }
    }

    @Inject(
            method = "assign(Lnet/minecraft/server/level/ServerPlayer;Lcom/habitrain/core/api/role/v2/RoleKey;Lcom/habitrain/core/api/role/v2/RoleChangeOptions;)Lcom/habitrain/core/api/role/v2/RoleChangeResult;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private void qihai$blockAliveLastHopeAssign(
            ServerPlayer player,
            RoleKey role,
            RoleChangeOptions options,
            CallbackInfoReturnable<RoleChangeResult> cir) {
        if (LastHopeRoleChangeGuard.shouldBlock(player, role == null ? null : role.location())) {
            cir.setReturnValue(RoleChangeResult.failure(
                    "last hope identity locked while alive",
                    RoleChangeCause.ASSIGN,
                    "SAFETY_CHECK"));
        }
    }

    @Inject(
            method = "remove(Lnet/minecraft/server/level/ServerPlayer;Lcom/habitrain/core/api/role/v2/RoleChangeCause;)Lcom/habitrain/core/api/role/v2/RoleChangeResult;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private void qihai$blockAliveLastHopeRemove(
            ServerPlayer player,
            RoleChangeCause cause,
            CallbackInfoReturnable<RoleChangeResult> cir) {
        if (LastHopeRoleChangeGuard.shouldBlockRemove(player)) {
            cir.setReturnValue(RoleChangeResult.failure(
                    "last hope identity locked while alive",
                    cause == null ? RoleChangeCause.REMOVE : cause,
                    "SAFETY_CHECK"));
        }
    }
}
