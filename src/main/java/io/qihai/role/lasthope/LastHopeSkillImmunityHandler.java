package io.qihai.role.lasthope;

import com.habitrain.core.api.role.v2.SkillTargetGuardApi;
import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.event.Event;
import java.lang.reflect.Proxy;
import java.util.UUID;

/**
 * 「最后的希望」技能交互规则（服务端权威拦截 + 公共判定）。
 * 客户端头像/准星过滤见 {@link io.qihai.client.LastHopeSkillImmunityClient}。
 */
public final class LastHopeSkillImmunityHandler {

    private LastHopeSkillImmunityHandler() {
    }

    public static void register() {
        registerTargetVetoEvent("io.wifi.starrailexpress.event.AllowPlayerMarked", "allowMarked");
        registerTargetVetoEvent("io.wifi.starrailexpress.event.AllowPlayerDevoured", "allowDevoured");
        registerTargetVetoEvent("io.wifi.starrailexpress.event.AllowPlayerControlled", "allowControlled");
        if (FabricLoader.getInstance().isModLoaded("habitrain_core")) {
            CoreTargetGuardBridge.registerServer();
        }
    }

    private static final class CoreTargetGuardBridge {
        private static void registerServer() {
            SkillTargetGuardApi.registerServerGuard(LastHopeSkillImmunityHandler::shouldBlockSkillTarget);
        }
    }

    private static void registerTargetVetoEvent(String eventClassName, String methodName) {
        try {
            Class<?> eventType = Class.forName(eventClassName);
            Object event = eventType.getField("EVENT").get(null);
            Object listener = Proxy.newProxyInstance(
                    eventType.getClassLoader(),
                    new Class<?>[]{eventType},
                    (proxy, method, args) -> {
                        if (method.getDeclaringClass() == Object.class) {
                            return switch (method.getName()) {
                                case "toString" -> eventClassName + " last-hope listener";
                                case "hashCode" -> System.identityHashCode(proxy);
                                case "equals" -> proxy == (args == null ? null : args[0]);
                                default -> null;
                            };
                        }
                        if (methodName.equals(method.getName()) && args != null && args.length >= 2
                                && args[1] instanceof Player target) {
                            return !isAliveLastHope(target);
                        }
                        return true;
                    });
            if (event instanceof Event<?> fabricEvent) {
                @SuppressWarnings("unchecked")
                Event<Object> typed = (Event<Object>) fabricEvent;
                typed.register(listener);
                return;
            }
            QihaiMod.LOGGER.warn("QiHai: {} EVENT is not a Fabric Event", eventClassName);
        } catch (ClassNotFoundException e) {
            QihaiMod.LOGGER.warn(
                    "QiHai: {} is absent in this StarRailExpress build; last-hope veto skipped",
                    eventClassName);
        } catch (Throwable e) {
            QihaiMod.LOGGER.warn("QiHai: failed to register {}", eventClassName, e);
        }
    }

    public static boolean isAliveLastHope(@Nullable Player player) {
        if (player == null || QihaiRoles.LAST_HOPE == null) {
            return false;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(player)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && game.isRole(player, QihaiRoles.LAST_HOPE);
    }

    public static boolean isAliveLastHope(@Nullable Player levelContext, @Nullable UUID uuid) {
        if (uuid == null) {
            return false;
        }
        if (levelContext != null && levelContext.level() instanceof ServerLevel level) {
            ServerPlayer target = level.getServer().getPlayerList().getPlayer(uuid);
            return isAliveLastHope(target);
        }
        return isAliveLastHopeUuid(levelContext != null ? levelContext.level() : null, uuid);
    }

    /** 按 UUID + 世界判定（服务端）。 */
    public static boolean isAliveLastHopeUuid(@Nullable Level level, @Nullable UUID uuid) {
        if (uuid == null || QihaiRoles.LAST_HOPE == null) {
            return false;
        }
        if (level instanceof ServerLevel serverLevel) {
            ServerPlayer target = serverLevel.getServer().getPlayerList().getPlayer(uuid);
            return isAliveLastHope(target);
        }
        if (level != null) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (game != null && game.isRole(uuid, QihaiRoles.LAST_HOPE)) {
                Player p = level.getPlayerByUUID(uuid);
                return p == null || GameUtils.isPlayerAliveAndSurvival(p);
            }
        }
        return false;
    }

    /** 服务端技能点选：目标为存活「最后的希望」则应拦截。 */
    public static boolean shouldBlockSkillTarget(@Nullable Player actor, @Nullable UUID targetUuid) {
        return targetUuid != null && isAliveLastHope(actor, targetUuid);
    }

    public static boolean isLastHopeRoleId(@Nullable ResourceLocation id) {
        return id != null && QihaiRoles.LAST_HOPE_ID != null && QihaiRoles.LAST_HOPE_ID.equals(id);
    }

    public static boolean isLastHopeRole(@Nullable SRERole role) {
        return role != null && isLastHopeRoleId(role.identifier());
    }
}
