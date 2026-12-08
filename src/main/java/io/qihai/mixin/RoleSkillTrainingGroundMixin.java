package io.qihai.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.qihai.content.item.TrainingGroundIsolation;
import io.wifi.starrailexpress.api.RoleSkill;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;

import java.util.UUID;

/**
 * 统一技能入口期间通过 {@code try / finally} 标记施法者，异常抛出时亦保证出栈清零，杜绝 ThreadLocal 污染。
 */
@Mixin(value = RoleSkill.class, remap = false)
public abstract class RoleSkillTrainingGroundMixin {

    @WrapMethod(
            method = "beginUse(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;ILio/wifi/starrailexpress/api/RoleSkill$Phase;ZZ)Z",
            remap = false)
    private static boolean qihai$wrapSkillActor(
            ServerPlayer player,
            UUID target,
            int requestedSlot,
            RoleSkill.Phase phase,
            boolean shifted,
            boolean possessed,
            Operation<Boolean> original) {
        TrainingGroundIsolation.pushActor(player);
        try {
            return original.call(player, target, requestedSlot, phase, shifted, possessed);
        } finally {
            TrainingGroundIsolation.popActor(player);
        }
    }
}

