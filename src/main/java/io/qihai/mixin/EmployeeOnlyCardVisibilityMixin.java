package io.qihai.mixin;

import io.qihai.content.item.EmployeeCardItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 员工专属掉落工卡：对非安德森员工强制隐身（含旁观者）。
 */
@Mixin(Entity.class)
public class EmployeeOnlyCardVisibilityMixin {

    @Inject(method = "isInvisibleTo", at = @At("HEAD"), cancellable = true)
    private void qihai$hideEmployeeOnlyCard(Player viewer, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof ItemEntity item)
                || !EmployeeCardItem.isEmployeeOnlyDrop(item.getItem())) {
            return;
        }
        cir.setReturnValue(!EmployeeCardItem.canPerceiveEmployeeOnlyDrop(viewer));
    }
}
