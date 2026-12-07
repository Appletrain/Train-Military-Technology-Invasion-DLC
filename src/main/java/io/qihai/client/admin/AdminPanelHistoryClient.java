package io.qihai.client.admin;

/**
 * 管理面板撤销 / 再次应用按钮可用状态（客户端缓存）。
 */
public final class AdminPanelHistoryClient {

    private static boolean canUndo;
    private static boolean canReapply;

    private AdminPanelHistoryClient() {
    }

    public static void clear() {
        canUndo = false;
        canReapply = false;
    }

    public static void applySync(boolean undo, boolean reapply) {
        canUndo = undo;
        canReapply = reapply;
    }

    public static boolean canUndo() {
        return canUndo;
    }

    public static boolean canReapply() {
        return canReapply;
    }
}
