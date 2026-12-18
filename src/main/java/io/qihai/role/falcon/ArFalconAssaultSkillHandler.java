package io.qihai.role.falcon;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * AR猎鹰「突击」技能「猎鹰协议」：冷却 120 秒。
 */
public final class ArFalconAssaultSkillHandler {

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "falcon_protocol");

    private ArFalconAssaultSkillHandler() {
    }

    public static void register() {
        RoleSkill.register(QihaiRoles.AR_FALCON_ASSAULT_ID,
                RoleSkill.skill(SKILL_ID, "skill.qihai.falcon_protocol", ArFalconAssaultSkillHandler::activate)
                        .cooldownSeconds(120)
                        .showOnHud(true)
                        .announceToSelf(true)
                        .build());
    }

    private static boolean activate(RoleSkill.RoleSkillContext context) {
        ServerPlayer player = context.player();
        if (!PlayerParticipation.isActive(player)) {
            return false;
        }
        ArFalconAssaultRoleData data = RoleData.getNullable(ArFalconAssaultRoleData.class, player);
        if (data == null) {
            return false;
        }
        return data.tryActivate();
    }
}
