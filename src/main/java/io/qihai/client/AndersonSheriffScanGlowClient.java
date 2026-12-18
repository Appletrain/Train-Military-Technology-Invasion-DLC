package io.qihai.client;

import io.qihai.register.QihaiRoles;
import io.qihai.role.AndersonEmployeeRoleData;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.event.client.CommonInstinctEvents;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 员工附近扫描命中的警长：仅员工客户端高亮 1 秒。
 * 走 {@link CommonInstinctEvents#ALIVE_COMMON_BEFORE_EVENT}，避免被「无直觉」挡住。
 */
public final class AndersonSheriffScanGlowClient {

    private static long highlightEndGameTime;
    private static final Set<UUID> glowing = new HashSet<>();

    private AndersonSheriffScanGlowClient() {
    }

    public static void register() {
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register(AndersonSheriffScanGlowClient::highlight);
    }

    public static void apply(long ignoredEndGameTime, List<UUID> playerIds) {
        glowing.clear();
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || playerIds == null || playerIds.isEmpty()) {
            highlightEndGameTime = 0L;
            return;
        }
        highlightEndGameTime = client.level.getGameTime() + AndersonEmployeeRoleData.SCAN_GLOW_TICKS;
        glowing.addAll(playerIds);
    }

    public static void clear() {
        highlightEndGameTime = 0L;
        glowing.clear();
    }

    public static boolean isGlowing(UUID playerId) {
        if (playerId == null || glowing.isEmpty() || highlightEndGameTime <= 0L) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.level.getGameTime() >= highlightEndGameTime) {
            return false;
        }
        return glowing.contains(playerId);
    }

    private static TrueFalseAndCustomResult<Integer> highlight(
            LocalPlayer self, net.minecraft.world.entity.Entity target, boolean hasInstinct) {
        if (self == null || !(target instanceof Player other) || other == self) {
            return TrueFalseAndCustomResult.pass();
        }
        if (RoleClient.game() == null
                || !RoleClient.game().isRole(self, QihaiRoles.ANDERSON_EMPLOYEE)) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!isGlowing(other.getUUID())) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!PlayerParticipation.isActive(other)) {
            return TrueFalseAndCustomResult.pass();
        }
        return TrueFalseAndCustomResult.custom(AndersonInstinctRegister.EMPLOYEE_BODY_CYAN);
    }
}
