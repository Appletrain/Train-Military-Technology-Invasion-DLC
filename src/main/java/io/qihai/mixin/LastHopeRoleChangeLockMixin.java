package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeRoleChangeGuard;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.utils.RoleUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 「最后的希望」存活时拦截 {@link RoleUtils#changeRole}（含赌徒/麦克/木偶师等直接改身份路径）。
 */
@Mixin(value = RoleUtils.class, remap = false)
public abstract class LastHopeRoleChangeLockMixin {

    @Inject(
            method = "changeRole(Lnet/minecraft/world/entity/player/Player;Lio/wifi/starrailexpress/api/SRERole;ZZZZ)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void qihai$blockAliveLastHopeRoleChange(
            Player player,
            SRERole role,
            boolean record,
            boolean addStats,
            boolean clearOldItems,
            boolean noEventCall,
            CallbackInfo ci) {
        if (LastHopeRoleChangeGuard.shouldBlock(player, role)) {
            ci.cancel();
        }
    }
}
