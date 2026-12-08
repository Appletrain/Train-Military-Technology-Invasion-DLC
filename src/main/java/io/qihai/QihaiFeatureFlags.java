package io.qihai;

/**
 * QiHai 运行时特性开关：未完工的占位角色与模型道具默认不进入创造栏、介绍页及对局随机池，
 * 仅在显式开启 {@code -Dqihai.experimental=true}（或环境变量 {@code QIHAI_EXPERIMENTAL=true}）时开放调试。
 * 注册表 ID 始终保留以确保旧存档与数据包兼容。
 */
public final class QihaiFeatureFlags {

    private static final String SYS_PROP = "qihai.experimental";
    private static final String ENV_VAR = "QIHAI_EXPERIMENTAL";

    private QihaiFeatureFlags() {
    }

    public static boolean isExperimentalEnabled() {
        if (Boolean.getBoolean(SYS_PROP)) {
            return true;
        }
        String env = System.getenv(ENV_VAR);
        return env != null && Boolean.parseBoolean(env.trim());
    }
}
