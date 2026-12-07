package io.qihai.role.falcon;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 猎鹰远程链接响应窗口：仅安德森员工召唤时开放；
 * 引导期间死亡玩家可按 G 响应，结束后从响应者中挑选复活。
 */
public final class FalconRemoteLinkTracker {

    private static boolean open;
    private static @Nullable UUID summonerId;
    private static final Set<UUID> RESPONDERS = new LinkedHashSet<>();

    private FalconRemoteLinkTracker() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(level -> clear());
        OnGameEnd.EVENT.register((level, game) -> clear());
    }

    public static void clear() {
        open = false;
        summonerId = null;
        RESPONDERS.clear();
    }

    /**
     * 引导开始：仅当召唤者为安德森员工时打开响应窗口并清空上轮响应。
     * 潜伏机器人等其它来源不会打开可响应链接。
     */
    public static void open(ServerPlayer summoner) {
        clear();
        if (summoner == null || !isAndersonEmployeeSummoner(summoner)) {
            return;
        }
        open = true;
        summonerId = summoner.getUUID();
    }

    public static boolean isOpen() {
        return open;
    }

    /** 当前链接是否由安德森员工开启且仍有效。 */
    public static boolean isAndersonEmployeeLinkOpen() {
        return open && summonerId != null;
    }

    public static @Nullable UUID summonerId() {
        return summonerId;
    }

    /**
     * @return true 若新登记成功；false 若窗口未开、已响应或不可响应
     */
    public static boolean tryRespond(ServerPlayer player) {
        if (!isAndersonEmployeeLinkOpen() || player == null) {
            return false;
        }
        return RESPONDERS.add(player.getUUID());
    }

    /** 召唤者是否为安德森员工（按当前职业判定）。 */
    public static boolean isAndersonEmployeeSummoner(ServerPlayer summoner) {
        if (summoner == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(summoner.level());
        if (game == null) {
            return false;
        }
        SRERole role = game.getRole(summoner);
        return role != null && role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID);
    }

    public static boolean hasResponded(UUID playerId) {
        return playerId != null && RESPONDERS.contains(playerId);
    }

    public static int responderCount() {
        return RESPONDERS.size();
    }

    /** 仍在线的响应者（保持响应顺序）。 */
    public static List<ServerPlayer> onlineResponders(ServerLevel level) {
        List<ServerPlayer> list = new ArrayList<>();
        if (level == null || level.getServer() == null) {
            return list;
        }
        for (UUID id : RESPONDERS) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null) {
                list.add(p);
            }
        }
        return list;
    }
}
