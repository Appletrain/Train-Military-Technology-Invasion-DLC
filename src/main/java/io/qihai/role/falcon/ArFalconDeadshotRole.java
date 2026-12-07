package io.qihai.role.falcon;

import net.minecraft.resources.ResourceLocation;

import java.awt.Color;

/**
 * AR猎鹰「死射」— 猎鹰小队成员。
 * <p>
 * 技能：开启后 20 秒内机械步枪变为 15 发 / 间隔 1.5 秒 / 连中 5 发击杀；
 * 静止 1 秒后隐身，射击、移动、使用物品会破隐；冷却 120 秒。
 */
public class ArFalconDeadshotRole extends ArFalconRole {

    public ArFalconDeadshotRole(ResourceLocation id) {
        super(id, new Color(0x8B, 0x1E, 0x1E).getRGB());
        this.setRoleData(ArFalconDeadshotRoleData::new);
    }
}
