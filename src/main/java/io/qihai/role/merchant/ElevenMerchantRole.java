package io.qihai.role.merchant;

import io.qihai.QihaiFeatureFlags;
import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;

/**
 * 11商人 — 中立阵营骨架：未完成机制前默认锁定不自然刷新、不入自选与配置池。
 */
public class ElevenMerchantRole extends NormalRole {

    public static final int COLOR = 0xFFD4A017;

    public ElevenMerchantRole(ResourceLocation id) {
        super(
                id,
                COLOR,
                false,
                false,
                MoodType.FAKE,
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,
                true
        );
        boolean experimental = QihaiFeatureFlags.isExperimentalEnabled();
        this.setDefaultMax(experimental ? 0 : -1)
                .setDefaultEnableChance(experimental ? 100 : 0)
                .setCanSeeCoin(true)
                .setNeutrals(true)
                .setCanSeeTeammateKillerRole(false)
                .setCanUseInstinctAndNightVision(false)
                .setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.DEFAULT)
                .setCanBeRandomedByOtherRoles(false)
                .setCanSetSpawnInfoInConfig(experimental)
                .setRoleData(ElevenMerchantRoleData::new);
    }
}
