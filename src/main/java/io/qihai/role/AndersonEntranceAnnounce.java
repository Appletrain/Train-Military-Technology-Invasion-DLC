package io.qihai.role;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameTrueStarted;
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
 * 本局存在安德森员工时，安全时间结束后 15 秒播放全场出场提示。
 * 三段之间间隔 2 秒。
 */
public final class AndersonEntranceAnnounce {

    /** 安全时间结束后，到第一段提示的等待。 */
    private static final int INITIAL_DELAY_TICKS = GameConstants.getInTicks(0, 15);
    /** 段与段之间的间隔。 */
    private static final int GAP_TICKS = GameConstants.getInTicks(0, 2);

    private static boolean scheduled;

    private AndersonEntranceAnnounce() {
    }

    public static void register() {
        OnGameEnd.EVENT.register((level, game) -> scheduled = false);
        OnGameTrueStarted.EVENT.register(AndersonEntranceAnnounce::onSafeTimeEnded);
    }

    private static void onSafeTimeEnded(ServerLevel level) {
        if (scheduled || !hasAndersonEmployee(level)) {
            return;
        }
        scheduled = true;
        List<Segment> segments = buildSegments();
        scheduleSegment(level, segments, 0, INITIAL_DELAY_TICKS);
    }

    private static boolean hasAndersonEmployee(ServerLevel level) {
        if (QihaiRoles.ANDERSON_EMPLOYEE == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return false;
        }
        return !game.getAllWithRole(QihaiRoles.ANDERSON_EMPLOYEE).isEmpty();
    }

    private static List<Segment> buildSegments() {
        List<Segment> list = new ArrayList<>();
        list.add(segment("message.qihai.anderson.entrance.1"));
        list.add(segment("message.qihai.anderson.entrance.2"));
        list.add(segment("message.qihai.anderson.entrance.3"));
        return list;
    }

    private static Segment segment(String key) {
        return new Segment(Component.translatable(key).withStyle(ChatFormatting.YELLOW), GAP_TICKS);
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
            for (ServerPlayer player : level.players()) {
                BroadcastCommand.BroadcastMessage(player, segment.text());
            }
            int next = index + 1;
            if (next < segments.size()) {
                scheduleSegment(level, segments, next, segment.gapTicks());
            }
        }));
    }

    private record Segment(Component text, int gapTicks) {
    }
}
