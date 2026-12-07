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
        targets = "org.agmas.noellesroles.game.roles.killer.manipulator.ManipulatorPlayerComponent",
        remap = false)
public abstract class LastHopeManipulatorTargetMixin {
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true, remap = false)
    private void qihai$block(UUID targetUuid, CallbackInfo ci) {
        Player self = ((RoleComponent) this).getPlayer();
        if (LastHopeSkillImmunityHandler.shouldBlockSkillTarget(self, targetUuid)) {
            ci.cancel();
        }
    }
}
