package io.qihai.role;

import io.qihai.content.entity.TrainingDummyFakePlayer;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnDeathWithBody;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.agmas.harpymodloader.events.OnGamePlayerRolesConfirm;
import org.agmas.noellesroles.component.DeathPenaltyComponent;
import org.agmas.noellesroles.component.ModComponents;
import org.agmas.noellesroles.role.ModRoles;

import java.util.Map;
import java.util.UUID;

/**
 * 员工或潜伏伪装机器人在场、且尚未召唤猎鹰时：旁观者施加与阴谋家相同的死亡惩罚
 * （无法使用杀手直觉、视野受限；见 {@link DeathPenaltyComponent}）。
 * 呼叫猎鹰小队后解除。
 */
public final class AndersonSpectatorIdentityRestrict {
    private static final ResourceLocation JOIN_RESTRICT_PHASE =
            ResourceLocation.fromNamespaceAndPath("qihai", "anderson_join_spectator_restrict");

    private AndersonSpectatorIdentityRestrict() {
    }

    public static void register() {
        DeathPenaltyComponent.registerSustainRule(AndersonSpectatorIdentityRestrict::shouldSustainPenalty);
        OnGameEnd.EVENT.register((level, game) -> clearAndersonPenalties(level));
        OnGamePlayerRolesConfirm.EVENT.register(AndersonSpectatorIdentityRestrict::onRolesConfirm);
        ModdedRoleAssigned.EVENT.register(AndersonSpectatorIdentityRestrict::onRoleAssigned);
        ServerPlayConnectionEvents.JOIN.addPhaseOrdering(Event.DEFAULT_PHASE, JOIN_RESTRICT_PHASE);
        ServerPlayConnectionEvents.JOIN.register(JOIN_RESTRICT_PHASE, (handler, sender, server) ->
                onPlayerJoin(handler.player));
        OnDeathWithBody.EVENT.register((victim, killer, deathReason, body) -> {
            if (victim instanceof ServerPlayer sp) {
                recompute(sp.serverLevel());
            }
        });
        OnPlayerDeath.EVENT.register((player, deathReason) -> {
            if (player instanceof ServerPlayer sp) {
                recompute(sp.serverLevel());
            }
        });
    }

    /** 激活潜伏机器人后刷新（伪装切真实职业）。 */
    public static void onRobotActivated(ServerLevel level) {
        recompute(level);
    }

    /** 猎鹰小队召唤成功后解除安德森旁观惩罚，并刷新旁观者可见的潜伏状态。 */
    public static void onSquadSummoned(ServerLevel level) {
        recompute(level);
        io.qihai.network.AndersonLurkingDisguiseSyncS2CPayload.syncAll();
    }

    /**
     * 供 {@link DeathPenaltyComponent#check()} mixin：是否应像阴谋家一样维持无限惩罚。
     */
    public static boolean shouldSustainPenalty(Level level) {
        return level instanceof ServerLevel serverLevel && isActive(serverLevel);
    }

    private static void onRolesConfirm(ServerLevel level, Map<Player, SRERole> assignments) {
        recompute(level);
    }

    private static void onRoleAssigned(ServerPlayer player, SRERole role) {
        recompute(player.serverLevel());
    }

    private static void recompute(ServerLevel level) {
        if (level == null) {
            return;
        }
        if (isActive(level)) {
            applyToSpectators(level);
        } else {
            clearAndersonPenalties(level);
        }
    }

    /** 员工或潜伏机器人仍存活，且本局尚未召唤猎鹰。 */
    public static boolean isActive(ServerLevel level) {
        if (!GameUtils.isGameRunning(level)) {
            return false;
        }
        if (AndersonEmployeeSpawnTracker.isSquadSummoned()) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return false;
        }
        if (hasAliveWithRole(level, game, QihaiRoles.ANDERSON_EMPLOYEE)) {
            return true;
        }
        if (hasAliveWithRole(level, game, QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT)) {
            return true;
        }
        for (ServerPlayer player : level.players()) {
            if (AndersonLurkingDisguiseTracker.isLurkingRobot(player)
                    && PlayerParticipation.isActive(player)) {
                return true;
            }
        }
        return false;
    }

    static void onPlayerJoin(ServerPlayer player) {
        if (player == null || player instanceof TrainingDummyFakePlayer) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!isActive(level) || !GameUtils.isPlayerSpectator(player)) {
            return;
        }
        applyToSpectator(player);
    }

    private static void applyToSpectators(ServerLevel level) {
        for (ServerPlayer spectator : level.players()) {
            if (!GameUtils.isPlayerSpectator(spectator)) {
                continue;
            }
            applyToSpectator(spectator);
        }
    }

    private static void applyToSpectator(ServerPlayer spectator) {
        DeathPenaltyComponent penalty = ModComponents.DEATH_PENALTY.get(spectator);
        if (penalty.hasPenalty()
                && (penalty.limitCameraUUID != null || penalty.limitPos != null)) {
            return;
        }
        if (penalty.hasPenalty() && penalty.penaltyExpiry < 0) {
            return;
        }
        penalty.setPenalty(-1, true);
        spectator.sendSystemMessage(
                Component.translatable("message.qihai.anderson.penalty.limit")
                        .withStyle(ChatFormatting.RED));
        spectator.displayClientMessage(
                Component.translatable("message.qihai.anderson.penalty.limit")
                        .withStyle(ChatFormatting.RED),
                true);
        if (spectator.hasPermissions(2)) {
            spectator.sendSystemMessage(
                    Component.translatable("message.noellesroles.admin.free_cam_hint")
                            .withStyle(ChatFormatting.YELLOW));
        }
    }

    /**
     * 解除由安德森机制施加的无限旁观惩罚；若阴谋家仍存活则保留（与主模逻辑一致）。
     */
    private static void clearAndersonPenalties(ServerLevel level) {
        if (level == null) {
            return;
        }
        if (hasAliveConspirator(level)) {
            return;
        }
        for (ServerPlayer spectator : level.players()) {
            if (!GameUtils.isPlayerSpectator(spectator)) {
                continue;
            }
            DeathPenaltyComponent penalty = ModComponents.DEATH_PENALTY.getNullable(spectator);
            if (penalty == null || !penalty.hasPenalty()) {
                continue;
            }
            if (penalty.limitCameraUUID != null || penalty.limitPos != null) {
                continue;
            }
            if (penalty.penaltyExpiry >= 0) {
                continue;
            }
            spectator.displayClientMessage(
                    Component.translatable("message.noellesroles.penalty.unlimit")
                            .withStyle(ChatFormatting.GREEN),
                    true);
            spectator.sendSystemMessage(
                    Component.translatable("message.noellesroles.penalty.unlimit")
                            .withStyle(ChatFormatting.GREEN));
            penalty.init();
        }
    }

    private static boolean hasAliveConspirator(ServerLevel level) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null || ModRoles.CONSPIRATOR == null) {
            return false;
        }
        for (ServerPlayer player : level.players()) {
            if (PlayerParticipation.isActive(player) && game.isRole(player, ModRoles.CONSPIRATOR)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAliveWithRole(ServerLevel level, SREGameWorldComponent game, SRERole role) {
        if (role == null) {
            return false;
        }
        for (UUID id : game.getAllWithRole(role)) {
            Player player = level.getPlayerByUUID(id);
            if (PlayerParticipation.isActive(player)) {
                return true;
            }
        }
        return false;
    }
}
