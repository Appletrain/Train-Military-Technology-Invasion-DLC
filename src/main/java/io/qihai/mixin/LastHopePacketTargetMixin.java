package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import org.agmas.noellesroles.packet.CourierMailSendC2SPacket;
import org.agmas.noellesroles.packet.MercenaryContractSignC2SPacket;
import org.agmas.noellesroles.packet.RecorderC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 头像选择相关 C2S 包：目标为「最后的希望」时直接丢弃。
 */
public final class LastHopePacketTargetMixin {

    private LastHopePacketTargetMixin() {
    }

    @Mixin(value = CourierMailSendC2SPacket.class, remap = false)
    public abstract static class Courier {
        @Inject(method = "handle", at = @At("HEAD"), cancellable = true, remap = false)
        private static void qihai$block(CourierMailSendC2SPacket payload,
                                        ServerPlayNetworking.Context ctx, CallbackInfo ci) {
            if (LastHopeSkillImmunityHandler.shouldBlockSkillTarget(ctx.player(), payload.targetUuid())) {
                ci.cancel();
            }
        }
    }

    @Mixin(value = MercenaryContractSignC2SPacket.class, remap = false)
    public abstract static class Mercenary {
        @Inject(method = "handle", at = @At("HEAD"), cancellable = true, remap = false)
        private static void qihai$block(MercenaryContractSignC2SPacket payload,
                                        ServerPlayNetworking.Context ctx, CallbackInfo ci) {
            if (LastHopeSkillImmunityHandler.shouldBlockSkillTarget(ctx.player(), payload.targetUuid())) {
                ci.cancel();
            }
        }
    }

    @Mixin(value = RecorderC2SPacket.class, remap = false)
    public abstract static class Recorder {
        @Inject(method = "handle", at = @At("HEAD"), cancellable = true, remap = false)
        private static void qihai$block(RecorderC2SPacket payload,
                                        ServerPlayNetworking.Context ctx, CallbackInfo ci) {
            if (LastHopeSkillImmunityHandler.shouldBlockSkillTarget(ctx.player(), payload.targetUuid())) {
                ci.cancel();
            }
        }
    }
}
