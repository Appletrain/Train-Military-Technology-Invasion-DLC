package io.qihai.content.item;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * 训练场编辑两点框选：服务端共享一份，客户端经 S2C 同步后所有手持编辑工具者可见。
 */
public final class TrainingGroundEditSelection {

    public record State(
            ResourceKey<Level> dimension,
            @Nullable BlockPos pos1,
            @Nullable BlockPos pos2
    ) {
        public boolean isEmpty() {
            return pos1 == null && pos2 == null;
        }

        @Nullable
        public AABB toAabb() {
            if (pos1 == null && pos2 == null) {
                return null;
            }
            BlockPos a = pos1 != null ? pos1 : pos2;
            BlockPos b = pos2 != null ? pos2 : pos1;
            int minX = Math.min(a.getX(), b.getX());
            int minY = Math.min(a.getY(), b.getY());
            int minZ = Math.min(a.getZ(), b.getZ());
            int maxX = Math.max(a.getX(), b.getX()) + 1;
            int maxY = Math.max(a.getY(), b.getY()) + 1;
            int maxZ = Math.max(a.getZ(), b.getZ()) + 1;
            return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
        }

        public int volumeBlocks() {
            if (pos1 == null || pos2 == null) {
                return pos1 != null || pos2 != null ? 1 : 0;
            }
            int dx = Math.abs(pos1.getX() - pos2.getX()) + 1;
            int dy = Math.abs(pos1.getY() - pos2.getY()) + 1;
            int dz = Math.abs(pos1.getZ() - pos2.getZ()) + 1;
            return dx * dy * dz;
        }
    }

    @Nullable
    private static State sharedServer;
    @Nullable
    private static State clientState;

    private TrainingGroundEditSelection() {
    }

    public static void clearClient() {
        clientState = null;
    }

    public static void clearServer() {
        sharedServer = null;
    }

    public static void applyClientSync(State state) {
        clientState = state;
    }

    @Nullable
    public static State getClient() {
        return clientState;
    }

    @Nullable
    public static State getSharedServer() {
        return sharedServer;
    }

    @Nullable
    public static State get(Player player) {
        if (player == null) {
            return null;
        }
        if (player.level().isClientSide) {
            return clientState;
        }
        return sharedServer;
    }

    public static State setPos1(Player player, BlockPos pos) {
        return update(player, true, pos.immutable());
    }

    public static State setPos2(Player player, BlockPos pos) {
        return update(player, false, pos.immutable());
    }

    private static State update(Player player, boolean first, BlockPos pos) {
        ResourceKey<Level> dim = player.level().dimension();
        State prev = get(player);
        BlockPos p1 = first ? pos : (prev != null && sameDim(prev, dim) ? prev.pos1() : null);
        BlockPos p2 = first ? (prev != null && sameDim(prev, dim) ? prev.pos2() : null) : pos;
        if (prev != null && !sameDim(prev, dim)) {
            p1 = first ? pos : null;
            p2 = first ? null : pos;
        }
        State next = new State(dim, p1, p2);
        if (player.level().isClientSide) {
            clientState = next;
        } else {
            sharedServer = next;
        }
        return next;
    }

    private static boolean sameDim(State state, ResourceKey<Level> dim) {
        return state != null && state.dimension() != null && state.dimension().equals(dim);
    }

    public static void clear(Player player) {
        if (player == null) {
            return;
        }
        if (player.level().isClientSide) {
            clientState = null;
        } else {
            sharedServer = null;
        }
    }
}
