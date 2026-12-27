package io.qihai.role.goc;

import io.qihai.QihaiFeatureFlags;
import io.qihai.compat.OptionalUpstreamApis;
import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;

/**
 * 全球超自然联盟：特工（GOC Agent）。
 * <p>
 * 军事科技入侵 DLC 角色骨架：未完成机制前暂时隐藏（介绍/轮换/自选/自然刷新）。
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
        // 暂时隐藏：不开放自然刷新 / 配置池；ID 仍注册以兼容存档
        boolean publiclyVisible = !QihaiFeatureFlags.shouldHideUnfinishedRoleFromPlayers(id);
        this.setDefaultMax(0)
                .setDefaultEnableChance(0)
                .setCanSeeCoin(true)
                .setNeutrals(true)
                .setCanSeeTeammateKillerRole(false)
                .setCanUseInstinctAndNightVision(false)
                .setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.DEFAULT)
                .setCanBeRandomedByOtherRoles(false)
                .setCanSetSpawnInfoInConfig(publiclyVisible)
                .setHiddenForRoleRotation(true)
                .setRoleData(GocAgentRoleData::new);
        if (!publiclyVisible) {
            OptionalUpstreamApis.disableSelfSelect(this);
        }
    }

    @Override
    public boolean canBeRandomed() {
        return false;
    }

    @Override
    public boolean canBeRandomedDefination() {
        return false;
    }

    @Override
    public boolean canBeRandomed() {
        return false;
    }

    @Override
    public boolean canBeRandomedDefination() {
        return false;
    }
}
