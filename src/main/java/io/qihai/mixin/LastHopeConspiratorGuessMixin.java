package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import io.wifi.starrailexpress.api.RoleComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/**
 * 阴谋家猜测：不可选「最后的希望」为目标，也不可猜其为该身份。
 */
@Mixin(
        targets = "org.agmas.noellesroles.game.roles.killer.conspirator.ConspiratorPlayerComponent",
        remap = false)
public abstract class LastHopeConspiratorGuessMixin {

    @Inject(method = "makeGuess", at = @At("HEAD"), cancellable = true, remap = false)
    private void qihai$blockLastHope(UUID targetUuid, ResourceLocation roleId,
                                     CallbackInfoReturnable<Boolean> cir) {
        if (LastHopeSkillImmunityHandler.isLastHopeRoleId(roleId)) {
            cir.setReturnValue(false);
            return;
        }
        Player self = ((RoleComponent) this).getPlayer();
        if (LastHopeSkillImmunityHandler.isAliveLastHope(self, targetUuid)) {
            cir.setReturnValue(false);
        }
    }
}
