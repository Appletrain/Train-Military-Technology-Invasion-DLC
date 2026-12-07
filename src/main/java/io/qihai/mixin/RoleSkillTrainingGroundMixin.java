package io.qihai.mixin;

import io.qihai.content.item.TrainingGroundIsolation;
import io.wifi.starrailexpress.api.RoleSkill;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/**
 * 统一技能入口期间标记施法者，供训练场目标过滤。
 */
@Mixin(value = RoleSkill.class, remap = false)
public abstract class RoleSkillTrainingGroundMixin {

    @Inject(
            method = "beginUse(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;ILio/wifi/starrailexpress/api/RoleSkill$Phase;ZZ)Z",
            at = @At("HEAD"),
            remap = false)
    private static void qihai$pushSkillActor(
            ServerPlayer player,
            UUID target,
            int requestedSlot,
            RoleSkill.Phase phase,
            boolean shifted,
            boolean possessed,
            CallbackInfoReturnable<Boolean> cir) {
        TrainingGroundIsolation.pushActor(player);
    }

    @Inject(
            method = "beginUse(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;ILio/wifi/starrailexpress/api/RoleSkill$Phase;ZZ)Z",
            at = @At("RETURN"),
            remap = false)
    private static void qihai$popSkillActor(
            ServerPlayer player,
            UUID target,
            int requestedSlot,
            RoleSkill.Phase phase,
            boolean shifted,
            boolean possessed,
            CallbackInfoReturnable<Boolean> cir) {
        TrainingGroundIsolation.popActor(player);
    }
}
