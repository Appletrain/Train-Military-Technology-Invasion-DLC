package io.qihai.role.falcon;

import net.minecraft.resources.ResourceLocation;

import java.awt.Color;

/**
 * AR猎鹰「雷暴」— 猎鹰小队成员。
 * <p>
 * 技能：蓄力 5 秒（蓄力期间缓慢 II）后，10 格内其他玩家（含安德森员工、猎鹰小队）定身 5 秒；
 * 定身期间自身无法攻击并继续缓慢 II；冷却 120 秒。
 */
public class ArFalconThunderRole extends ArFalconRole {

    public ArFalconThunderRole(ResourceLocation id) {
        super(id, new Color(0x3D, 0x5A, 0x80).getRGB());
        this.setRoleData(ArFalconThunderRoleData::new);
    }
}
