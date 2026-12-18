package io.qihai.role;

import com.habitrain.core.api.role.v2.RoleForceApi;
import com.habitrain.core.api.role.v2.RoleKey;
import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelPrebookSavedData;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.Harpymodloader;
import org.agmas.harpymodloader.SREDisableManager;
import org.agmas.harpymodloader.events.OnGamePlayerRolesConfirm;
import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.harpymodloader.modded_murder.PlayerRoleWeightManager;
import org.agmas.harpymodloader.modded_murder.RoleAssignmentManager;
import org.agmas.harpymodloader.modded_murder.RoleAssignmentPool;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 局外预定身份：
 * <ol>
 *   <li>开局分配前注入 {@link Harpymodloader#FORCED_MODDED_ROLE}，参与阵营名额扣减</li>
 *   <li>确认阶段补齐 {@code occupiedRoleCount} 与绑定职业（occupation）</li>
 * </ol>
 * 须在安德森等 {@link OnGamePlayerRolesConfirm} 监听之后注册。
 */
public final class AdminPanelPrebookHandler {

    /** 本局已注入强制表、待确认阶段处理占用/绑定的预定。 */
    private static final List<PendingPrebook> PENDING = new ArrayList<>();

    private AdminPanelPrebookHandler() {
    }

    public static void register() {
        OnGamePlayerRolesConfirm.EVENT.register(AdminPanelPrebookHandler::onRolesConfirm);
    }

    public static void clearPending() {
        PENDING.clear();
    }

    /**
     * 在 {@code assignRolesToPlayers} 读取强制表之前调用（由角色分配前回调触发）。
     * 仅处理本局实际参赛玩家。
     */
    public static void injectForcedPrebooks(ServerLevel level, List<ServerPlayer> players) {
        PENDING.clear();
        if (level == null || level.getServer() == null || players == null || players.isEmpty()) {
            return;
        }
        AdminPanelPrebookSavedData data = AdminPanelPrebookSavedData.get(level.getServer());
        if (data.bookings().isEmpty()) {
            return;
        }

        Set<ResourceLocation> usedRoles = new HashSet<>();
        for (ServerPlayer player : players) {
            if (player == null) {
                continue;
            }
            String name = player.getGameProfile().getName();
            ResourceLocation bookedId = data.get(player);
            if (bookedId == null) {
                continue;
            }
            SRERole role = TMMRoles.ROLES.get(bookedId);
            if (role == null) {
                QihaiMod.LOGGER.warn("Prebook role missing for {}: {}", name, bookedId);
                continue;
            }
            // 同一身份不可重复注入（历史脏数据兜底）
            if (!usedRoles.add(bookedId)) {
                QihaiMod.LOGGER.warn("Duplicate prebook role {} for {}, skipped", bookedId, name);
                data.clear(player);
                continue;
            }
            if (!RoleForceApi.instance().applyReservation(player, new RoleKey(bookedId))) {
                usedRoles.remove(bookedId);
                QihaiMod.LOGGER.warn("Could not apply prebook for {}: {}", name, bookedId);
                continue;
            }
            PENDING.add(new PendingPrebook(player.getUUID(), name, role));
            data.clear(player);
            QihaiMod.LOGGER.info("Injected admin prebook as forced: {} -> {}", name, bookedId);
        }
    }

    private static void onRolesConfirm(ServerLevel level, Map<Player, SRERole> roleAssignments) {
        if (level.getServer() == null || roleAssignments == null || roleAssignments.isEmpty()) {
            return;
        }
        applyPendingSlotAndCompanions(roleAssignments);
        applyModifiers(AdminPanelPrebookSavedData.get(level.getServer()), roleAssignments);
    }

    /**
     * 强制分配只按「1 个阵营位」扣名额；此处按 occupiedRoleCount 补差，并展开绑定职业。
     */
    private static void applyPendingSlotAndCompanions(Map<Player, SRERole> roleAssignments) {
        if (PENDING.isEmpty()) {
            return;
        }
        List<PendingPrebook> pending = new ArrayList<>(PENDING);
        PENDING.clear();

        Set<UUID> protectedPlayers = new HashSet<>();
        List<PendingPrebook> extrasFromZeroOcc = new ArrayList<>();

        for (PendingPrebook booking : pending) {
            Player player = findPlayer(roleAssignments, booking.playerId());
            if (player == null) {
                QihaiMod.LOGGER.warn("Prebook player missing at confirm: {}", booking.playerName());
                continue;
            }
            // 覆盖随机结果，确保预定身份落盘（强制表应已写入，此处再保险）
            roleAssignments.put(player, booking.role());
            protectedPlayers.add(booking.playerId());
        }

        for (PendingPrebook booking : pending) {
            if (!protectedPlayers.contains(booking.playerId())) {
                continue;
            }
            adjustOccupiedSlots(roleAssignments, booking, protectedPlayers, extrasFromZeroOcc);
        }

        List<PendingPrebook> toExpand = new ArrayList<>(pending);
        toExpand.addAll(extrasFromZeroOcc);
        for (PendingPrebook booking : toExpand) {
            if (!roleAssignmentsContains(roleAssignments, booking.playerId())) {
                continue;
            }
            expandCompanions(roleAssignments, booking.role(), protectedPlayers);
        }
    }

    /**
     * 强制路径已扣 1 个阵营位：
     * <ul>
     *   <li>{@code occupied > 1}：再降级 {@code occupied - 1} 名同阵营为平民</li>
     *   <li>{@code occupied <= 0}：从不占位，需从平民位再补 1 名同阵营</li>
     * </ul>
     */
    private static void adjustOccupiedSlots(Map<Player, SRERole> assignments, PendingPrebook booking,
            Set<UUID> protectedPlayers, List<PendingPrebook> extrasFromZeroOcc) {
        SRERole role = booking.role();
        int occupied = role.getOccupiedRoleCount();

        if (occupied <= 0) {
            Player civilian = findConvertibleCivilian(assignments, protectedPlayers);
            if (civilian == null) {
                QihaiMod.LOGGER.warn("Prebook occupied=0 role {} could not claim an extra faction slot",
                        role.identifier());
                return;
            }
            SRERole extra = pickExtraSameFaction(role, assignments);
            if (extra == null) {
                QihaiMod.LOGGER.warn("Prebook occupied=0 role {} could not pick an extra same-faction role",
                        role.identifier());
                return;
            }
            assignments.put(civilian, extra);
            protectedPlayers.add(civilian.getUUID());
            extrasFromZeroOcc.add(new PendingPrebook(civilian.getUUID(),
                    civilian.getGameProfile().getName(), extra));
            QihaiMod.LOGGER.info("Prebook occupied=0: {} -> extra {} for {}",
                    role.identifier(), extra.identifier(), civilian.getGameProfile().getName());
            return;
        }

        if (occupied <= 1) {
            return;
        }

        int toRemove = occupied - 1;
        for (int i = 0; i < toRemove; i++) {
            Player victim = findSameFactionPlayer(assignments, protectedPlayers, role);
            if (victim == null) {
                QihaiMod.LOGGER.warn("Prebook occupied={} role {}: only demoted {}/{} extra faction slots",
                        occupied, role.identifier(), i, toRemove);
                break;
            }
            SRERole replacement = RandomInnocentCivilianPicker.pickOrCivilian(assignments);
            assignments.put(victim, replacement);
            QihaiMod.LOGGER.info("Prebook occupied slot: {} -> {} (squeezed for {})",
                    victim.getGameProfile().getName(), replacement.identifier(), role.identifier());
        }
    }

    /** 按 tryRemoveARole 的阵营优先级，把绑定职业落到其他玩家身上。 */
    private static void expandCompanions(Map<Player, SRERole> assignments, SRERole mainRole,
            Set<UUID> protectedPlayers) {
        List<SRERole> companions = RoleAssignmentManager.getCompanionRoles(mainRole);
        if (companions == null || companions.isEmpty()) {
            return;
        }

        Set<ResourceLocation> excludedRoleIds = new HashSet<>();
        excludedRoleIds.add(mainRole.identifier());
        for (SRERole companion : companions) {
            if (companion != null) {
                excludedRoleIds.add(companion.identifier());
            }
        }

        for (SRERole companion : companions) {
            if (companion == null) {
                continue;
            }
            // 已有该绑定身份则视为已展开，保护持有者避免被后续占用逻辑改掉
            Player existing = findPlayerWithRole(assignments, companion.identifier());
            if (existing != null) {
                protectedPlayers.add(existing.getUUID());
                QihaiMod.LOGGER.info("Prebook occupation already present: {} holds {} (bound to {})",
                        existing.getGameProfile().getName(), companion.identifier(), mainRole.identifier());
                continue;
            }
            Player victim = findCompanionVictim(assignments, protectedPlayers, companion, excludedRoleIds);
            if (victim == null) {
                QihaiMod.LOGGER.error("Prebook: unable to place occupation companion {} for {}",
                        companion.identifier(), mainRole.identifier());
                continue;
            }
            assignments.put(victim, companion);
            protectedPlayers.add(victim.getUUID());
            QihaiMod.LOGGER.info("Prebook occupation: {} -> {} (bound to {})",
                    victim.getGameProfile().getName(), companion.identifier(), mainRole.identifier());
        }
    }

    private static Player findCompanionVictim(Map<Player, SRERole> assignments, Set<UUID> protectedPlayers,
            SRERole companion, Set<ResourceLocation> excludedRoleIds) {
        for (int tryLevel = 0; tryLevel <= 3; tryLevel++) {
            for (Map.Entry<Player, SRERole> entry : assignments.entrySet()) {
                Player player = entry.getKey();
                SRERole current = entry.getValue();
                if (player == null || protectedPlayers.contains(player.getUUID()) || current == null) {
                    continue;
                }
                if (excludedRoleIds.contains(current.identifier())) {
                    continue;
                }
                if (matchesCompanionTryLevel(companion, current, tryLevel)) {
                    return player;
                }
            }
        }
        return null;
    }

    private static boolean matchesCompanionTryLevel(SRERole companion, SRERole candidate, int tryLevel) {
        return switch (tryLevel) {
            case 0 -> PlayerRoleWeightManager.getRoleType(candidate)
                    == PlayerRoleWeightManager.getRoleType(companion);
            case 1 -> PlayerRoleWeightManager.getRoleType_IgnoreNeutralType(candidate)
                    == PlayerRoleWeightManager.getRoleType_IgnoreNeutralType(companion);
            case 2 -> PlayerRoleWeightManager.getRoleType_OnlyDistinctKiller(candidate)
                    == PlayerRoleWeightManager.getRoleType_OnlyDistinctKiller(companion);
            default -> true;
        };
    }

    private static Player findSameFactionPlayer(Map<Player, SRERole> assignments, Set<UUID> protectedPlayers,
            SRERole factionRole) {
        int factionType = PlayerRoleWeightManager.getRoleType(factionRole);
        for (Map.Entry<Player, SRERole> entry : assignments.entrySet()) {
            Player player = entry.getKey();
            SRERole current = entry.getValue();
            if (player == null || protectedPlayers.contains(player.getUUID()) || current == null) {
                continue;
            }
            if (PlayerRoleWeightManager.getRoleType(current) == factionType) {
                return player;
            }
        }
        return null;
    }

    private static Player findConvertibleCivilian(Map<Player, SRERole> assignments, Set<UUID> protectedPlayers) {
        for (Map.Entry<Player, SRERole> entry : assignments.entrySet()) {
            Player player = entry.getKey();
            SRERole current = entry.getValue();
            if (player == null || protectedPlayers.contains(player.getUUID()) || current == null) {
                continue;
            }
            if (isConvertibleCivilianSlot(current)) {
                return player;
            }
        }
        return null;
    }

    private static boolean isConvertibleCivilianSlot(SRERole role) {
        return role.isInnocent() && !role.isVigilanteTeam() && !role.canUseKiller() && !role.isNeutrals();
    }

    private static SRERole pickExtraSameFaction(SRERole template, Map<Player, SRERole> assignments) {
        int type = PlayerRoleWeightManager.getRoleType(template);
        RoleAssignmentPool pool = switch (type) {
            case 5 -> RoleAssignmentPool.create("PrebookExtraVigilante",
                    role -> !Harpymodloader.VANNILA_ROLES.contains(role)
                            && role.isVigilanteTeam()
                            && !role.isOtherModeRole()
                            && !SREDisableManager.isRoleDisabled(role));
            case 4 -> RoleAssignmentPool.create("PrebookExtraKiller",
                    role -> !Harpymodloader.VANNILA_ROLES.contains(role)
                            && !role.isOtherModeRole()
                            && !role.isNeutrals()
                            && !role.isNeutralForKiller()
                            && role.canUseKiller()
                            && !role.isInnocent()
                            && role != TMMRoles.CIVILIAN
                            && !SREDisableManager.isRoleDisabled(role));
            case 2, 3 -> RoleAssignmentPool.create("PrebookExtraNeutral",
                    role -> !Harpymodloader.VANNILA_ROLES.contains(role)
                            && !role.isOtherModeRole()
                            && (role.isNeutrals() || (!role.canUseKiller() && !role.isInnocent()))
                            && role != TMMRoles.CIVILIAN
                            && !SREDisableManager.isRoleDisabled(role));
            default -> null;
        };
        if (pool == null) {
            return null;
        }
        SRERole picked = pool.selectRole(role ->
                role != null
                        && !role.identifier().equals(template.identifier())
                        && underRoundMax(role, assignments));
        if (picked != null) {
            return picked;
        }
        return pool.selectRole(role -> role != null && !role.identifier().equals(template.identifier()));
    }

    private static boolean underRoundMax(SRERole role, Map<Player, SRERole> assignments) {
        int max = Harpymodloader.ROLE_MAX.getOrDefault(role.identifier(), 1);
        if (max <= 0) {
            // 绑定职业常为 max=0，额外同阵营不应抽它们
            return false;
        }
        long already = assignments.values().stream()
                .filter(r -> r != null && r.identifier().equals(role.identifier()))
                .count();
        return already < max;
    }

    private static Player findPlayer(Map<Player, SRERole> assignments, UUID id) {
        for (Player player : assignments.keySet()) {
            if (player != null && player.getUUID().equals(id)) {
                return player;
            }
        }
        return null;
    }

    private static Player findPlayerWithRole(Map<Player, SRERole> assignments, ResourceLocation roleId) {
        for (Map.Entry<Player, SRERole> entry : assignments.entrySet()) {
            SRERole role = entry.getValue();
            if (role != null && role.identifier().equals(roleId)) {
                return entry.getKey();
            }
        }
        return null;
    }

    private static boolean roleAssignmentsContains(Map<Player, SRERole> assignments, UUID id) {
        return findPlayer(assignments, id) != null;
    }

    /** 写入强制修饰符表，供随后的 assignModifiers 消耗。 */
    private static void applyModifiers(AdminPanelPrebookSavedData data, Map<Player, SRERole> roleAssignments) {
        if (data.modifiers().isEmpty()) {
            return;
        }
        List<Player> applied = new ArrayList<>();
        for (Player player : roleAssignments.keySet()) {
            if (player == null) {
                continue;
            }
            String name = player.getGameProfile().getName();
            ResourceLocation modId = data.getModifier(player);
            if (modId == null) {
                continue;
            }
            SREModifier modifier = HMLModifiers.getModifier(modId);
            if (modifier == null) {
                QihaiMod.LOGGER.warn("Prebook modifier missing for {}: {}", name, modId);
                continue;
            }
            Harpymodloader.addToForcedModifiers(modifier, player);
            applied.add(player);
            QihaiMod.LOGGER.info("Applied admin modifier prebook: {} -> {}", name, modId);
        }
        for (Player p : applied) {
            data.clearModifier(p);
        }
    }

    private record PendingPrebook(UUID playerId, String playerName, SRERole role) {
    }
}
