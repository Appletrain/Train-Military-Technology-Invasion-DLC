package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import io.wifi.starrailexpress.api.RoleSkill;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/**
 * 准星 / 统一技能入口：目标为「最后的希望」时整次 beginUse 失败（含头像点选转发到 RoleSkill 的情况）。
 */
@Mixin(value = RoleSkill.class, remap = false)
public abstract class LastHopeRoleSkillTargetMixin {

    @Inject(
            method = "beginUse(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;ILio/wifi/starrailexpress/api/RoleSkill$Phase;ZZ)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void qihai$blockLastHopeTarget(
            ServerPlayer player,
            UUID target,
            int requestedSlot,
            RoleSkill.Phase phase,
            boolean shifted,
            boolean possessed,
            CallbackInfoReturnable<Boolean> cir) {
        if (LastHopeSkillImmunityHandler.shouldBlockSkillTarget(player, target)) {
            cir.setReturnValue(false);
        }
    }
}
