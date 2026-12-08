package io.qihai.client.admin;

import io.qihai.content.admin.AdminPanelAuditLog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 管理面板审计日志客户端缓存（仅最高管理员可见，由服务端同步鉴权状态）。 */
public final class AdminPanelAuditClient {

    private static final List<AdminPanelAuditLog.Entry> ENTRIES = new ArrayList<>();

    private AdminPanelAuditClient() {
    }

    public static void clear() {
        ENTRIES.clear();
    }

    public static void applySync(List<AdminPanelAuditLog.Entry> entries) {
        ENTRIES.clear();
        if (entries != null) {
            ENTRIES.addAll(entries);
        }
    }

    public static List<AdminPanelAuditLog.Entry> entries() {
        return Collections.unmodifiableList(ENTRIES);
    }

    /** 本地玩家是否为最高管理员（可看审计栏）。 */
    public static boolean canView() {
        return AdminPanelAuthClient.isSelfSuperAdmin();
    }
}

