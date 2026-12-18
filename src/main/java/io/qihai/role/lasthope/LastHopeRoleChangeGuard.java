package io.qihai.role.lasthope;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 「最后的希望」存活时禁止被改成其他身份。
 * <p>
 * 管理面板等可信入口可通过 {@link #runAllowed} 临时放行。
 */
public final class LastHopeRoleChangeGuard {

    private static final ThreadLocal<Integer> ALLOW_DEPTH = ThreadLocal.withInitial(() -> 0);

    private LastHopeRoleChangeGuard() {
    }

    public static void beginAllow() {
        ALLOW_DEPTH.set(ALLOW_DEPTH.get() + 1);
    }

    public static void endAllow() {
        int depth = ALLOW_DEPTH.get() - 1;
        if (depth <= 0) {
            ALLOW_DEPTH.remove();
        } else {
            ALLOW_DEPTH.set(depth);
        }
    }

    public static boolean isAllowActive() {
        return ALLOW_DEPTH.get() > 0;
    }

    public static void runAllowed(Runnable action) {
        beginAllow();
        try {
            action.run();
        } finally {
            endAllow();
        }
    }

    /**
     * @param newRole 拟写入的新职业；{@code null} 视为移除身份，同样拦截
     * @return 应阻止本次改身份时为 {@code true}
     */
    public static boolean shouldBlock(@Nullable Player player, @Nullable SRERole newRole) {
        if (isAllowActive()) {
            return false;
        }
        if (!LastHopeSkillImmunityHandler.isAliveLastHope(player)) {
            return false;
        }
        return !isLastHope(newRole);
    }

    public static boolean shouldBlock(@Nullable Player player, @Nullable ResourceLocation newRoleId) {
        if (isAllowActive()) {
            return false;
        }
        if (!LastHopeSkillImmunityHandler.isAliveLastHope(player)) {
            return false;
        }
        return !isLastHopeId(newRoleId);
    }

    /** 存活时禁止移除「最后的希望」身份。 */
    public static boolean shouldBlockRemove(@Nullable Player player) {
        return shouldBlock(player, (ResourceLocation) null);
    }

    private static boolean isLastHope(@Nullable SRERole role) {
        return role != null && isLastHopeId(role.identifier());
    }

    private static boolean isLastHopeId(@Nullable ResourceLocation id) {
        return id != null && QihaiRoles.LAST_HOPE_ID != null && QihaiRoles.LAST_HOPE_ID.equals(id);
    }
}
