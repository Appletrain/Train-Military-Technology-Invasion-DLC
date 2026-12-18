package io.qihai;

import net.minecraft.resources.ResourceLocation;

/**
 * QiHai 运行时特性开关：未完工的占位角色与模型道具默认不进入创造栏、介绍页及对局随机池，
 * 仅在显式开启 {@code -Dqihai.experimental=true}（或环境变量 {@code QIHAI_EXPERIMENTAL=true}）时开放调试。
 * 注册表 ID 始终保留以确保旧存档与数据包兼容。
 */
public final class QihaiFeatureFlags {

    private static final String SYS_PROP = "qihai.experimental";
    private static final String ENV_VAR = "QIHAI_EXPERIMENTAL";

    /**
     * 暂时隐藏「全球超自然联盟：特工」「11商人」：玩家侧介绍/轮换/自选/自然刷新一律不可见。
     * 机制完成后再改为 {@code false}，恢复仅由 {@link #isExperimentalEnabled()} 门控。
     */
    public static final boolean UNFINISHED_ROLES_TEMPORARILY_HIDDEN = true;

    private QihaiFeatureFlags() {
    }

    public static boolean hideInCatalog(ResourceLocation id, boolean authorizedAdmin) {
        return authorizedAdmin ? shouldHideUnfinishedRoleFromAdminCatalog(id)
                : shouldHideUnfinishedRoleFromPlayers(id);
    }

    public static boolean isExperimentalEnabled() {
        if (Boolean.getBoolean(SYS_PROP)) {
            return true;
        }
        String env = System.getenv(ENV_VAR);
        return env != null && Boolean.parseBoolean(env.trim());
    }

    /** 未完工占位角色 ID（特工 / 11商人）。 */
    public static boolean isUnfinishedPlaceholderRole(ResourceLocation id) {
        if (id == null || !QihaiMod.MOD_ID.equals(id.getNamespace())) {
            return false;
        }
        String path = id.getPath();
        return "goc_agent".equals(path) || "eleven_merchant".equals(path);
    }

    /**
     * 玩家侧是否应隐藏该占位角色（介绍页、轮换、自选、自然刷新）。
     * 暂时隐藏期间恒为 true；之后仅在未开 experimental 时隐藏。
     */
    public static boolean shouldHideUnfinishedRoleFromPlayers(ResourceLocation id) {
        if (!isUnfinishedPlaceholderRole(id)) {
            return false;
        }
        return UNFINISHED_ROLES_TEMPORARILY_HIDDEN || !isExperimentalEnabled();
    }

    /**
     * 管理面板角色目录是否隐藏该占位角色。
     * 暂时隐藏期间仍可用 experimental 在管理面板调试指派。
     */
    public static boolean shouldHideUnfinishedRoleFromAdminCatalog(ResourceLocation id) {
        if (!isUnfinishedPlaceholderRole(id)) {
            return false;
        }
        return UNFINISHED_ROLES_TEMPORARILY_HIDDEN && !isExperimentalEnabled();
    }
}
