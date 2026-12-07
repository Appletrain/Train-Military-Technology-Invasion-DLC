package io.qihai.role.merchant;

import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;

/**
 * 11商人 — 中立阵营。
 * <p>
 * 技能与刷出细节待设计补充；默认不自然刷新，可用控制面板 / {@code /forceRole} 指派。
 */
public class ElevenMerchantRole extends NormalRole {

    public ElevenMerchantRole(ResourceLocation id) {
        super(
                id,
                new Color(0xD4, 0xA0, 0x17).getRGB(),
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
                .setRoleData(ElevenMerchantRoleData::new);
    }
}
