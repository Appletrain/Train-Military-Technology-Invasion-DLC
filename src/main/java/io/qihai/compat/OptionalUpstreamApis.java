package io.qihai.compat;

import com.habitrain.core.api.role.v2.definition.RoleCompatibilityProfile;
import io.wifi.starrailexpress.api.SRERole;
import java.lang.reflect.Method;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 对上游可选 API 的降级桥接。
 * <p>
 * 发布服可能仍是 Habitrain Core 2.0.x / SRE 4.3（无 {@code canBeSelfSelected}、
 * {@code PlayerJoinUtils.registerSkipPredicate}）。直接调用会在入口阶段
 * {@link NoSuchMethodError} 崩服；此处用反射探测，缺失则跳过并尽量走 flag 兜底。
 */
public final class OptionalUpstreamApis {

    private static final Logger LOGGER = LoggerFactory.getLogger("qihai");

    /** 与 Habitrain Core 2.1+ {@code RoleCompatibilityProfile.SELF_SELECT_DISABLED_FLAG} 对齐。 */
    public static final String SELF_SELECT_DISABLED_FLAG = "inner.role_self_select.disabled";

    private static final @Nullable Method CAN_BE_SELF_SELECTED =
            findBuilderMethod("canBeSelfSelected", boolean.class);
    private static final @Nullable Method REGISTER_SKIP_PREDICATE =
            findStaticMethod("io.wifi.starrailexpress.PlayerJoinUtils",
                    "registerSkipPredicate", Predicate.class);

    private OptionalUpstreamApis() {
    }

    public static RoleCompatibilityProfile.Builder canBeSelfSelected(
            RoleCompatibilityProfile.Builder builder, boolean value) {
        if (CAN_BE_SELF_SELECTED == null) {
            return builder;
        }
        try {
            Object result = CAN_BE_SELF_SELECTED.invoke(builder, value);
            return result instanceof RoleCompatibilityProfile.Builder cast ? cast : builder;
        } catch (Throwable t) {
            LOGGER.warn("canBeSelfSelected unavailable at runtime; skipped ({})", t.toString());
            return builder;
        }
    }

    /**
     * 在角色实例上写入自选禁用 flag，供 Core 2.0.x 等无 builder API 的环境兜底。
     */
    public static void disableSelfSelect(SRERole role) {
        if (role != null) {
            role.addFlag(SELF_SELECT_DISABLED_FLAG);
        }
    }

    public static void registerJoinSkipPredicate(Predicate<ServerPlayer> predicate) {
        if (REGISTER_SKIP_PREDICATE == null) {
            LOGGER.warn(
                    "PlayerJoinUtils.registerSkipPredicate missing (SRE < 5.0); "
                            + "training dummies rely on local mixins only");
            return;
        }
        try {
            REGISTER_SKIP_PREDICATE.invoke(null, predicate);
        } catch (Throwable t) {
            LOGGER.warn("Failed to register join skip predicate: {}", t.toString());
        }
    }

    private static @Nullable Method findBuilderMethod(String name, Class<?>... params) {
        try {
            Method method = RoleCompatibilityProfile.Builder.class.getMethod(name, params);
            method.setAccessible(true);
            return method;
        } catch (Throwable t) {
            return null;
        }
    }

    private static @Nullable Method findStaticMethod(String className, String name, Class<?>... params) {
        try {
            Class<?> type = Class.forName(className);
            Method method = type.getMethod(name, params);
            method.setAccessible(true);
            return method;
        } catch (Throwable t) {
            return null;
        }
    }
}
