package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.AbilityHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** 选择类技能：AbilityHandler 带目标入口不可选「最后的希望」。 */
@Mixin(value = AbilityHandler.class, remap = false)
public abstract class LastHopeAbilityTargetMixin {

    @Inject(
            method = "handlerWithTarget(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;Z)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void qihai$blockLastHopeTarget(
            ServerPlayer player, UUID targetUUID, boolean possessed, CallbackInfo ci) {
        if (LastHopeSkillImmunityHandler.shouldBlockSkillTarget(player, targetUUID)) {
            ci.cancel();
        }
    }
}
