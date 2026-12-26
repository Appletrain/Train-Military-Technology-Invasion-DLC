package io.qihai.content.item;

import io.qihai.network.TrainingGroundEditSyncS2CPayload;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * 训练场框选激活区：仅在非真实对局期间模拟「已开局」（技能可用 + 对局中判定）。
 * 真实对局开局/结束/关服时自动停用并同步清空，绝不覆盖正式对局的保护时间与技能开关。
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
    private static boolean lifecycleRegistered;

    private TrainingGroundZone() {
    }

    public static void registerLifecycle() {
        if (lifecycleRegistered) {
            return;
        }
        lifecycleRegistered = true;
        OnGameStarted.EVENT.register(level -> deactivateForRoundTransition(level));
        OnGameEnd.EVENT.register((level, game) -> deactivateForRoundTransition(level));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> clearServerRaw());
    }

    private static void deactivateForRoundTransition(ServerLevel level) {
        boolean hadZone = serverActive != null || TrainingGroundEditSelection.getSharedServer() != null;
        clearServerRaw();
        TrainingGroundEditSelection.clearServer();
        if (hadZone && level != null && level.getServer() != null) {
            TrainingGroundEditSyncS2CPayload.broadcast(level.getServer());
        }
    }

    @Nullable
    public static Active get(@Nullable Level level) {
        if (level == null) {
            return null;
        }
        if (level.isClientSide) {
            return clientActive;
        }
        // 服务端权威检查：真实对局运行中（含跨维度主对局运行中）绝不启用训练场模拟区
        // （注意：不在客户端调用 game.isRunning() 以免与客户端 Mixin 递归）
        if (isAnyMatchRunning(level)) {
            return null;
        }
        return serverActive;
    }

    public static boolean isRestingInMatch(@Nullable Entity entity) {
        if (!(entity instanceof ServerPlayer sp)) {
            return false;
        }
        if (!FabricLoader.getInstance().isModLoaded("habitrain_core")) {
            return false;
        }
        return CoreRestStateBridge.isResting(sp);
    }

    private static boolean isAnyMatchRunning(Level level) {
        SREGameWorldComponent localGame = SREGameWorldComponent.KEY.getNullable(level);
        if (localGame != null && localGame.isRunning()) {
            return true;
        }
        MinecraftServer server = level.getServer();
        if (server != null) {
            for (ServerLevel other : server.getAllLevels()) {
                if (other == level) {
                    continue;
                }
                SREGameWorldComponent otherGame = SREGameWorldComponent.KEY.getNullable(other);
                if (otherGame != null && otherGame.isRunning()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final class CoreRestStateBridge {
        private static boolean isResting(ServerPlayer player) {
            return com.habitrain.core.api.MatchRestStateApi.isResting(player);
        }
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
        if (entity instanceof Player player && player.isCreative()) {
            return false;
        }
        if (isRestingInMatch(entity)) {
            return false;
        }
        Active active = get(entity.level());
        return active != null && active.contains(entity);
    }

    public static boolean isInsideSimulatedGame(@Nullable Player player) {
        return isInsideSimulatedGame((Entity) player);
    }

    /** 几何判定：是否在激活框内（含创造；无框或真实对局中则 false）。 */
    public static boolean isSpatiallyInside(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        Active active = get(entity.level());
        return active != null && active.contains(entity);
    }

    /**
     * 训练场隔离：源与目标分处框内/框外时不可互相影响。
     * 无激活区、真实对局运行中、或缺一方时放行。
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

    /** 用完整两点框选激活；未完成或真实对局进行中则忽略。 */
    public static boolean activateFromSelection(Level level, TrainingGroundEditSelection.State state) {
        if (level == null || state == null || state.pos1() == null || state.pos2() == null) {
            return false;
        }
        if (!level.isClientSide) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.getNullable(level);
            if (game != null && game.isRunning()) {
                return false;
            }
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
        ServerLevel owner = level.getServer().getLevel(next.dimension());
        if (owner == null || isAnyMatchRunning(owner)) {
            return false;
        }
        if (serverActive != null) {
            TrainingGroundRespawn.clearAll();
            if (!serverActive.dimension().equals(next.dimension())) {
                restoreSkillsIfBoosted(level.getServer());
            }
        }
        serverActive = next;
        boostSkillsIfNeeded(owner);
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
        restoreSkillsIfBoosted(level.getServer());
        clearServerRaw();
    }

    public static void clearServerRaw() {
        TrainingGroundRespawn.clearAll();
        serverActive = null;
        serverBoostedSkills = false;
        serverPrevSkillAvailable = false;
    }

    public static void clearClient() {
        clientActive = null;
    }

    private static void boostSkillsIfNeeded(ServerLevel level) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.getNullable(level);
        if (game == null || game.isRunning()) {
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

    private static void restoreSkillsIfBoosted(MinecraftServer server) {
        if (!serverBoostedSkills || serverActive == null) {
            return;
        }
        serverBoostedSkills = false;
        ServerLevel owner = server.getLevel(serverActive.dimension());
        if (owner == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.getNullable(owner);
        if (game == null || game.isRunning()) {
            return;
        }
        if (serverPrevSkillAvailable) {
            game.enableSkillsAndSync();
        } else {
            game.disableSkillsAndSync();
        }
    }
}

