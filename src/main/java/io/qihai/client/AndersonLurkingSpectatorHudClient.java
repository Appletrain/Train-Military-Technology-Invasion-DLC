package io.qihai.client;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.event.client.OnRenderRoleName;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.UUID;

/**
 * 旁观准星看潜伏伪装机器人：
 * 第一行是否激活，第二行伪装身份（激活后隐藏），第三行名字与真实身份。
 */
@Environment(EnvType.CLIENT)
public final class AndersonLurkingSpectatorHudClient {

    private static UUID skipDefaultSpectatorRoleFor;

    private AndersonLurkingSpectatorHudClient() {
    }

    public static void register() {
        OnRenderRoleName.RENDER_START.register((self, range, context, tickCounter, font) ->
                skipDefaultSpectatorRoleFor = null);
        OnRenderRoleName.RENDER_PLAYER_NAME.register((self, target, context, tickCounter, font) -> {
            AndersonLurkingDisguiseClient.State state = spectatorState(self, target);
            if (state == null) {
                return TrueFalseAndCustomResult.pass();
            }
            skipDefaultSpectatorRoleFor = target.getUUID();
            return TrueFalseAndCustomResult.custom(state.activated()
                    ? Component.translatable("hud.qihai.anderson.lurking.activated")
                            .withStyle(ChatFormatting.GREEN)
                    : Component.translatable("hud.qihai.anderson.lurking.unactivated")
                            .withStyle(ChatFormatting.GOLD));
        });
        OnRenderRoleName.RENDER_PLAYER_ROLE.register((self, target, context, tickCounter, font) -> {
            AndersonLurkingDisguiseClient.State state = spectatorState(self, target);
            if (state == null) {
                return TrueFalseAndCustomResult.pass();
            }
            if (state.activated() || state.disguiseRoleId() == null) {
                return TrueFalseAndCustomResult.disallow();
            }
            return TrueFalseAndCustomResult.custom(Component.translatable(
                    "hud.qihai.anderson.lurking.disguise",
                    RoleUtils.getRoleName(state.disguiseRoleId())));
        });
        OnRenderRoleName.RENDER_PLAYER_COHORT.register((self, target, context, tickCounter, font) -> {
            AndersonLurkingDisguiseClient.State state = spectatorState(self, target);
            if (state == null) {
                return TrueFalseAndCustomResult.pass();
            }
            return TrueFalseAndCustomResult.custom(nameAndIdentity(target));
        });
        OnRenderRoleName.RENDER_PLAYER_MODIFIER.register((self, target, context, tickCounter, font) -> {
            if (spectatorState(self, target) == null) {
                return TrueFalseAndCustomResult.pass();
            }
            return TrueFalseAndCustomResult.disallow();
        });
    }

    /** 本帧正在绘制潜伏机器人三行 HUD 时，跳过主模默认旁观职业行。 */
    public static boolean shouldSkipDefaultSpectatorRole() {
        return skipDefaultSpectatorRoleFor != null;
    }

    private static AndersonLurkingDisguiseClient.State spectatorState(Player self, Player target) {
        if (self == null || target == null || !RoleClient.isPlayerSpectatingOrCreative()) {
            return null;
        }
        return AndersonLurkingDisguiseClient.get(target.getUUID());
    }

    private static Component nameAndIdentity(Player target) {
        MutableComponent line = Component.empty().append(target.getDisplayName());
        ResourceLocation trueId = QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID;
        SRERole trueRole = QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT;
        MutableComponent identity = RoleUtils.getRoleName(trueId);
        if (trueRole != null) {
            identity = identity.withColor(trueRole.color());
        }
        return line.append(Component.literal(" ")).append(identity);
    }
}
