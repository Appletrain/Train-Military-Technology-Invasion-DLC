package io.qihai.mixin;

import io.qihai.role.AndersonSpectatorIdentityRestrict;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.component.DeathPenaltyComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 员工/潜伏机器人在场且未召唤猎鹰时，无限旁观惩罚与阴谋家一样不会被 {@link DeathPenaltyComponent#check()} 清掉。
 * <p>
 * 不用 {@code @Redirect} 改写 {@code isRole}：会与 habitrain_core 的
 * {@code LustDeathPenaltyMixin} 冲突，导致注入失败并拖垮 CCA 初始化。
 * 改为在阴谋家存活检测前直接取消 {@code check()}，效果等价且可共存。
 */
@Mixin(value = DeathPenaltyComponent.class, remap = false)
public class DeathPenaltyAndersonSustainMixin {

    @Shadow
    @Final
    private Player player;

    @Inject(
            method = "check",
            at = @At(
                    value = "INVOKE",
                    target = "Lio/wifi/starrailexpress/cca/SREGameWorldComponent;isRole(Lnet/minecraft/world/entity/player/Player;Lio/wifi/starrailexpress/api/SRERole;)Z",
                    remap = false
            ),
            cancellable = true
    )
    private void qihai$sustainWhenAndersonPresent(CallbackInfo ci) {
        if (AndersonSpectatorIdentityRestrict.shouldSustainPenalty(this.player.level())) {
            ci.cancel();
        }
    }
}
