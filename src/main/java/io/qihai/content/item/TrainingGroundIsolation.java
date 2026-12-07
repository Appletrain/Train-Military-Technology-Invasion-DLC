package io.qihai.content.item;

import io.qihai.QihaiMod;
import io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.OnKillPlayerTriggered;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 训练场内外隔离：框内技能/物品/伤害不影响框外，反之亦然。
 * <p>
 * 伤害/击杀走事件拦截；技能 AoE 依赖 {@link #pushActor}/{@link #currentActor}
 * 配合 {@code ServerLevel.players}/{@code getEntities} mixin 按施法者过滤目标。
 * <p>
 * {@code AllowPlayerMarked}/{@code AllowPlayerDevoured}/{@code AllowPlayerControlled}
 * 在旧版 StarRailExpress 可能不存在，用反射注册以免 {@link NoClassDefFoundError}。
 */
public final class TrainingGroundIsolation {

    private static final ThreadLocal<Deque<Entity>> ACTOR_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);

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
        // 旧版主模组可能没有这些事件类，硬引用会在入口初始化时 NoClassDefFoundError
        registerPairVetoEvent("io.wifi.starrailexpress.event.AllowPlayerControlled", "allowControlled");
        registerPairVetoEvent("io.wifi.starrailexpress.event.AllowPlayerMarked", "allowMarked");
        registerPairVetoEvent("io.wifi.starrailexpress.event.AllowPlayerDevoured", "allowDevoured");
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(TrainingGroundIsolation::allowDamage);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!TrainingGroundZone.canAffect(player, entity)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }

    /**
     * 注册 (source, target) -> boolean 的拦截事件；类不存在时跳过。
     */
    private static void registerPairVetoEvent(String eventClassName, String methodName) {
        try {
            Class<?> eventType = Class.forName(eventClassName);
            Object event = eventType.getField("EVENT").get(null);
            Object listener = Proxy.newProxyInstance(
                    eventType.getClassLoader(),
                    new Class<?>[]{eventType},
                    (proxy, method, args) -> {
                        if (method.getDeclaringClass() == Object.class) {
                            return switch (method.getName()) {
                                case "toString" -> eventClassName + " training-ground listener";
                                case "hashCode" -> System.identityHashCode(proxy);
                                case "equals" -> proxy == (args == null ? null : args[0]);
                                default -> null;
                            };
                        }
                        if (methodName.equals(method.getName()) && args != null && args.length >= 2
                                && args[0] instanceof Entity source
                                && args[1] instanceof Entity target) {
                            return TrainingGroundZone.canAffect(source, target);
                        }
                        return true;
                    });
            for (Method register : event.getClass().getMethods()) {
                if ("register".equals(register.getName()) && register.getParameterCount() == 1) {
                    register.invoke(event, listener);
                    return;
                }
            }
            QihaiMod.LOGGER.warn("QiHai: {} has no single-arg register method", eventClassName);
        } catch (ClassNotFoundException e) {
            QihaiMod.LOGGER.warn(
                    "QiHai: {} is absent in this StarRailExpress build; training-ground veto skipped",
                    eventClassName);
        } catch (Throwable e) {
            QihaiMod.LOGGER.warn("QiHai: failed to register {}", eventClassName, e);
        }
    }

    /** 技能/物品逻辑期间压入施法者，供实体查询过滤。 */
    public static void pushActor(@Nullable Entity actor) {
        if (actor == null) {
            return;
        }
        ACTOR_STACK.get().push(actor);
    }

    public static void popActor(@Nullable Entity actor) {
        Deque<Entity> stack = ACTOR_STACK.get();
        if (stack.isEmpty()) {
            return;
        }
        if (actor == null || stack.peek() == actor) {
            stack.pop();
        }
    }

    @Nullable
    public static Entity currentActor() {
        Deque<Entity> stack = ACTOR_STACK.get();
        return stack.isEmpty() ? null : stack.peek();
    }

    /** 当前是否应过滤跨训练场目标。 */
    public static boolean shouldFilterTargets() {
        return currentActor() != null && TrainingGroundZone.getServerActive() != null;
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
