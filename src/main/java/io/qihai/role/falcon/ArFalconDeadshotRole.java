package io.qihai.role.falcon;

import net.minecraft.resources.ResourceLocation;

/**
 * AR猎鹰「死射」— 猎鹰小队成员。
 * <p>
 * 技能「死射专注」：开启后 15 秒内缓慢 I，射手步枪仅 1 发且命中即击杀；
 * 静止 1 秒后隐身，射击、移动、使用物品会破隐；冷却 120 秒。
 */
public class ArFalconDeadshotRole extends ArFalconRole {

    public static final int COLOR = 0xFF8B1E1E;

    public ArFalconDeadshotRole(ResourceLocation id) {
        super(id, COLOR);
        this.setRoleData(ArFalconDeadshotRoleData::new);
    }
}
