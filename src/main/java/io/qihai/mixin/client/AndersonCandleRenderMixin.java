package io.qihai.mixin.client;

import io.qihai.client.AndersonLurkingDisguiseClient;
import io.qihai.register.QihaiRoles;
import io.qihai.role.AndersonActivationBeaconHandler;
import io.qihai.role.AndersonEmployeeCandleHandler;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 客户端兜底：
 * <ul>
 *   <li>出生点蜡烛：非安德森员工 / 非已激活潜伏机器人不渲染</li>
 *   <li>激活信标：非可激活潜伏机器人不渲染</li>
 * </ul>
 */
@Mixin(EntityRenderer.class)
public class AndersonCandleRenderMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void qihai$hideAndersonMarkers(Entity entity, Frustum frustum, double x, double y, double z,
            CallbackInfoReturnable<Boolean> cir) {
        if (AndersonActivationBeaconHandler.isBeaconMarker(entity)) {
            Player self = Minecraft.getInstance().player;
            if (self == null || !AndersonLurkingDisguiseClient.isLocalActivatable(self.getUUID())) {
                cir.setReturnValue(false);
            }
            return;
        }
        if (!AndersonEmployeeCandleHandler.isCandleMarker(entity)) {
            return;
        }
        Player self = Minecraft.getInstance().player;
        if (self == null || SREClient.gameComponent == null) {
            cir.setReturnValue(false);
            return;
        }
        if (SREClient.gameComponent.isRole(self, QihaiRoles.ANDERSON_EMPLOYEE)
                || SREClient.gameComponent.isRole(self, QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT)) {
            return;
        }
        cir.setReturnValue(false);
    }
}
