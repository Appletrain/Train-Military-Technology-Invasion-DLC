package io.qihai.role.falcon;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * AR猎鹰「急袭」技能「剑载核心」：持续 20 秒，冷却 120 秒。
 */
public final class ArFalconBlitzSkillHandler {

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "sword_core");

    private ArFalconBlitzSkillHandler() {
    }

    public static void register() {
        RoleSkill.register(QihaiRoles.AR_FALCON_BLITZ_ID,
                RoleSkill.skill(SKILL_ID, "skill.qihai.sword_core", ArFalconBlitzSkillHandler::activate)
                        .cooldownSeconds(120)
                        .showOnHud(true)
                        .announceToSelf(true)
                        .build());
        ArFalconBlitzSwordHandler.register();
    }

    private static boolean activate(RoleSkill.RoleSkillContext context) {
        ServerPlayer player = context.player();
        if (!PlayerParticipation.isActive(player)) {
            return false;
        }
        ArFalconBlitzRoleData data = RoleData.getNullable(ArFalconBlitzRoleData.class, player);
        if (data == null) {
            return false;
        }
        return data.tryActivate();
    }
}
