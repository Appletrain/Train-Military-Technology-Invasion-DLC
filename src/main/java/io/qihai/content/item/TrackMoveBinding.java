package io.qihai.content.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「轨道移动」绑定与铺轨路径（玩家 → 假人；假人 → 绑定期间放下的轨道点）。
 */
public final class TrackMoveBinding {

    public static final String DISPLAY_TAG = "qihai_track_move";

    public record TrackNode(BlockPos pos, UUID displayId) {
    }

    public static final class PathState {
        public final UUID ownerPlayerId;
        public final UUID dummyId;
        public final List<TrackNode> nodes = new ArrayList<>();
        /** 当前目标轨道下标。 */
        public int index;

        PathState(UUID ownerPlayerId, UUID dummyId) {
            this.ownerPlayerId = ownerPlayerId;
            this.dummyId = dummyId;
        }
    }

    private static final Map<UUID, UUID> PLAYER_TO_DUMMY = new ConcurrentHashMap<>();
    private static final Map<UUID, PathState> BY_DUMMY = new ConcurrentHashMap<>();

    private TrackMoveBinding() {
    }

    @Nullable
    public static UUID getBoundDummy(@Nullable UUID playerId) {
        if (playerId == null) {
            return null;
        }
        return PLAYER_TO_DUMMY.get(playerId);
    }

    public static boolean isBoundTo(@Nullable UUID playerId, @Nullable UUID dummyId) {
        if (playerId == null || dummyId == null) {
            return false;
        }
        return dummyId.equals(PLAYER_TO_DUMMY.get(playerId));
    }

    public static void bind(UUID playerId, UUID dummyId) {
        if (playerId == null || dummyId == null) {
            return;
        }
        UUID previous = PLAYER_TO_DUMMY.put(playerId, dummyId);
        if (previous != null && !previous.equals(dummyId)) {
            clearPath(previous);
        }
        // 同一假人只保留一名绑定者
        PLAYER_TO_DUMMY.entrySet().removeIf(e ->
                dummyId.equals(e.getValue()) && !playerId.equals(e.getKey()));
        clearPath(dummyId);
        BY_DUMMY.put(dummyId, new PathState(playerId, dummyId));
    }

    public static void unbind(@Nullable UUID playerId) {
        if (playerId == null) {
            return;
        }
        UUID dummyId = PLAYER_TO_DUMMY.remove(playerId);
        if (dummyId != null) {
            clearPath(dummyId);
        }
    }

    /** 假人被移除时清掉绑定与路径。 */
    public static void clearDummy(@Nullable UUID dummyId) {
        if (dummyId == null) {
            return;
        }
        PLAYER_TO_DUMMY.entrySet().removeIf(e -> dummyId.equals(e.getValue()));
        clearPath(dummyId);
    }

    @Nullable
    public static PathState getPath(@Nullable UUID dummyId) {
        if (dummyId == null) {
            return null;
        }
        return BY_DUMMY.get(dummyId);
    }

    public static Iterable<PathState> paths() {
        return BY_DUMMY.values();
    }

    public static boolean addTrack(UUID playerId, ServerLevel level, BlockPos placePos) {
        UUID dummyId = getBoundDummy(playerId);
        if (dummyId == null || level == null || placePos == null) {
            return false;
        }
        PathState path = BY_DUMMY.get(dummyId);
        if (path == null || !playerId.equals(path.ownerPlayerId)) {
            return false;
        }
        BlockPos immutable = placePos.immutable();
        for (TrackNode node : path.nodes) {
            if (node.pos().equals(immutable)) {
                return false;
            }
        }
        UUID displayId = TrackMoveVisuals.spawn(level, immutable);
        path.nodes.add(new TrackNode(immutable, displayId));
        return true;
    }

    public static void clearPath(@Nullable UUID dummyId) {
        if (dummyId == null) {
            return;
        }
        PathState path = BY_DUMMY.remove(dummyId);
        if (path == null) {
            return;
        }
        discardDisplays(path);
        path.nodes.clear();
        path.index = 0;
    }

    private static void discardDisplays(PathState path) {
        if (path == null || path.nodes.isEmpty()) {
            return;
        }
        // 显示实体可能已跨维度；按 UUID 在各世界查找成本高，节点创建时同世界即可
        for (TrackNode node : path.nodes) {
            TrackMoveVisuals.discard(node.displayId());
        }
    }

    /** 供视觉层登记/查找。 */
    static void forgetDisplay(@Nullable UUID displayId) {
        if (displayId == null) {
            return;
        }
        for (PathState path : BY_DUMMY.values()) {
            Iterator<TrackNode> it = path.nodes.iterator();
            while (it.hasNext()) {
                if (displayId.equals(it.next().displayId())) {
                    it.remove();
                }
            }
        }
    }

    public static void clearAll(@Nullable MinecraftServer server) {
        PLAYER_TO_DUMMY.clear();
        for (PathState path : new ArrayList<>(BY_DUMMY.values())) {
            for (TrackNode node : path.nodes) {
                TrackMoveVisuals.discard(server, node.displayId());
            }
            path.nodes.clear();
        }
        BY_DUMMY.clear();
        TrackMoveVisuals.clearAll(server);
    }
}
