package io.qihai.mixin;

import io.qihai.content.item.MechanicalRifleSprint;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 机械步枪开火期间拦截开始奔跑。已经在跑时由开火逻辑调用 {@link net.minecraft.world.entity.Entity#setSprinting(boolean)} 停下。
 */
@Mixin(LivingEntity.class)
public class MechanicalRifleSprintMixin {

    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void qihai$blockSprintWhileFiringRifle(boolean sprinting, CallbackInfo ci) {
        if (sprinting && MechanicalRifleSprint.blocksSprint((LivingEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
