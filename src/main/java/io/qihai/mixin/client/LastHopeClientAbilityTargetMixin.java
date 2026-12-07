package io.qihai.mixin.client;

import io.qihai.client.LastHopeSkillImmunityClient;
import net.minecraft.client.Minecraft;
import org.agmas.noellesroles.client.ClientAbilityHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/**
 * 准星指向技能：客户端 findTarget 不返回「最后的希望」。
 */
@Mixin(value = ClientAbilityHandler.class, remap = false)
public abstract class LastHopeClientAbilityTargetMixin {

    @Inject(method = "findTarget", at = @At("RETURN"), cancellable = true, remap = false)
    private static void qihai$skipLastHope(Minecraft client, CallbackInfoReturnable<UUID> cir) {
        UUID target = cir.getReturnValue();
        if (target != null && LastHopeSkillImmunityClient.isAliveLastHopeUuid(target)) {
            cir.setReturnValue(null);
        }
    }
}
