package io.qihai.role.oldertrapper;

import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.game.ShopContent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;
import java.util.List;

/**
 * 更老的设陷者 — 杀手阵营。
 * <p>
 * 默认可自然刷新（数量 1）；商店为标准杀手商店。
 * 技能：对准 3 格内方块放置陷阱。
 */
public class OlderTrapperRole extends NormalRole {

    public OlderTrapperRole(ResourceLocation id) {
        super(
                id,
                // 比原版设陷者略暗的深红
                new Color(140, 20, 10).getRGB(),
                false,
                true,
                MoodType.FAKE,
                Integer.MAX_VALUE,
                true
        );
        this.setDefaultMax(1)
                .setDefaultEnableChance(10000)
                .setCanSeeCoin(true)
                .setCanSeeTeammateKillerRole(true)
                .setCanUseInstinctAndNightVision(true)
                .setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.DEFAULT)
                .setCanBeRandomedByOtherRoles(false)
                .setCanSetSpawnInfoInConfig(true)
                .setRoleData(OlderTrapperRoleData::new);
    }

    /** 标准杀手商店（刀 / 枪 / 工具等）。 */
    @Override
    public List<ShopEntry> getShopEntries() {
        return ShopContent.getDefaultKnifeEntries();
    }
}
