package io.qihai.role;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.QihaiMod;
import io.qihai.content.item.EmployeeCardItem;
import io.qihai.register.QihaiRoles;
import io.qihai.role.falcon.FalconRemoteLinkTracker;
import io.qihai.role.falcon.FalconSquad;
import io.qihai.role.falcon.FalconSummonProgress;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 安德森员工技能：在开局出生点附近，持 ≥4 级员工卡，引导 10 秒召唤猎鹰。
 * <p>
 * 最多三轮：1/2 轮发远程链接并由死亡玩家按 G 响应后复活；
 * 若仍有差额，第 3 轮强制从死亡玩家随机补满。
 */
public final class AndersonEmployeeSummonHandler {

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "summon_falcon_squad");
    /** 潜伏机器人共用显示名，独立 id 避免全局技能表互相覆盖。 */
    public static final ResourceLocation ROBOT_SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "summon_falcon_squad_robot");
    public static final String CHANNEL_EFFECT_OWNER = "qihai:falcon_summon_channel";

    public static final int CARD_LEVEL_REQUIRED = 4;
    public static final double SPAWN_RANGE = 3.0;
    /** 第一轮引导时长（秒）。 */
    public static final int CHANNEL_SECONDS_WAVE_1 = 10;
    /** 第二轮引导时长（秒）。 */
    public static final int CHANNEL_SECONDS_WAVE_2 = 7;
    /** 第三轮引导时长（秒）。 */
    public static final int CHANNEL_SECONDS_WAVE_3 = 5;

    /** 按召唤轮次返回原地引导 tick 数：1→10s，2→7s，3→5s。 */
    public static int channelTicksForWave(int wave) {
        int seconds = switch (Math.max(1, wave)) {
            case 1 -> CHANNEL_SECONDS_WAVE_1;
            case 2 -> CHANNEL_SECONDS_WAVE_2;
            default -> CHANNEL_SECONDS_WAVE_3;
        };
        return GameConstants.getInTicks(0, seconds);
    }

    private AndersonEmployeeSummonHandler() {
    }

    public static void register() {
        AndersonEmployeeCandleHandler.register();
        OnGameStarted.EVENT.register(level -> {
            AndersonEmployeeCandleHandler.destroy();
            AndersonEmployeeSpawnTracker.clear();
            for (ServerPlayer player : level.players()) {
                AndersonEmployeeRoleData data = RoleData.getNullable(AndersonEmployeeRoleData.class, player);
                if (data != null) {
                    data.captureSpawnPoint();
                }
            }
        });

        RoleSkill.register(QihaiRoles.ANDERSON_EMPLOYEE_ID,
                RoleSkill.skill(SKILL_ID, "skill.qihai.summon_falcon_squad", AndersonEmployeeSummonHandler::tryStartChannel)
                        .noAnnouncement()
                        .showOnHud(true)
                        .build(),
                AndersonEmployeeGroupOverloadHandler.definition());

        RoleSkill.register(QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID,
                RoleSkill.skill(ROBOT_SKILL_ID, "skill.qihai.summon_falcon_squad",
                                AndersonEmployeeSummonHandler::tryStartChannelAsRobot)
                        .noAnnouncement()
                        .showOnHud(true)
                        .build());
    }

    private static boolean tryStartChannel(RoleSkill.RoleSkillContext context) {
        ServerPlayer player = context.player();
        if (!GameUtils.isPlayerAliveAndSurvival(player)) {
            return false;
        }

        AndersonEmployeeRoleData data = RoleData.getNullable(AndersonEmployeeRoleData.class, player);
        if (data == null) {
            return false;
        }
        if (!FalconSummonProgress.canStartNextWave()) {
            fail(player, "message.qihai.anderson.summon.already");
            return false;
        }
        if (data.isSummonChanneling()) {
            fail(player, "message.qihai.anderson.summon.channeling");
            return false;
        }
        if (!data.hasSpawnPoint()) {
            fail(player, "message.qihai.anderson.summon.no_spawn");
            return false;
        }
        if (!data.isNearSpawn(SPAWN_RANGE)) {
            fail(player, "message.qihai.anderson.summon.not_at_spawn");
            return false;
        }

        ItemStack card = EmployeeCardItem.findHeldCard(player);
        if (card == null || EmployeeCardItem.getLevel(card) < CARD_LEVEL_REQUIRED) {
            fail(player, "message.qihai.anderson.summon.need_card", CARD_LEVEL_REQUIRED);
            return false;
        }

        if (!validateCandidatesForWave(player)) {
            return false;
        }

        int wave = FalconSummonProgress.nextWave();
        int channelTicks = channelTicksForWave(wave);
        data.beginSummonChannel(channelTicks);
        player.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, channelTicks + 5, 0, false, false, true));
        EffectOwnershipApi.claim(player, ModEffects.MOVE_BANED, CHANNEL_EFFECT_OWNER);
        beginWaveChannel(player);

        player.displayClientMessage(
                Component.translatable("message.qihai.anderson.summon.channel_start",
                                channelTicks / 20, wave)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    private static boolean tryStartChannelAsRobot(RoleSkill.RoleSkillContext context) {
        ServerPlayer player = context.player();
        if (!GameUtils.isPlayerAliveAndSurvival(player)) {
            return false;
        }
        if (!AndersonLurkingDisguiseTracker.isActivated(player)) {
            fail(player, "message.qihai.anderson.summon.robot_not_activated");
            return false;
        }

        AndersonLurkingDisguiseRobotRoleData data =
                RoleData.getNullable(AndersonLurkingDisguiseRobotRoleData.class, player);
        if (data == null) {
            return false;
        }
        if (!FalconSummonProgress.canStartNextWave()) {
            fail(player, "message.qihai.anderson.summon.already");
            return false;
        }
        if (data.isSummonChanneling()) {
            fail(player, "message.qihai.anderson.summon.channeling");
            return false;
        }
        if (!AndersonEmployeeSpawnTracker.hasSpawnPoint()) {
            fail(player, "message.qihai.anderson.summon.no_spawn");
            return false;
        }
        if (!AndersonEmployeeSpawnTracker.isNearSpawn(player.position(), SPAWN_RANGE)) {
            fail(player, "message.qihai.anderson.summon.not_at_spawn");
            return false;
        }

        ItemStack card = EmployeeCardItem.findHeldCard(player);
        if (card == null) {
            fail(player, "message.qihai.anderson.summon.need_any_card");
            return false;
        }

        if (!validateCandidatesForWave(player)) {
            return false;
        }

        int wave = FalconSummonProgress.nextWave();
        int channelTicks = channelTicksForWave(wave);
        data.beginSummonChannel(channelTicks);
        player.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, channelTicks + 5, 0, false, false, true));
        EffectOwnershipApi.claim(player, ModEffects.MOVE_BANED, CHANNEL_EFFECT_OWNER);
        beginWaveChannel(player);
        player.displayClientMessage(
                Component.translatable("message.qihai.anderson.summon.channel_start",
                                channelTicks / 20, wave)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    private static boolean validateCandidatesForWave(ServerPlayer player) {
        int wave = FalconSummonProgress.nextWave();
        int dead = FalconSquad.countDeadCandidates(player);
        if (wave <= 1) {
            int minSummon = FalconSquad.minSummonCountFor(player);
            if (dead < minSummon) {
                fail(player, "message.qihai.anderson.summon.no_targets", minSummon);
                return false;
            }
            return true;
        }
        int need = FalconSummonProgress.remaining();
        if (need <= 0) {
            fail(player, "message.qihai.anderson.summon.already");
            return false;
        }
        if (wave == 2) {
            if (dead < 1) {
                fail(player, "message.qihai.anderson.summon.no_targets", 1);
                return false;
            }
            return true;
        }
        // 第三轮强制补满
        if (dead < need) {
            fail(player, "message.qihai.anderson.summon.no_targets", need);
            return false;
        }
        return true;
    }

    private static void beginWaveChannel(ServerPlayer player) {
        int wave = FalconSummonProgress.nextWave();
        boolean employee = FalconRemoteLinkTracker.isAndersonEmployeeSummoner(player);
        // 远程链接仅安德森员工可开；第三轮 / 机器人召唤均不开放 G 响应
        if (wave >= 3 || !employee) {
            FalconRemoteLinkTracker.clear();
            if (wave >= 3) {
                player.displayClientMessage(
                        Component.translatable("message.qihai.anderson.summon.force_wave_hint",
                                        FalconSummonProgress.remaining())
                                .withStyle(ChatFormatting.GOLD),
                        true);
            } else {
                player.displayClientMessage(
                        Component.translatable("message.qihai.anderson.summon.robot_force_hint",
                                        FalconSummonProgress.nextWave() <= 1
                                                ? FalconSquad.maxSummonCountFor(player)
                                                : FalconSummonProgress.remaining())
                                .withStyle(ChatFormatting.GOLD),
                        true);
            }
            return;
        }
        openRemoteLinkWindow(player);
    }

    private static void openRemoteLinkWindow(ServerPlayer player) {
        FalconRemoteLinkTracker.open(player);
        if (!FalconRemoteLinkTracker.isAndersonEmployeeLinkOpen()) {
            // 非员工时 open 会被拒绝，回落强制征召提示
            player.displayClientMessage(
                    Component.translatable("message.qihai.anderson.summon.robot_force_hint",
                                    FalconSummonProgress.remaining())
                            .withStyle(ChatFormatting.GOLD),
                    true);
            return;
        }
        int notified = FalconSquad.broadcastRemoteLinkToDeadPlayers(player);
        int needHint = FalconSummonProgress.nextWave() <= 1
                ? FalconSquad.maxSummonCountFor(player)
                : FalconSummonProgress.remaining();
        player.displayClientMessage(
                Component.translatable("message.qihai.anderson.summon.remote_link_sent_self",
                                notified, needHint)
                        .withStyle(ChatFormatting.AQUA),
                true);
    }

    /**
     * 引导结束结算一轮召唤。
     *
     * @param employeeSummoner true=安德森员工；false=潜伏机器人
     */
    static void onChannelComplete(ServerPlayer serverPlayer, boolean employeeSummoner) {
        int wave = FalconSummonProgress.nextWave();
        int assigned = FalconSquad.completeSummonWave(serverPlayer);
        FalconRemoteLinkTracker.clear();
        int remaining = FalconSummonProgress.remaining();

        // 召唤猎鹰后清除安德森员工因工卡叠加的护盾
        clearAndersonEmployeeCardShields(serverPlayer);

        AndersonSpectatorIdentityRestrict.onSquadSummoned(serverPlayer.serverLevel());
        AndersonAllyGlowHandler.onSummonCompleted(
                serverPlayer.serverLevel(), serverPlayer, employeeSummoner, assigned);

        if (assigned > 0) {
            Component announce = Component.translatable("message.qihai.anderson.summon.success",
                            serverPlayer.getDisplayName(), assigned, wave)
                    .withStyle(ChatFormatting.GOLD);
            for (ServerPlayer p : serverPlayer.serverLevel().players()) {
                p.displayClientMessage(announce, false);
            }
            if (wave <= 1) {
                io.qihai.role.falcon.FalconSquadAnnounce.scheduleAfterSummon(serverPlayer.serverLevel());
            }
        } else if (wave <= 2) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.anderson.summon.success_zero_wave", wave)
                            .withStyle(ChatFormatting.YELLOW),
                    true);
        }

        if (remaining > 0 && FalconSummonProgress.canStartNextWave()) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.anderson.summon.need_more",
                                    remaining, FalconSummonProgress.nextWave())
                            .withStyle(ChatFormatting.GOLD),
                    true);
        } else if (FalconSummonProgress.isFullyComplete()) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.qihai.anderson.summon.quota_done")
                            .withStyle(ChatFormatting.GREEN),
                    true);
        }
    }

    /** 清除场上安德森员工的工卡护盾（含召唤者本人，若其为员工）。 */
    private static void clearAndersonEmployeeCardShields(ServerPlayer summoner) {
        if (QihaiRoles.ANDERSON_EMPLOYEE == null) {
            return;
        }
        for (ServerPlayer player : summoner.serverLevel().players()) {
            if (!GameUtils.isPlayerAliveAndSurvival(player)) {
                continue;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            if (game != null && game.isRole(player, QihaiRoles.ANDERSON_EMPLOYEE)) {
                EmployeeCardItem.clearCardLevelShields(player);
            }
        }
    }

    static void fail(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(
                Component.translatable(key, args).withStyle(ChatFormatting.RED), true);
    }
}
