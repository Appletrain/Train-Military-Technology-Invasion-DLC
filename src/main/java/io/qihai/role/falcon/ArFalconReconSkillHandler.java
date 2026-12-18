package io.qihai.role.falcon;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * AR猎鹰「侦查」技能「高效骇入」：冷却 120 秒。
 */
public final class ArFalconReconSkillHandler {

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "efficient_hack");

    private ArFalconReconSkillHandler() {
    }

    public static void register() {
        ArFalconReconVisionTracker.register();
        RoleSkill.register(QihaiRoles.AR_FALCON_RECON_ID,
                RoleSkill.skill(SKILL_ID, "skill.qihai.efficient_hack", ArFalconReconSkillHandler::activate)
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
        return ArFalconReconVisionTracker.tryActivateHack(player);
    }
}
