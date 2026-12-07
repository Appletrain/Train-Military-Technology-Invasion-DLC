package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import io.wifi.starrailexpress.api.RoleComponent;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(
        targets = "org.agmas.noellesroles.game.roles.neutral.voice_changer.VoiceChangerPlayerComponent",
        remap = false)
public abstract class LastHopeVoiceChangerTargetMixin {
    @Inject(method = "markTarget(Ljava/util/UUID;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void qihai$block(UUID crosshairTarget, CallbackInfoReturnable<Boolean> cir) {
        Player self = ((RoleComponent) this).getPlayer();
        if (LastHopeSkillImmunityHandler.shouldBlockSkillTarget(self, crosshairTarget)) {
            cir.setReturnValue(false);
        }
    }
}
