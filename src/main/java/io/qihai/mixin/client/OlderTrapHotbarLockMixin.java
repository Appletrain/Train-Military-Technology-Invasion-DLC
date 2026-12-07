package io.qihai.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.wifi.starrailexpress.SRE;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.agmas.noellesroles.init.ModEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 「更老的设陷者」陷阱禁锢：在 MOVE+TURN+USED 同时生效时禁止切换快捷栏与副手。
 * （TURN_BANED 已拦滚轮；数字键快捷栏需额外拦截。）
 */
@Mixin(KeyMapping.class)
public abstract class OlderTrapHotbarLockMixin {

    @Shadow
    public abstract boolean same(KeyMapping other);

    @Unique
    private boolean qihai$shouldLockHotbar() {
        if (SRE.isLobby) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.options == null) {
            return false;
        }
        LocalPlayer player = mc.player;
        if (player.isCreative() || player.isSpectator()) {
            return false;
        }
        if (!player.hasEffect(ModEffects.MOVE_BANED)
                || !player.hasEffect(ModEffects.TURN_BANED)
                || !player.hasEffect(ModEffects.USED_BANED)) {
            return false;
        }
        for (KeyMapping hotbar : mc.options.keyHotbarSlots) {
            if (this.same(hotbar)) {
                return true;
            }
        }
        return this.same(mc.options.keySwapOffhand);
    }

    @ModifyReturnValue(method = "consumeClick", at = @At("RETURN"))
    private boolean qihai$restrainConsume(boolean original) {
        return !qihai$shouldLockHotbar() && original;
    }

    @ModifyReturnValue(method = "isDown", at = @At("RETURN"))
    private boolean qihai$restrainDown(boolean original) {
        return !qihai$shouldLockHotbar() && original;
    }

    @ModifyReturnValue(method = "matches", at = @At("RETURN"))
    private boolean qihai$restrainMatches(boolean original) {
        return !qihai$shouldLockHotbar() && original;
    }
}
