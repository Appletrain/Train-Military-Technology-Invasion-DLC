package io.qihai.mixin.client;

import io.qihai.content.item.MechanicalRifleItem;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 奔跑时行走摆臂会叠在持枪姿势上。机械步枪在奔跑中重新套用弩拉弦持枪姿势，保持当前瞄准持枪。
 */
@Mixin(HumanoidModel.class)
public class MechanicalRifleHoldPoseMixin {

    @Shadow
    protected ModelPart rightArm;
    @Shadow
    protected ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void qihai$keepRiflePoseWhileSprinting(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                                   float ageInTicks, float netHeadYaw, float headPitch,
                                                   CallbackInfo ci) {
        if (!(entity instanceof Player player) || !player.isSprinting()) {
            return;
        }
        if (!MechanicalRifleItem.isMechanicalRifle(player.getMainHandItem())) {
            return;
        }
        boolean rightHanded = player.getMainArm() == HumanoidArm.RIGHT;
        AnimationUtils.animateCrossbowCharge(this.rightArm, this.leftArm, player, rightHanded);
    }
}
