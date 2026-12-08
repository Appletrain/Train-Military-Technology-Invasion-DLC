package io.qihai.role.goc;

import io.qihai.QihaiFeatureFlags;
import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;

/**
 * 全球超自然联盟：特工（GOC Agent）。
 * <p>
 * 军事科技入侵 DLC 角色骨架：未完成机制前默认锁定不自然刷新、不入自选与配置池（{@link QihaiFeatureFlags#isExperimentalEnabled()} 开启时才可配置）。
 */
public class GocAgentRole extends NormalRole {

    public static final int COLOR = 0xFFCC0000;

    public GocAgentRole(ResourceLocation id) {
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
                .setRoleData(GocAgentRoleData::new);
    }
}
