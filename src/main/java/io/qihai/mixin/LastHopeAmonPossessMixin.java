package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/**
 * 控制类：阿蒙不可附身存活的「最后的希望」。
 */
@Mixin(
        targets = "org.agmas.noellesroles.game.roles.neutral.amon.AmonPlayerComponent",
        remap = false)
public abstract class LastHopeAmonPossessMixin {

    @Inject(method = "setPossessTarget", at = @At("HEAD"), cancellable = true, remap = false)
    private void qihai$blockLastHope(UUID targetUuid, CallbackInfoReturnable<Boolean> cir) {
        Player self = ((io.wifi.starrailexpress.api.RoleComponent) this).getPlayer();
        if (LastHopeSkillImmunityHandler.isAliveLastHope(self, targetUuid)) {
            cir.setReturnValue(false);
        }
    }
}
