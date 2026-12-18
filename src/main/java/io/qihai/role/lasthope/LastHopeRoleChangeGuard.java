package io.qihai.role.lasthope;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.event.RoleChangeGuard;
import net.minecraft.resources.ResourceLocation;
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

    private static void beginAllow() {
        ALLOW_DEPTH.set(ALLOW_DEPTH.get() + 1);
    }

    private static void endAllow() {
        int depth = ALLOW_DEPTH.get() - 1;
        if (depth <= 0) {
            ALLOW_DEPTH.remove();
        } else {
            ALLOW_DEPTH.set(depth);
        }
    }

    private static boolean isAllowActive() {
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

    public static @Nullable String denial(RoleChangeGuard.Request change) {
        return shouldBlock(LastHopeSkillImmunityHandler.isAliveLastHope(change.player()), change.target())
                ? "qihai:last_hope identity locked while alive" : null;
    }

    static boolean shouldBlock(boolean aliveLastHope, @Nullable ResourceLocation target) {
        return aliveLastHope && !isAllowActive() && !QihaiRoles.LAST_HOPE_ID.equals(target);
    }
}
