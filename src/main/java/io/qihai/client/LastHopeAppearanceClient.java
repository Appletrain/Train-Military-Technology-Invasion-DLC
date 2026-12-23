package io.qihai.client;

import dev.doctor4t.ratatouille.client.util.ambience.AmbienceUtil;
import io.qihai.register.QihaiRoles;
import io.qihai.register.QihaiSounds;
import io.qihai.role.lasthope.LastHopeRole;
import io.qihai.role.lasthope.LastHopeSpectatorLockHandler;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.client.util.MyBackgroundAmbience;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.event.OnGettingPlayerSkin;
import io.wifi.starrailexpress.event.client.OnRenderRoleName;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.agmas.noellesroles.component.DeathPenaltyComponent;

/**
 * 「最后的希望」外观与希望时刻音乐：使用专属皮肤；希望时刻使用独立 BGM。
 * 希望时刻旁观者看向其他玩家时统一为 Steve/Alex（亡命徒惩罚同款）。
 * <p>
 * 个人化妆品（pifu-mod 等）由 {@link LastHopeRole#getNormalSkin} 触发固定皮遮蔽链隐藏。
 * <p>
 * 特殊皮识别优先用 {@link LastHopeRedemptionClient#isHopePlayer}：客户端角色表受可见性过滤，
 * 旁观者/其他存活玩家往往同步不到 {@code last_hope}，仅靠 {@code getRole} 会漏套皮并被 Steve/Alex 误覆盖。
 */
@Environment(EnvType.CLIENT)
public final class LastHopeAppearanceClient {

    /** 希望时刻 BGM 音量（相对原曲；由 50% 下调 10% → 45%）。 */
    private static final float HOPE_MOMENT_VOLUME = 0.45f;

    private LastHopeAppearanceClient() {
    }

    public static void register() {
        // 被锁视角者：客户端不渲染玩家尸体（配合服务端 HiddenMarker）
        OnRenderRoleName.hideEntityWhen(entity ->
                entity instanceof PlayerBodyEntity
                        && LastHopeSpectatorLockHandler.isLockedToLastHope(Minecraft.getInstance().player));

        OnGettingPlayerSkin.EVENT.register((player, originalSkin) -> {
            if (player == null) {
                return null;
            }
            if (LastHopeRedemptionClient.isHopePlayer(player.getUUID()) || isLastHopeRole(player)) {
                return OnGettingPlayerSkin.PlayerSkinResult.playerSkin(LastHopeRole.SKIN, PlayerSkin.Model.SLIM);
            }
            return null;
        });

        // 希望时刻 + 本地死亡惩罚：其他玩家统一默认皮肤（「最后的希望」保留特殊皮）
        OnGettingPlayerSkin.EVENT.register((player, originalSkin) -> {
            if (player == null || !LastHopeRedemptionClient.isActive()) {
                return null;
            }
            Minecraft mc = Minecraft.getInstance();
            var penalty = mc.player == null ? null : DeathPenaltyComponent.KEY.peek(mc.player);
            if (penalty == null || !penalty.hasPenalty()) {
                return null;
            }
            if (LastHopeRedemptionClient.isHopePlayer(player.getUUID()) || isLastHopeRole(player)) {
                return null;
            }
            // 必须用 type=2 的 playerSkin：SrePlayerAppearanceService 会忽略 type=1 的 texture 结果
            boolean slim = originalSkin != null && originalSkin.model() == PlayerSkin.Model.SLIM;
            return slim
                    ? OnGettingPlayerSkin.PlayerSkinResult.playerSkin(
                            ResourceLocation.withDefaultNamespace("textures/entity/player/slim/alex.png"),
                            PlayerSkin.Model.SLIM)
                    : OnGettingPlayerSkin.PlayerSkinResult.playerSkin(
                            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png"),
                            PlayerSkin.Model.WIDE);
        });

        AmbienceUtil.registerBackgroundAmbience(new MyBackgroundAmbience(
                QihaiSounds.HOPE_MOMENT,
                SoundSource.AMBIENT,
                player -> LastHopeRedemptionClient.isActive(),
                HOPE_MOMENT_VOLUME,
                20,
                20));
    }

    private static boolean isLastHopeRole(AbstractClientPlayer player) {
        if (RoleClient.game() == null) {
            return false;
        }
        SRERole role = RoleClient.game().getRole(player);
        return role != null && QihaiRoles.LAST_HOPE_ID.equals(role.identifier());
    }
}
