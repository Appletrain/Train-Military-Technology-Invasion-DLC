package io.qihai.client.admin;

import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.AdminPanelAuthSavedData;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 管理面板审计日志客户端缓存（仅所有者可见）。 */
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

    /** 本地玩家是否为所有者（可看审计栏）。 */
    public static boolean canView() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return false;
        }
        return AdminPanelAuthSavedData.OWNER.equals(mc.player.getGameProfile().getName());
    }
}
