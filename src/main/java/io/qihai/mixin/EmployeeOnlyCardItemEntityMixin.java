package io.qihai.mixin;

import io.qihai.content.item.EmployeeCardItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 警长改身份掉落的员工专属工卡：非安德森员工不可拾取；
 * 员工捡起时改为获得一级 / 已有则升一级（不直接把掉落物入包）。
 */
@Mixin(ItemEntity.class)
public abstract class EmployeeOnlyCardItemEntityMixin {

    @Shadow
    public abstract boolean hasPickUpDelay();

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void qihai$employeeOnlyPickup(Player player, CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (!EmployeeCardItem.isEmployeeOnlyDrop(self.getItem())) {
            return;
        }
        if (!EmployeeCardItem.canPerceiveEmployeeOnlyDrop(player)) {
            ci.cancel();
            return;
        }
        // 员工：发新卡 / 升级后移除实体，避免多一张工卡
        ci.cancel();
        if (player.level().isClientSide || this.hasPickUpDelay() || self.isRemoved()) {
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        EmployeeCardItem.grantOrUpgrade(serverPlayer);
        self.discard();
    }
}
