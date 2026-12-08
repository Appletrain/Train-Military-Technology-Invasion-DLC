package io.qihai.role.falcon;

import net.minecraft.resources.ResourceLocation;

/**
 * AR猎鹰「侦查」— 猎鹰小队成员。
 * <p>
 * 被动：场上有存活侦查时，所有 AR 猎鹰互相透视；侦查全部死亡后被动失效。
 * 技能「高效骇入」：10 秒内所有 AR 阵营获得 25 格透视；冷却 120 秒。
 */
public class ArFalconReconRole extends ArFalconRole {

    public static final int COLOR = 0xFF2E7D5B;

    public ArFalconReconRole(ResourceLocation id) {
        super(id, COLOR);
    }
}
