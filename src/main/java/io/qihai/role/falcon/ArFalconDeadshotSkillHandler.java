package io.qihai.role.falcon;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResultHolder;

/**
 * AR猎鹰「死射」：冷却 120 秒；开启后 15 秒内射手步枪 1 发必杀，静止隐身，结束清除弹药。
 */
public final class ArFalconDeadshotSkillHandler {

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "deadshot_focus");

    private ArFalconDeadshotSkillHandler() {
    }

    public static void register() {
        RoleSkill.register(QihaiRoles.AR_FALCON_DEADSHOT_ID,
                RoleSkill.skill(SKILL_ID, "skill.qihai.deadshot_focus", ArFalconDeadshotSkillHandler::activate)
                        .cooldownSeconds(120)
                        .showOnHud(true)
                        .announceToSelf(true)
                        .build());

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClientSide || !(player instanceof ServerPlayer)) {
                return InteractionResultHolder.pass(player.getItemInHand(hand));
            }
            if (ArFalconDeadshotRoleData.isSkillActive(player)) {
                ArFalconDeadshotRoleData.breakStealthIfActive(player);
            }
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        });
    }

    private static boolean activate(RoleSkill.RoleSkillContext context) {
        ServerPlayer player = context.player();
        if (!PlayerParticipation.isActive(player)) {
            return false;
        }
        ArFalconDeadshotRoleData data = RoleData.getNullable(ArFalconDeadshotRoleData.class, player);
        if (data == null) {
            return false;
        }
        return data.tryActivate();
    }
}
