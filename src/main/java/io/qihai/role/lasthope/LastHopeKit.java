package io.qihai.role.lasthope;

import io.qihai.register.QihaiItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * 「最后的希望」登场套装：标记并判定不可丢弃锁定。
 */
public final class LastHopeKit {

    /** 自定义 NBT：标记由本职业发放的套装（含鞘翅 / 烟花 / 金靴等原版物）。 */
    public static final String LOCK_TAG = "LastHopeKit";

    private LastHopeKit() {
    }

    public static ItemStack mark(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return stack;
        }
        CompoundTag tag = new CompoundTag();
        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        if (existing != null) {
            tag = existing.copyTag();
        }
        tag.putBoolean(LOCK_TAG, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static boolean isLocked(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (isHopeRoleItem(stack)) {
            return true;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(LOCK_TAG);
    }

    /** 本模组专属登场武器/道具（不论是否打标均视为锁定物）。 */
    public static boolean isHopeRoleItem(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return (QihaiItems.HOPE_BLADE != null && stack.is(QihaiItems.HOPE_BLADE))
                || (QihaiItems.HOPE_CROWBAR != null && stack.is(QihaiItems.HOPE_CROWBAR))
                || (QihaiItems.LIGHT_END_STAY != null && stack.is(QihaiItems.LIGHT_END_STAY))
                || (QihaiItems.DAWN_RAY != null && stack.is(QihaiItems.DAWN_RAY))
                || (QihaiItems.HOPE_JETPACK != null && stack.is(QihaiItems.HOPE_JETPACK));
    }
}
