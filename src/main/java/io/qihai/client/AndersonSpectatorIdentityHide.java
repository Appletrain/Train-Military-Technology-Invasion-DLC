package io.qihai.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * 旁观身份隐藏已改为与阴谋家相同的 {@code DeathPenalty}，不再单独屏蔽准星身份。
 * 保留类以免旧引用断裂；当前无需注册逻辑。
 */
@Environment(EnvType.CLIENT)
public final class AndersonSpectatorIdentityHide {

    private AndersonSpectatorIdentityHide() {
    }

    public static void register() {
        // no-op：惩罚由 DeathPenaltyComponent CCA 同步，主模客户端已处理
    }
}
