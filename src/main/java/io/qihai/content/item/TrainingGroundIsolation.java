package io.qihai.content.item;

import io.wifi.starrailexpress.event.AllowPlayerControlled;
import io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.AllowPlayerDevoured;
import io.wifi.starrailexpress.event.AllowPlayerMarked;
import io.wifi.starrailexpress.event.OnKillPlayerTriggered;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 训练场内外隔离：框内技能/物品/伤害不影响框外，反之亦然。
 * <p>
 * 伤害/击杀走事件拦截；技能 AoE 依赖 {@link #pushActor}/{@link #currentActor}
 * 配合 {@code ServerLevel.players}/{@code getEntities} mixin 按施法者过滤目标。
 */
public final class TrainingGroundIsolation {

    // Most player queries have no acting entity. Allocate only when entering an actor scope.
    private static final ThreadLocal<Deque<Entity>> ACTOR_STACK = new ThreadLocal<>();

    private TrainingGroundIsolation() {
    }

    public static void register() {
        OnKillPlayerTriggered.EVENT.register((victim, spawnBody, killer, deathReason, forceDeath) -> {
            if (killer != null && !TrainingGroundZone.canAffect(killer, victim)) {
                return TrueFalseResult.FALSE;
            }
            return TrueFalseResult.PASS;
        });
        AllowPlayerDeathWithKiller.EVENT.register((victim, killer, deathReason) ->
                TrainingGroundZone.canAffect(killer, victim));
        AllowPlayerControlled.EVENT.register(TrainingGroundZone::canAffect);
        AllowPlayerMarked.EVENT.register(TrainingGroundZone::canAffect);
        AllowPlayerDevoured.EVENT.register(TrainingGroundZone::canAffect);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(TrainingGroundIsolation::allowDamage);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!TrainingGroundZone.canAffect(player, entity)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }

    /** 技能/物品逻辑期间压入施法者，供实体查询过滤。 */
    public static void pushActor(@Nullable Entity actor) {
        if (actor == null) {
            return;
        }
        Deque<Entity> stack = ACTOR_STACK.get();
        if (stack == null) {
            stack = new ArrayDeque<>();
            ACTOR_STACK.set(stack);
        }
        stack.push(actor);
    }

    public static void popActor(@Nullable Entity actor) {
        Deque<Entity> stack = ACTOR_STACK.get();
        if (stack == null) return;
        if (actor == null || stack.peek() == actor) {
            stack.pop();
        } else {
            stack.removeFirstOccurrence(actor);
        }
        if (stack.isEmpty()) {
            ACTOR_STACK.remove();
        }
    }

    public static void clearCurrentThread() {
        ACTOR_STACK.remove();
    }

    @Nullable
    public static Entity currentActor() {
        Deque<Entity> stack = ACTOR_STACK.get();
        return stack == null ? null : stack.peek();
    }

    /** 当前是否应过滤跨训练场目标。 */
    public static boolean shouldFilterTargets() {
        Entity actor = currentActor();
        return actor != null && TrainingGroundZone.get(actor.level()) != null;
    }

    public static boolean canCurrentActorAffect(@Nullable Entity target) {
        Entity actor = currentActor();
        if (actor == null || target == null) {
            return true;
        }
        return TrainingGroundZone.canAffect(actor, target);
    }

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker == null) {
            attacker = source.getDirectEntity();
        }
        if (attacker == null) {
            attacker = currentActor();
        }
        if (attacker == null) {
            return true;
        }
        return TrainingGroundZone.canAffect(attacker, entity);
    }
}

