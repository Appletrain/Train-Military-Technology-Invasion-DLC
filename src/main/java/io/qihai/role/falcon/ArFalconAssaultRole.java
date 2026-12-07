package io.qihai.role.falcon;

import net.minecraft.resources.ResourceLocation;

import java.awt.Color;

/**
 * AR猎鹰「突击」— 猎鹰小队成员。
 * <p>
 * 技能「猎鹰协议」：开启后 20 秒内透视 25 格玩家、速度 I、换弹加快 5 秒；冷却 120 秒。
 */
public class ArFalconAssaultRole extends ArFalconRole {

    public ArFalconAssaultRole(ResourceLocation id) {
        super(id, new Color(0xC4, 0x5C, 0x26).getRGB());
        this.setRoleData(ArFalconAssaultRoleData::new);
    }
}
