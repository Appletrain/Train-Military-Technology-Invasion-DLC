package io.qihai.role.falcon;

import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.game.ServerTaskInfoClasses;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.commands.BroadcastCommand;

import java.util.ArrayList;
import java.util.List;

/**
 * 猎鹰小队召唤成功后的全场登场提示（与纵火犯 / 秉烛人相同的 Broadcast 样式）。
 * <p>
 * 成功后延迟 {@link #INITIAL_DELAY_TICKS}，再按段依次播放；
 * 每段之间间隔 5 秒。
 */
public final class FalconSquadAnnounce {

    /** 召唤成功后等待多久开始播第一段。 */
    public static final int INITIAL_DELAY_TICKS = GameConstants.getInTicks(0, 5);

    private FalconSquadAnnounce() {
    }

    /** 召唤成功后调度全场分段提示。 */
    public static void scheduleAfterSummon(ServerLevel level) {
        List<Segment> segments = buildSegments();
        if (segments.isEmpty()) {
            return;
        }
        scheduleSegment(level, segments, 0, INITIAL_DELAY_TICKS);
    }

    private static List<Segment> buildSegments() {
        int gap = GameConstants.getInTicks(0, 5);
        List<Segment> list = new ArrayList<>();
        list.add(new Segment(
                Component.translatable("message.qihai.falcon_squad.announce.1")
                        .withStyle(ChatFormatting.YELLOW),
                gap));
        list.add(new Segment(
                Component.translatable("message.qihai.falcon_squad.announce.2")
                        .withStyle(ChatFormatting.YELLOW),
                gap));
        list.add(new Segment(
                Component.translatable("message.qihai.falcon_squad.announce.3")
                        .withStyle(ChatFormatting.YELLOW),
                gap));
        return list;
    }

    private static void scheduleSegment(ServerLevel level, List<Segment> segments, int index, int delayTicks) {
        if (index >= segments.size()) {
            return;
        }
        GameUtils.serverAsynTaskLists.add(new ServerTaskInfoClasses.SchedulerTask(delayTicks, () -> {
            if (!GameUtils.isGameRunning(level)) {
                return;
            }
            Segment segment = segments.get(index);
            broadcastToAll(level, segment.text());
            int next = index + 1;
            if (next < segments.size()) {
                scheduleSegment(level, segments, next, segment.durationTicks());
            } else {
                // 登场提示全部结束后，启动非生命扫描循环
                FalconAndersonScan.scheduleAfterAnnounce(level);
            }
        }));
    }

    private static void broadcastToAll(ServerLevel level, Component text) {
        for (ServerPlayer player : level.players()) {
            BroadcastCommand.BroadcastMessage(player, text);
        }
    }

    private record Segment(Component text, int durationTicks) {
    }
}
