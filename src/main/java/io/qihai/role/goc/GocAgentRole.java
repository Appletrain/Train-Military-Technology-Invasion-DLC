package io.qihai.role.goc;

import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;

/**
 * 全球超自然联盟：特工（GOC Agent）。
 * <p>
 * 军事科技入侵 DLC 角色骨架：默认不自然刷新；技能与胜利细节待设计补充。
 * 当前按中立阵营注册，可用控制面板 / {@code /forceRole} 指派测试。
 */
public class GocAgentRole extends NormalRole {

    public GocAgentRole(ResourceLocation id) {
        super(
                id,
                new Color(0xCC, 0x00, 0x00).getRGB(),
                false,
                false,
                MoodType.FAKE,
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,
                true
        );
        this.setDefaultMax(0)
                .setDefaultEnableChance(100)
                .setCanSeeCoin(true)
                .setNeutrals(true)
                .setCanSeeTeammateKillerRole(false)
                .setCanUseInstinctAndNightVision(false)
                .setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.DEFAULT)
                .setCanBeRandomedByOtherRoles(false)
                .setCanSetSpawnInfoInConfig(true)
                .setRoleData(GocAgentRoleData::new);
    }
}
