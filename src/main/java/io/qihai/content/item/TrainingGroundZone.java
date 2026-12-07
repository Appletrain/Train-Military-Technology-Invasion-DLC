package io.qihai.content.item;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * 训练场框选激活区：区内模拟「已开局」（技能可用 + 对局中判定）。
 */
public final class TrainingGroundZone {

    public record Active(
            ResourceKey<Level> dimension,
            AABB box
    ) {
        public boolean contains(Entity entity) {
            return entity != null
                    && dimension != null
                    && dimension.equals(entity.level().dimension())
                    && box != null
                    && box.contains(entity.getX(), entity.getY(), entity.getZ());
        }

        public boolean contains(Level level, double x, double y, double z) {
            return level != null
                    && dimension != null
                    && dimension.equals(level.dimension())
                    && box != null
                    && box.contains(x, y, z);
        }
    }

    @Nullable
    private static Active serverActive;
    @Nullable
    private static Active clientActive;
    /** 是否因训练场临时打开了技能开关。 */
    private static boolean serverBoostedSkills;
    private static boolean serverPrevSkillAvailable;

    private TrainingGroundZone() {
    }

    @Nullable
    public static Active get(@Nullable Level level) {
        if (level == null) {
            return null;
        }
        return level.isClientSide ? clientActive : serverActive;
    }

    @Nullable
    public static Active getServerActive() {
        return serverActive;
    }

    public static void applyClientActive(@Nullable Active active) {
        clientActive = active;
    }

    public static boolean isInsideSimulatedGame(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        // 创造模式不参与训练场模拟（对局判定 / 复活 / 离场清理等）
        if (entity instanceof Player player && player.isCreative()) {
            return false;
        }
        Active active = get(entity.level());
        return active != null && active.contains(entity);
    }

    public static boolean isInsideSimulatedGame(@Nullable Player player) {
        return isInsideSimulatedGame((Entity) player);
    }

    /** 几何判定：是否在激活框内（含创造；无框则 false）。 */
    public static boolean isSpatiallyInside(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        Active active = get(entity.level());
        return active != null && active.contains(entity);
    }

    /**
     * 训练场隔离：源与目标分处框内/框外时不可互相影响。
     * 无激活区、或缺一方时放行。
     */
    public static boolean canAffect(@Nullable Entity source, @Nullable Entity target) {
        if (source == null || target == null || source == target) {
            return true;
        }
        Active active = get(source.level());
        if (active == null) {
            active = get(target.level());
        }
        if (active == null) {
            return true;
        }
        return active.contains(source) == active.contains(target);
    }

    /** 用完整两点框选激活；未完成则忽略。 */
    public static boolean activateFromSelection(Level level, TrainingGroundEditSelection.State state) {
        if (level == null || state == null || state.pos1() == null || state.pos2() == null) {
            return false;
        }
        AABB box = state.toAabb();
        if (box == null) {
            return false;
        }
        Active next = new Active(state.dimension() != null ? state.dimension() : level.dimension(), box);
        if (level.isClientSide) {
            clientActive = next;
            return true;
        }
        serverActive = next;
        boostSkillsIfNeeded((ServerLevel) level);
        return true;
    }

    public static void clear(Level level) {
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            clientActive = null;
            return;
        }
        serverActive = null;
        restoreSkillsIfBoosted((ServerLevel) level);
    }

    public static void clearClient() {
        clientActive = null;
    }

    private static void boostSkillsIfNeeded(ServerLevel level) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return;
        }
        if (!serverBoostedSkills) {
            serverPrevSkillAvailable = game.isSkillAvailable;
            serverBoostedSkills = true;
        }
        if (!game.isSkillAvailable) {
            game.enableSkillsAndSync();
        }
    }

    private static void restoreSkillsIfBoosted(ServerLevel level) {
        if (!serverBoostedSkills) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        serverBoostedSkills = false;
        if (game == null) {
            return;
        }
        if (serverPrevSkillAvailable) {
            game.enableSkillsAndSync();
        } else if (!game.isRunning()) {
            // 真实对局未开时，关掉训练场临时打开的技能
            game.disableSkillsAndSync();
        }
    }
}
