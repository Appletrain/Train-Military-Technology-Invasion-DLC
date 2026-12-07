package io.qihai.role;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 记录潜伏伪装机器人的真实身份、伪装身份与是否已激活。
 * <p>
 * 开局会把分配表中的机器人替换为伪装职业，因此游戏内 {@code getRole} 为伪装身份；
 * 真实身份仅保存在此处。激活后切换为真实机器人职业。
 */
public final class AndersonLurkingDisguiseTracker {

    private static final Map<UUID, ResourceLocation> TRUE_ROLE = new ConcurrentHashMap<>();
    private static final Map<UUID, ResourceLocation> DISGUISE_ROLE = new ConcurrentHashMap<>();
    private static final Set<UUID> ACTIVATED = ConcurrentHashMap.newKeySet();
    /** STOP！结束后进入「前往自激活」阶段：发放乘务员钥匙。 */
    private static final Set<UUID> STOP_AFTERMATH = ConcurrentHashMap.newKeySet();

    private AndersonLurkingDisguiseTracker() {
    }

    public static void clear() {
        TRUE_ROLE.clear();
        DISGUISE_ROLE.clear();
        ACTIVATED.clear();
        STOP_AFTERMATH.clear();
    }

    public static void record(UUID playerId, ResourceLocation trueRoleId, ResourceLocation disguiseRoleId) {
        TRUE_ROLE.put(playerId, trueRoleId);
        DISGUISE_ROLE.put(playerId, disguiseRoleId);
        ACTIVATED.remove(playerId);
        STOP_AFTERMATH.remove(playerId);
    }

    public static void markStopAftermath(UUID playerId) {
        if (playerId != null) {
            STOP_AFTERMATH.add(playerId);
        }
    }

    public static boolean hasStopAftermath(Player player) {
        return player != null && STOP_AFTERMATH.contains(player.getUUID());
    }

    public static void clearStopAftermath(UUID playerId) {
        if (playerId != null) {
            STOP_AFTERMATH.remove(playerId);
        }
    }

    public static boolean isLurkingRobot(Player player) {
        return player != null && TRUE_ROLE.containsKey(player.getUUID());
    }

    /** 尚未激活、可被安德森员工激活的潜伏机器人。 */
    public static boolean isActivatable(Player player) {
        return isLurkingRobot(player) && !isActivated(player);
    }

    /** 尚未激活的潜伏机器人 UUID（结算揭晓真实身份用）。 */
    public static Set<UUID> unactivatedIds() {
        Set<UUID> ids = new HashSet<>();
        for (UUID id : TRUE_ROLE.keySet()) {
            if (!ACTIVATED.contains(id)) {
                ids.add(id);
            }
        }
        return ids;
    }

    /** 本局是否仍有未激活的潜伏机器人。 */
    public static boolean hasActivatableRobot() {
        for (UUID id : TRUE_ROLE.keySet()) {
            if (!ACTIVATED.contains(id)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isActivated(Player player) {
        return player != null && ACTIVATED.contains(player.getUUID());
    }

    /** 本局是否已有潜伏机器人被激活（指挥权已移交）。 */
    public static boolean hasActivatedRobot() {
        return !ACTIVATED.isEmpty();
    }

    public static void markActivated(UUID playerId) {
        if (playerId != null) {
            ACTIVATED.add(playerId);
            STOP_AFTERMATH.remove(playerId);
        }
    }

    public static Optional<ResourceLocation> getTrueRoleId(Player player) {
        if (player == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(TRUE_ROLE.get(player.getUUID()));
    }

    public static Optional<ResourceLocation> getDisguiseRoleId(Player player) {
        if (player == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(DISGUISE_ROLE.get(player.getUUID()));
    }

    /** 旁观 HUD 同步用快照。 */
    public static List<Snapshot> snapshots() {
        List<Snapshot> list = new ArrayList<>();
        for (UUID id : TRUE_ROLE.keySet()) {
            list.add(new Snapshot(id, DISGUISE_ROLE.get(id), ACTIVATED.contains(id)));
        }
        return list;
    }

    public record Snapshot(UUID playerId, ResourceLocation disguiseRoleId, boolean activated) {
    }
}
