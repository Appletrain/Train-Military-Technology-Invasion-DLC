package io.qihai.mixin.client;

import io.qihai.client.LastHopeSkillImmunityClient;
import net.minecraft.client.Minecraft;
import org.agmas.noellesroles.client.PointerClientHandle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 镜头指针模式：若拾取实体为「最后的希望」，清空准星实体，避免技能取到目标。
 */
@Mixin(value = PointerClientHandle.class, remap = false)
public abstract class LastHopePointerTargetMixin {

    @Inject(method = "tick", at = @At("TAIL"), remap = false)
    private static void qihai$clearLastHopePick(Minecraft client, CallbackInfo ci) {
        if (client != null
                && LastHopeSkillImmunityClient.isAliveLastHopeEntity(client.crosshairPickEntity)) {
            client.crosshairPickEntity = null;
        }
    }
}
