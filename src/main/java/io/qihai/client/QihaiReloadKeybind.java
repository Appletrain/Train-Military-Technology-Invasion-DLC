package io.qihai.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/**
 * QiHai 枪械共享换弹键（默认 R）。
 * <p>
 * SRE 5.0.0 移除了 {@code InputHandler.sniperReloadKeybind}，因此由本模组统一声明静态按键常量供全部枪械复用。
 */
@Environment(EnvType.CLIENT)
public final class QihaiReloadKeybind {

    public static final KeyMapping RELOAD_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.qihai.reload",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            "category.qihai"
    ));

    private QihaiReloadKeybind() {
    }

    /** 触发静态类初始化以确保按键在客户端初始化期注册。 */
    public static void register() {
        // Static initializer registers RELOAD_KEY via KeyBindingHelper.
    }

    public static boolean consumeClick() {
        return RELOAD_KEY.consumeClick();
    }
}
