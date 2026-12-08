package io.qihai.role.falcon;

import net.minecraft.resources.ResourceLocation;

/**
 * AR猎鹰「雷暴」— 猎鹰小队成员。
 * <p>
 * 技能：蓄力 5 秒（蓄力期间缓慢 II）后，10 格内其他玩家（含安德森员工、猎鹰小队）定身 5 秒；
 * 定身期间自身无法攻击并继续缓慢 II；冷却 120 秒。
 */
public class ArFalconThunderRole extends ArFalconRole {

    public static final int COLOR = 0xFF3D5A80;

    public ArFalconThunderRole(ResourceLocation id) {
        super(id, COLOR);
        this.setRoleData(ArFalconThunderRoleData::new);
    }
}
