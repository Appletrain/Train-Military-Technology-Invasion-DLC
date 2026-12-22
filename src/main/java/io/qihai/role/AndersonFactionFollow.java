package io.qihai.role;

import io.qihai.register.QihaiRoles;
import io.qihai.role.falcon.FalconSquad;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 安德森员工改职后：其他安德森单位（已激活潜伏机器人 / 猎鹰）阵营标志跟随员工新职业，
 * 从而共享同一阵营判定与标准胜负口径。
 * <p>
 * 不换单位职业本体（保留技能），只改写共享 {@link SRERole} 上的阵营字段；
 * 客户端通过 S2C 同步同一套标志。禁止 mixin（见适配审计）。
 */
public final class AndersonFactionFollow {

    public record FactionSnapshot(
            boolean innocent,
            boolean canUseKiller,
            boolean neutrals,
            boolean vigilanteTeam,
            boolean neutralForKiller,
            boolean neutralForInnocent,
            boolean canSeeTeammateKiller
    ) {
        public static FactionSnapshot from(SRERole role) {
            return new FactionSnapshot(
                    role.isInnocent(),
                    role.canUseKiller(),
                    role.isNeutrals(),
                    role.isVigilanteTeam(),
                    role.isNeutralForKiller(),
                    role.isNeutralForInnocent(),
                    role.canSeeTeammateKillerRole());
        }

        /** 是否走「独立中立胜」口径（非好人、非杀手队存活计数）。 */
        public boolean independentWin() {
            if (innocent && !neutrals) {
                return false;
            }
            if (!innocent && canUseKiller && !neutrals && !neutralForKiller) {
                return false;
            }
            if (neutralForKiller) {
                return false;
            }
            return neutrals || (!innocent && !canUseKiller);
        }

        public boolean killerAligned() {
            return !innocent && (canUseKiller || neutralForKiller);
        }

        public boolean innocentAligned() {
            return innocent && !neutrals;
        }
    }

    private static final List<FactionSnapshot> DEFAULTS = new ArrayList<>();
    private static boolean defaultsCaptured;

    private static boolean active;
    private static @Nullable UUID leaderId;
    private static @Nullable FactionSnapshot current;
    private static @Nullable SRERole leaderRole;

    private AndersonFactionFollow() {
    }

    public static boolean isActive() {
        return active;
    }

    public static @Nullable UUID leaderId() {
        return leaderId;
    }

    public static @Nullable FactionSnapshot current() {
        return current;
    }

    public static @Nullable SRERole leaderRole() {
        return leaderRole;
    }

    public static boolean isIndependentWinFollow() {
        return active && current != null && current.independentWin();
    }

    public static void captureDefaultsIfNeeded() {
        if (defaultsCaptured) {
            return;
        }
        DEFAULTS.clear();
        for (SRERole role : unitRoles()) {
            if (role != null) {
                DEFAULTS.add(FactionSnapshot.from(role));
            }
        }
        defaultsCaptured = !DEFAULTS.isEmpty();
    }

    public static void clearAndRestore() {
        active = false;
        leaderId = null;
        current = null;
        leaderRole = null;
        restoreDefaults();
    }

    public static void restoreDefaults() {
        if (!defaultsCaptured) {
            return;
        }
        List<SRERole> roles = unitRoles();
        int n = Math.min(roles.size(), DEFAULTS.size());
        for (int i = 0; i < n; i++) {
            SRERole role = roles.get(i);
            if (role != null) {
                applyTo(role, DEFAULTS.get(i));
            }
        }
    }

    /**
     * 将员工新职业的阵营复制到所有安德森单位职业模板上。
     */
    public static void followLeader(ServerPlayer leader, SRERole newRole) {
        if (leader == null || newRole == null) {
            return;
        }
        if (newRole.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID)) {
            clearAndRestore();
            return;
        }
        captureDefaultsIfNeeded();
        FactionSnapshot snap = FactionSnapshot.from(newRole);
        active = true;
        leaderId = leader.getUUID();
        current = snap;
        leaderRole = newRole;
        for (SRERole unit : unitRoles()) {
            if (unit != null) {
                applyTo(unit, snap);
            }
        }
    }

    public static void applyTo(SRERole role, FactionSnapshot snap) {
        if (role == null || snap == null) {
            return;
        }
        // 先清偏置，再按快照写入，避免 setNeutralForKiller 强行改 neutrals 的顺序问题
        role.setNeutralForKiller(false);
        role.setNeutralForInnocent(false);
        role.setInnocent(snap.innocent());
        role.setCanUseKiller(snap.canUseKiller());
        role.setVigilanteTeam(snap.vigilanteTeam());
        role.setNeutrals(snap.neutrals());
        role.setNeutralForKiller(snap.neutralForKiller());
        role.setNeutralForInnocent(snap.neutralForInnocent());
        role.setCanSeeTeammateKillerRole(snap.canSeeTeammateKiller());
    }

    /** 潜伏机器人 / 猎鹰职业模板（不含员工本体）。 */
    public static List<SRERole> unitRoles() {
        List<SRERole> list = new ArrayList<>(6);
        if (QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT != null) {
            list.add(QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT);
        }
        list.addAll(FalconSquad.members());
        return list;
    }

    public static boolean isAndersonUnitPlayer(SREGameWorldComponent game, ServerPlayer player) {
        if (game == null || player == null) {
            return false;
        }
        if (AndersonLurkingDisguiseTracker.isActivated(player)) {
            return true;
        }
        SRERole role = game.getRole(player);
        return FalconSquad.isMember(role)
                || (QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT != null
                && game.isRole(player, QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT));
    }

    public static boolean hasAliveAndersonUnit(ServerLevel level, SREGameWorldComponent game) {
        for (ServerPlayer player : level.players()) {
            if (PlayerParticipation.isActive(player) && isAndersonUnitPlayer(game, player)) {
                return true;
            }
        }
        return false;
    }

    public static @Nullable ServerPlayer findLeader(ServerLevel level) {
        if (leaderId == null) {
            return null;
        }
        for (ServerPlayer player : level.players()) {
            if (player.getUUID().equals(leaderId) && PlayerParticipation.isActive(player)) {
                return player;
            }
        }
        return null;
    }
}
