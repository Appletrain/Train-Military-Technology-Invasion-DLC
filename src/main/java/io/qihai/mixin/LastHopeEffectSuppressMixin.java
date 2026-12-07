package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeEffectSuppressHandler;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 救赎时刻：拦截对非「最后的希望」施加速度 / 海豚恩惠（含装备 inventoryTick 持续给予）。
 */
@Mixin(LivingEntity.class)
public abstract class LastHopeEffectSuppressMixin {

    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true)
    private void qihai$blockSpeedAndDolphinDuringRedemption(
            MobEffectInstance instance, @Nullable Entity source, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (LastHopeEffectSuppressHandler.shouldBlockAdd(self, instance)) {
            cir.setReturnValue(false);
        }
    }
}
