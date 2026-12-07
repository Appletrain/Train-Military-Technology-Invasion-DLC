package io.qihai.mixin;

import io.qihai.content.item.TrainingGroundIsolation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * 训练场激活且有施法者时，{@code players()} 只返回同侧玩家，阻断跨界 AoE。
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelTrainingGroundPlayersMixin {

    @Inject(method = "players", at = @At("RETURN"), cancellable = true)
    private void qihai$filterPlayers(CallbackInfoReturnable<List<ServerPlayer>> cir) {
        if (!TrainingGroundIsolation.shouldFilterTargets()) {
            return;
        }
        List<ServerPlayer> original = cir.getReturnValue();
        if (original == null || original.isEmpty()) {
            return;
        }
        List<ServerPlayer> filtered = new ArrayList<>(original.size());
        boolean changed = false;
        for (ServerPlayer player : original) {
            if (TrainingGroundIsolation.canCurrentActorAffect(player)) {
                filtered.add(player);
            } else {
                changed = true;
            }
        }
        if (changed) {
            cir.setReturnValue(filtered);
        }
    }
}
