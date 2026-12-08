package io.qihai.role.falcon;

import net.minecraft.resources.ResourceLocation;

/**
 * AR猎鹰「急袭」— 猎鹰小队成员。
 * <p>
 * 技能「剑载核心」：开启后获得速度 I 与钻石剑（挥击更快）；
 * 钻石剑命中对武器血条造成 35 点伤害，目标有受击特效且不会被击退；持续 20 秒，冷却 120 秒。
 */
public class ArFalconBlitzRole extends ArFalconRole {

    public static final int COLOR = 0xFFE08A00;

    public ArFalconBlitzRole(ResourceLocation id) {
        super(id, COLOR);
        this.setRoleData(ArFalconBlitzRoleData::new);
    }
}
