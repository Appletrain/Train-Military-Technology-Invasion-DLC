package io.qihai.role.falcon;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * AR猎鹰「雷暴」技能：蓄力 5 秒后范围内定身；冷却 120 秒。
 */
public final class ArFalconThunderSkillHandler {

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "thunder_lockdown");

    private ArFalconThunderSkillHandler() {
    }

    public static void register() {
        RoleSkill.register(QihaiRoles.AR_FALCON_THUNDER_ID,
                RoleSkill.skill(SKILL_ID, "skill.qihai.thunder_lockdown", ArFalconThunderSkillHandler::activate)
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
        ArFalconThunderRoleData data = RoleData.getNullable(ArFalconThunderRoleData.class, player);
        if (data == null) {
            return false;
        }
        return data.tryStartCharge();
    }
}
