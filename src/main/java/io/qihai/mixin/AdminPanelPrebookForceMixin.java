package io.qihai.mixin;

import io.qihai.role.AdminPanelPrebookHandler;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.modes.SREMurderGameMode;
import io.wifi.starrailexpress.game.modes.funny.SREHideAndSeekGameMode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 在谋杀 / 捉迷藏模式读取强制身份表之前，把局外预定写入 {@code FORCED_MODDED_ROLE}。
 */
@Mixin(value = {SREMurderGameMode.class, SREHideAndSeekGameMode.class})
public class AdminPanelPrebookForceMixin {

    @Inject(method = "assignRole", at = @At("HEAD"))
    private static void qihai$injectPrebookForced(ServerLevel serverWorld,
            SREGameWorldComponent gameWorldComponent, List<ServerPlayer> players, CallbackInfo ci) {
        AdminPanelPrebookHandler.injectForcedPrebooks(serverWorld, players);
    }
}
