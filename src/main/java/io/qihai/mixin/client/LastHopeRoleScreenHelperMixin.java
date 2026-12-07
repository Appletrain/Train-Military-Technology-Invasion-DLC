package io.qihai.mixin.client;

import io.qihai.client.LastHopeSkillImmunityClient;
import org.agmas.noellesroles.client.RoleScreenHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

/**
 * 背包头像分页：写入分页前剔除「最后的希望」。
 */
@Mixin(value = RoleScreenHelper.class, remap = false)
public abstract class LastHopeRoleScreenHelperMixin {

    @ModifyVariable(
            method = "onInit",
            at = @At(value = "STORE", ordinal = 0),
            remap = false)
    private List<?> qihai$filterLastHopeEntries(List<?> entries) {
        if (entries == null || entries.isEmpty()) {
            return entries;
        }
        List<Object> copy = new ArrayList<>(entries);
        LastHopeSkillImmunityClient.removeLastHopeEntries(copy);
        return copy;
    }
}
