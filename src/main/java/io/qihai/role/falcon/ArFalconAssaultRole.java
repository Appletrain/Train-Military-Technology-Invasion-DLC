package io.qihai.role.falcon;

import net.minecraft.resources.ResourceLocation;

/**
 * AR猎鹰「突击」— 猎鹰小队成员。
 * <p>
 * 技能「猎鹰协议」：开启后 20 秒内透视 25 格玩家、速度 I、换弹加快 5 秒；冷却 120 秒。
 */
public class ArFalconAssaultRole extends ArFalconRole {

    public static final int COLOR = 0xFFC45C26;

    public ArFalconAssaultRole(ResourceLocation id) {
        super(id, COLOR);
        this.setRoleData(ArFalconAssaultRoleData::new);
    }
}
