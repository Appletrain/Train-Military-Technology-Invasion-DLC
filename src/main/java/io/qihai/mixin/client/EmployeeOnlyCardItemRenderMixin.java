package io.qihai.mixin.client;

import io.qihai.content.item.EmployeeCardItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 客户端不渲染员工专属掉落工卡（ItemEntityRenderer 未必走 isInvisibleTo）。
 */
@Mixin(EntityRenderer.class)
public class EmployeeOnlyCardItemRenderMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void qihai$hideEmployeeOnlyCard(Entity entity, Frustum frustum, double x, double y, double z,
            CallbackInfoReturnable<Boolean> cir) {
        if (!(entity instanceof ItemEntity item)
                || !EmployeeCardItem.isEmployeeOnlyDrop(item.getItem())) {
            return;
        }
        Player self = Minecraft.getInstance().player;
        if (self == null || !EmployeeCardItem.canPerceiveEmployeeOnlyDrop(self)) {
            cir.setReturnValue(false);
        }
    }
}
