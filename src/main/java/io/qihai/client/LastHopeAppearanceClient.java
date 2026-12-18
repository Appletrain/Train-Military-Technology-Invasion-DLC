package io.qihai.client;

import dev.doctor4t.ratatouille.client.util.ambience.AmbienceUtil;
import io.qihai.register.QihaiRoles;
import io.qihai.register.QihaiSounds;
import io.wifi.starrailexpress.api.role.RoleRuntime;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.client.util.MyBackgroundAmbience;
import io.wifi.starrailexpress.event.OnGettingPlayerSkin;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.agmas.noellesroles.component.DeathPenaltyComponent;

/**
 * 「最后的希望」外观与希望时刻音乐：复用亡命徒皮肤；希望时刻使用独立 BGM。
 * 希望时刻旁观者看向其他玩家时统一为 Steve/Alex（亡命徒惩罚同款）。
 */
@Environment(EnvType.CLIENT)
public final class LastHopeAppearanceClient {

    /** 与亡命徒相同的皮肤材质。 */
    private static final ResourceLocation LOOSE_END_SKIN =
            RoleRuntime.id("textures/entity/custom_psycho/th_sariel.png");

    /** 希望时刻 BGM 音量（相对原曲；由 50% 下调 10% → 45%）。 */
    private static final float HOPE_MOMENT_VOLUME = 0.45f;

    private LastHopeAppearanceClient() {
    }

    public static void register() {
        OnGettingPlayerSkin.EVENT.register((player, originalSkin) -> {
            if (player == null || RoleClient.game() == null) {
                return null;
            }
            SRERole role = RoleClient.game().getRole(player);
            if (role == null || !QihaiRoles.LAST_HOPE_ID.equals(role.identifier())) {
                return null;
            }
            return OnGettingPlayerSkin.PlayerSkinResult.playerSkin(LOOSE_END_SKIN, PlayerSkin.Model.SLIM);
        });

        // 希望时刻 + 本地死亡惩罚：其他玩家统一默认皮肤（「最后的希望」已由上方监听器保留特殊皮）
        OnGettingPlayerSkin.EVENT.register((player, originalSkin) -> {
            if (player == null || !LastHopeRedemptionClient.isActive()) {
                return null;
            }
            Minecraft mc = Minecraft.getInstance();
            var penalty = mc.player == null ? null : DeathPenaltyComponent.KEY.peek(mc.player);
            if (penalty == null || !penalty.hasPenalty()) {
                return null;
            }
            if (RoleClient.game() != null) {
                SRERole role = RoleClient.game().getRole(player);
                if (role != null && QihaiRoles.LAST_HOPE_ID.equals(role.identifier())) {
                    return null;
                }
            }
            boolean slim = originalSkin != null && originalSkin.model() == PlayerSkin.Model.SLIM;
            return slim
                    ? OnGettingPlayerSkin.PlayerSkinResult.alexSlim()
                    : OnGettingPlayerSkin.PlayerSkinResult.steveWide();
        });

        AmbienceUtil.registerBackgroundAmbience(new MyBackgroundAmbience(
                QihaiSounds.HOPE_MOMENT,
                SoundSource.AMBIENT,
                player -> LastHopeRedemptionClient.isActive(),
                HOPE_MOMENT_VOLUME,
                20,
                20));
    }
}
