package io.qihai.mixin.client;

import io.qihai.QihaiFeatureFlags;
import io.wifi.starrailexpress.api.SRERole;
import org.agmas.noellesroles.client.screen.RoleIntroduceScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 介绍页：暂时隐藏「全球超自然联盟：特工」「11商人」。
 * <p>
 * Habitrain 在 {@code refreshFilter()V} HEAD 重载列表（priority 默认 1000）；
 * 本 mixin priority 更低，在其后过滤。
 */
@Mixin(value = RoleIntroduceScreen.class, priority = 500, remap = false)
public abstract class HideUnfinishedRolesIntroMixin {

    @Shadow
    @Final
    private List<SRERole> availableRoles;

    @Inject(method = "refreshFilter()V", at = @At("HEAD"), remap = false)
    private void qihai$hideUnfinishedRoles(CallbackInfo ci) {
        availableRoles.removeIf(role -> role != null
                && QihaiFeatureFlags.shouldHideUnfinishedRoleFromPlayers(role.identifier()));
    }
}
