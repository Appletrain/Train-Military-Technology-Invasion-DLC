package io.qihai.mixin.client;

import io.qihai.content.item.HopeBladeItem;
import io.wifi.starrailexpress.api.ChargeableItemRegistry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 希望之刃：不显示举刀蓄力条（屏蔽 Chargeable HUD）。
 */
@Mixin(value = ChargeableItemRegistry.class, remap = false)
public abstract class HopeBladeChargeSuppressMixin {

    @Inject(method = "isChargeable", at = @At("HEAD"), cancellable = true, remap = false)
    private static void qihai$noHopeBladeCharge(Item item, CallbackInfoReturnable<Boolean> cir) {
        if (item instanceof HopeBladeItem) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isChargeableStack", at = @At("HEAD"), cancellable = true, remap = false)
    private static void qihai$noHopeBladeChargeStack(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack != null && stack.getItem() instanceof HopeBladeItem) {
            cir.setReturnValue(false);
        }
    }
}
