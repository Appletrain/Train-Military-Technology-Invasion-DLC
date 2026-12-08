package io.qihai.mixin.client;

import io.qihai.register.QihaiRoles;
import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 阴谋家选择 UI：在生成控件前过滤「最后的希望」玩家与身份。
 */
@Mixin(targets = "org.agmas.noellesroles.client.screen.ConspiratorScreen", remap = false)
public abstract class LastHopeConspiratorScreenMixin {

    @Shadow
    private List<SRERole> roles;

    @Shadow
    private List<AbstractClientPlayer> players;

    /** 角色列表 removeIf 之后、创建控件之前再排除 last_hope（SRE 5.0.0 共 2 次 removeIf，末次为 ordinal = 1）。 */
    @Inject(
            method = "initRoleSelection",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/List;removeIf(Ljava/util/function/Predicate;)Z",
                    ordinal = 1,
                    shift = At.Shift.AFTER),
            remap = false)
    private void qihai$filterLastHopeRoles(CallbackInfo ci) {
        if (roles != null) {
            roles.removeIf(LastHopeSkillImmunityHandler::isLastHopeRole);
        }
    }

    /** 去掉自身之后，再去掉场上「最后的希望」。 */
    @Inject(
            method = "refreshPlayerSelection",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/List;removeIf(Ljava/util/function/Predicate;)Z",
                    ordinal = 0,
                    shift = At.Shift.AFTER),
            remap = false)
    private void qihai$filterLastHopePlayers(String searchText, CallbackInfo ci) {
        if (players == null || QihaiRoles.LAST_HOPE == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(mc.level);
        if (game == null) {
            return;
        }
        players.removeIf(p -> game.isRole(p, QihaiRoles.LAST_HOPE));
    }
}
