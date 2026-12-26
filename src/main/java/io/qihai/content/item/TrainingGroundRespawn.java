package io.qihai.content.item;

import io.qihai.content.entity.TrainingDummyFakePlayer;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 训练场内死亡自动复活：真实玩家 3 秒，训练假人 5 秒。
 */
public final class TrainingGroundRespawn {

    public static final int PLAYER_DELAY_TICKS = 3 * 20;
    public static final int DUMMY_DELAY_TICKS = 5 * 20;

    private record Pending(
            TrainingGroundZone.Active zone,
            Vec3 pos,
            float yRot,
            float xRot,
            int ticksLeft,
            boolean dummy
    ) {
    }

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    private TrainingGroundRespawn() {
    }

    public static void register() {
        OnPlayerDeath.EVENT.register((player, deathReason) -> {
            if (player instanceof ServerPlayer sp) {
                trySchedule(sp);
            }
        });
        // 非 GameUtils 路径的原版死亡（假人 die / 坠落等）
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer sp
                    && !(sp instanceof TrainingDummyFakePlayer)
                    && TrainingGroundZone.isInsideSimulatedGame(sp)) {
                trySchedule(sp);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(TrainingGroundRespawn::tick);
    }

    /** 假人在训练场内走自定义死亡时直接调用。 */
    public static void scheduleDummy(TrainingDummyFakePlayer dummy) {
        if (dummy == null) {
            return;
        }
        putPending(dummy, DUMMY_DELAY_TICKS, true);
    }

    private static void trySchedule(ServerPlayer player) {
        if (player == null
                || TrainingGroundZone.isRestingInMatch(player)
                || !TrainingGroundZone.isInsideSimulatedGame(player)) {
            return;
        }
        boolean dummy = player instanceof TrainingDummyFakePlayer;
        putPending(player, dummy ? DUMMY_DELAY_TICKS : PLAYER_DELAY_TICKS, dummy);
    }

    private static void putPending(ServerPlayer player, int delayTicks, boolean dummy) {
        TrainingGroundZone.Active zone = TrainingGroundZone.get(player.level());
        if (zone == null || !zone.contains(player)) {
            return;
        }
        PENDING.put(player.getUUID(), new Pending(
                zone,
                player.position(),
                player.getYRot(),
                player.getXRot(),
                delayTicks,
                dummy));
        int seconds = Math.max(1, delayTicks / 20);
        player.displayClientMessage(Component.translatable(
                "message.qihai.training_ground.respawn_in", seconds), true);
    }

    private static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Pending> entry = it.next();
            Pending next = entry.getValue();
            int left = next.ticksLeft() - 1;
            if (left > 0) {
                entry.setValue(new Pending(
                        next.zone(), next.pos(), next.yRot(), next.xRot(), left, next.dummy()));
                continue;
            }
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            revive(player, next);
        }
    }

    private static void revive(ServerPlayer player, Pending pending) {
        // 绝不复活处于真实对局休息区的已淘汰玩家，也不在真实对局运行中触发训练场复活，
        // 避免覆盖 EliminatedRestAreaService 状态把亡者带回局内。
        // 即使重新框选的坐标相同，旧区域的复活也不能带到新区。
        if (pending.zone() != TrainingGroundZone.get(player.level())
                || !pending.zone().dimension().equals(player.level().dimension())
                || (!pending.dummy() && TrainingGroundZone.isRestingInMatch(player))) {
            return;
        }
        Vec3 pos = pending.pos();
        GameUtils.revivePlayer(player, pos.x, pos.y, pos.z);
        player.setHealth(player.getMaxHealth());
        player.setYRot(pending.yRot());
        player.setXRot(pending.xRot());
        if (pending.dummy()) {
            player.setGameMode(GameType.SURVIVAL);
        }
        PlayerBodyEntity body = GameUtils.findPlayerBodyEntity(player);
        if (body != null) {
            body.discard();
        }
        player.displayClientMessage(Component.translatable(
                "message.qihai.training_ground.respawned"), true);
    }

    public static void clear(UUID playerId) {
        if (playerId != null) {
            PENDING.remove(playerId);
        }
    }

    public static void clearAll() {
        PENDING.clear();
    }
}
