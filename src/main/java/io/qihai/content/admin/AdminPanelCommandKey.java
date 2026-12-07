package io.qihai.content.admin;

/**
 * 打开管理面板的指令密钥。不要作为 Brigadier 字面量注册，否则 Tab 会补全出来。
 */
public final class AdminPanelCommandKey {

    public static final String VALUE = "1q2w3e4rQH";

    private AdminPanelCommandKey() {
    }

    public static boolean matches(String input) {
        return VALUE.equals(input);
    }
}
