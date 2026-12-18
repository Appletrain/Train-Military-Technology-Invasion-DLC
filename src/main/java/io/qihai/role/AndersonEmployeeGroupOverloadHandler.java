package io.qihai.role;

import io.qihai.QihaiMod;
import io.qihai.content.item.MagazineRefillHandler;
import io.qihai.content.item.MechanicalRifleReloadHandler;
import io.qihai.content.item.SemiAutoRifleMagazineRefillHandler;
import io.qihai.content.item.TrainingGroundZone;
import io.qihai.register.QihaiRoles;
import io.qihai.role.falcon.FalconSquad;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 安德森员工技能「群体超载」：冷却 120 秒。
 * 激活后 10 格内猎鹰小队与已激活潜伏伪装机器人：换弹 −5 秒、弹夹压弹 −15 秒、速度 I，持续 20 秒。
 * 技能结束前已开始的压弹仍按减少后的时间完成。
 */
public final class AndersonEmployeeGroupOverloadHandler {

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "group_overload");

    public static final double RANGE = 10.0;
    public static final int COOLDOWN_SECONDS = 120;

    private AndersonEmployeeGroupOverloadHandler() {
    }

    /** 供 {@link AndersonEmployeeSummonHandler} 一并注册到员工技能表。 */
    public static RoleSkill.Definition definition() {
        return RoleSkill.skill(SKILL_ID, "skill.qihai.group_overload",
                        AndersonEmployeeGroupOverloadHandler::activate)
                .cooldownSeconds(COOLDOWN_SECONDS)
                .showOnHud(true)
                .announceToSelf(true)
                .build();
    }

    private static boolean activate(RoleSkill.RoleSkillContext context) {
        ServerPlayer caster = context.player();
        if (!PlayerParticipation.isActive(caster)) {
            return false;
        }

        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(caster.level());
        if (game == null) {
            return false;
        }

        long endGameTime = caster.level().getGameTime() + AndersonGroupOverloadBuff.DURATION_TICKS;
        AndersonGroupOverloadBuff.purgeExpired(caster.level().getGameTime());

        double rangeSqr = RANGE * RANGE;
        int affected = 0;
        for (ServerPlayer other : caster.serverLevel().players()) {
            if (other == caster || !PlayerParticipation.isActive(other)) {
                continue;
            }
            if (!TrainingGroundZone.canAffect(caster, other)) {
                continue;
            }
            if (other.distanceToSqr(caster) > rangeSqr) {
                continue;
            }
            if (!isBuffTarget(game, other)) {
                continue;
            }
            applyBuff(other, endGameTime);
            affected++;
        }

        if (affected <= 0) {
            caster.displayClientMessage(
                    Component.translatable("message.qihai.anderson.overload.no_targets")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        caster.displayClientMessage(
                Component.translatable("message.qihai.anderson.overload.activated",
                                affected, AndersonGroupOverloadBuff.DURATION_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    private static boolean isBuffTarget(SREGameWorldComponent game, ServerPlayer player) {
        if (AndersonLurkingDisguiseTracker.isActivated(player)) {
            return true;
        }
        SRERole role = game.getRole(player);
        return FalconSquad.isMember(role);
    }

    private static void applyBuff(ServerPlayer player, long endGameTime) {
        AndersonGroupOverloadBuff.apply(player, endGameTime);
        player.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SPEED,
                AndersonGroupOverloadBuff.DURATION_TICKS,
                0,
                false,
                false,
                true));
        MechanicalRifleReloadHandler.reduceRemaining(
                player, AndersonGroupOverloadBuff.RELOAD_SPEEDUP_TICKS);
        MagazineRefillHandler.reduceRemaining(
                player, AndersonGroupOverloadBuff.MAGAZINE_REFILL_SPEEDUP_TICKS);
        SemiAutoRifleMagazineRefillHandler.reduceRemaining(
                player, AndersonGroupOverloadBuff.MAGAZINE_REFILL_SPEEDUP_TICKS);
        player.displayClientMessage(
                Component.translatable("message.qihai.anderson.overload.buffed",
                                AndersonGroupOverloadBuff.DURATION_TICKS / 20)
                        .withStyle(ChatFormatting.GREEN),
                true);
    }
}
