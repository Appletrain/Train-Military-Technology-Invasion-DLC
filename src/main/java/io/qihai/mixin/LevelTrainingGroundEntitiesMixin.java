package io.qihai.mixin;

import io.qihai.content.item.TrainingGroundIsolation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * 训练场激活且有施法者时，实体框选结果去掉跨界玩家。
 * <p>
 * 1.21 中 {@code getEntitiesOfClass} 是 {@link net.minecraft.world.level.EntityGetter}
 * 的 default 方法，不能注入 Level；改为拦截其实际调用的 {@code getEntities(EntityTypeTest,...)}。
 */
@Mixin(Level.class)
public abstract class LevelTrainingGroundEntitiesMixin {

    @Inject(
            method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
            at = @At("RETURN"),
            cancellable = true)
    private <T extends Entity> void qihai$filterGetEntities(
            EntityTypeTest<Entity, T> typeTest,
            AABB box,
            Predicate<? super T> predicate,
            CallbackInfoReturnable<List<T>> cir) {
        if (!TrainingGroundIsolation.shouldFilterTargets()) {
            return;
        }
        List<T> original = cir.getReturnValue();
        if (original == null || original.isEmpty()) {
            return;
        }
        List<T> filtered = new ArrayList<>(original.size());
        boolean changed = false;
        for (T entity : original) {
            if (entity instanceof Player && !TrainingGroundIsolation.canCurrentActorAffect(entity)) {
                changed = true;
                continue;
            }
            filtered.add(entity);
        }
        if (changed) {
            cir.setReturnValue(filtered);
        }
    }
}
