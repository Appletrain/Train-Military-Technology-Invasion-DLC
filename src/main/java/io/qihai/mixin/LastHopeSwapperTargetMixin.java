package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import io.wifi.starrailexpress.api.RoleComponent;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(
        targets = "org.agmas.noellesroles.game.roles.killer.swapper.SwapperPlayerComponent",
        remap = false)
public abstract class LastHopeSwapperTargetMixin {
    @Inject(method = "startSwap", at = @At("HEAD"), cancellable = true, remap = false)
    private void qihai$block(UUID t1, UUID t2, CallbackInfo ci) {
        Player self = ((RoleComponent) this).getPlayer();
        if (LastHopeSkillImmunityHandler.shouldBlockSkillTarget(self, t1)
                || LastHopeSkillImmunityHandler.shouldBlockSkillTarget(self, t2)) {
            ci.cancel();
        }
    }
}
