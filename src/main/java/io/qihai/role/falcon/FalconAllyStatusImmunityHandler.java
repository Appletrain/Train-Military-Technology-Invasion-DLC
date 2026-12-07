package io.qihai.role.falcon;

import io.qihai.QihaiMod;
import io.qihai.role.AndersonLurkingDisguiseTracker;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * 猎鹰小队与安德森潜伏伪装机器人相关免疫：
 * <ul>
 *   <li>已激活机器人与猎鹰：清除非技能减速（关灯期间仍可奔跑）；仍受关灯黑暗/失明，不清除 DARKNESS</li>
 *   <li>未激活潜伏机器人：免疫标记与鹈鹕吞噬（无屏幕提示）</li>
 * </ul>
 */
public final class FalconAllyStatusImmunityHandler {

    private FalconAllyStatusImmunityHandler() {
    }

    public static void register() {
        // 旧版主模组没有这两个事件类，直接引用会在入口初始化时 NoClassDefFoundError。
        registerVetoEvent("io.wifi.starrailexpress.event.AllowPlayerMarked", "allowMarked");
        registerVetoEvent("io.wifi.starrailexpress.event.AllowPlayerDevoured", "allowDevoured");
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!GameUtils.isPlayerAliveAndSurvival(player)) {
                    continue;
                }
                if (!isStatusEffectImmuneTarget(player)) {
                    continue;
                }
                // 保留关灯黑暗/失明；仅清非技能减速，保证关灯期间可奔跑
                if (player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                        && !ArFalconBlitzRoleData.hasEndSkillSlowPenalty(player)
                        && !ArFalconDeadshotRoleData.isSkillActive(player)
                        && !ArFalconThunderRoleData.hasSkillSlowPenalty(player)) {
                    player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                }
            }
        });
    }

    /**
     * 主模组里有对应事件才注册。没有该类时跳过，避免旧版 StarRailExpress 启动崩溃。
     */
    private static void registerVetoEvent(String eventClassName, String methodName) {
        try {
            Class<?> eventType = Class.forName(eventClassName);
            Object event = eventType.getField("EVENT").get(null);
            Object listener = Proxy.newProxyInstance(
                    eventType.getClassLoader(),
                    new Class<?>[]{eventType},
                    (proxy, method, args) -> {
                        if (method.getDeclaringClass() == Object.class) {
                            return switch (method.getName()) {
                                case "toString" -> eventClassName + " listener";
                                case "hashCode" -> System.identityHashCode(proxy);
                                case "equals" -> proxy == (args == null ? null : args[0]);
                                default -> null;
                            };
                        }
                        if (methodName.equals(method.getName()) && args != null && args.length >= 2
                                && args[1] instanceof Player target) {
                            return allowSkillOnTarget(target);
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
            QihaiMod.LOGGER.warn("QiHai: {} is absent in this StarRailExpress build; mark/devour immunity skipped", eventClassName);
        } catch (Throwable e) {
            QihaiMod.LOGGER.warn("QiHai: failed to register {}", eventClassName, e);
        }
    }

    /** @return {@code false} 阻止技能 */
    private static boolean allowSkillOnTarget(Player target) {
        if (!(target instanceof ServerPlayer serverTarget)) {
            return true;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(serverTarget)) {
            return true;
        }
        if (AndersonLurkingDisguiseTracker.isActivatable(serverTarget)) {
            return false;
        }
        return !isStatusEffectImmuneTarget(serverTarget);
    }

    /** 已激活潜伏机器人或猎鹰小队（静默免疫标记/吞噬；清除非技能减速，不清除关灯黑暗）。 */
    private static boolean isStatusEffectImmuneTarget(ServerPlayer player) {
        if (AndersonLurkingDisguiseTracker.isActivated(player)) {
            return true;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null) {
            return false;
        }
        SRERole role = game.getRole(player);
        return FalconSquad.isMember(role);
    }
}
