package io.qihai.content.item;

import io.qihai.content.admin.TrainingDummyTracker;
import io.qihai.content.entity.TrainingDummyFakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * 绑定假人沿「绑定期间放下的轨道」移动：站在轨道上方，速度为正常行走速度。
 */
public final class TrackMoveDriver {

    /** 到达判定（格）。 */
    private static final double REACH = 0.25D;
    /**
     * 行走速度换算：属性默认 0.1 → 约 0.21585 格/tick（原版行走 ≈ 4.317 m/s）。
     */
    private static final double WALK_SPEED_FACTOR = 2.221D;

    private TrackMoveDriver() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(TrackMoveDriver::tick);
    }

    private static void tick(MinecraftServer server) {
        for (TrackMoveBinding.PathState path : TrackMoveBinding.paths()) {
            if (path.nodes.isEmpty()) {
                continue;
            }
            ServerPlayer found = TrainingDummyTracker.find(server, path.dummyId);
            if (!(found instanceof TrainingDummyFakePlayer dummy)) {
                continue;
            }
            step(dummy, path);
        }
    }

    private static void step(TrainingDummyFakePlayer dummy, TrackMoveBinding.PathState path) {
        if (path.index < 0 || path.index >= path.nodes.size()) {
            path.index = 0;
        }
        BlockPos block = path.nodes.get(path.index).pos();
        // 轨道上方：站在铁块顶面中心
        Vec3 target = Vec3.atBottomCenterOf(block).add(0.0D, 1.0D, 0.0D);
        Vec3 pos = dummy.position();
        Vec3 delta = target.subtract(pos);
        double dist = delta.length();
        if (dist <= REACH) {
            path.index = (path.index + 1) % path.nodes.size();
            if (path.nodes.size() == 1) {
                dummy.trackMoveTeleport(target.x, target.y, target.z, dummy.getYRot());
            }
            return;
        }

        double attr = dummy.getAttribute(Attributes.MOVEMENT_SPEED) != null
                ? dummy.getAttributeValue(Attributes.MOVEMENT_SPEED)
                : 0.1D;
        double step = Math.max(0.05D, attr * WALK_SPEED_FACTOR);
        Vec3 next;
        if (dist <= step) {
            next = target;
        } else {
            next = pos.add(delta.normalize().scale(step));
        }

        float yaw = dummy.getYRot();
        double hx = target.x - pos.x;
        double hz = target.z - pos.z;
        if (hx * hx + hz * hz > 1.0E-6) {
            yaw = (float) (Mth.atan2(hz, hx) * (180.0D / Math.PI)) - 90.0F;
        }
        dummy.trackMoveTeleport(next.x, next.y, next.z, yaw);
    }
}
