package io.qihai.content.item;

import io.qihai.content.combat.WeaponHealthTracker;
import io.qihai.content.entity.TrainingDummyFakePlayer;
import io.qihai.role.PlayerModifierClear;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.harpymodloader.events.ModdedRoleRemoved;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 真实玩家离开训练场时：清空背包、状态、药水与身份。
 * 真实对局进行中不清理，避免误清正式身份。
 */
public final class TrainingGroundExitCleanup {

    private static final Set<UUID> INSIDE = ConcurrentHashMap.newKeySet();

    private TrainingGroundExitCleanup() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(TrainingGroundExitCleanup::tick);
    }

    public static void clearTracking(UUID playerId) {
        if (playerId != null) {
            INSIDE.remove(playerId);
        }
    }

    public static void clearAll() {
        INSIDE.clear();
    }

    private static void tick(MinecraftServer server) {
        // Still process the first tick after deactivation for anyone awaiting exit cleanup.
        if (INSIDE.isEmpty() && TrainingGroundZone.getServerActive() == null) {
            return;
        }
        Set<UUID> seen = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player instanceof TrainingDummyFakePlayer) {
                continue;
            }
            UUID id = player.getUUID();
            seen.add(id);
            boolean nowInside = TrainingGroundZone.isInsideSimulatedGame(player);
            if (nowInside) {
                INSIDE.add(id);
                continue;
            }
            if (INSIDE.remove(id)) {
                // 区内切创造再离开时不清理，避免误清创造背包
                if (!player.isCreative()) {
                    cleanupOnExit(player);
                }
            }
        }
        // 离线玩家不再跟踪
        INSIDE.removeIf(id -> !seen.contains(id));
    }

    private static void cleanupOnExit(ServerPlayer player) {
        if (player == null || player.level() == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        // 正式对局进行中：离开训练框不清身份/背包
        if (game != null && game.isRunning()) {
            return;
        }

        TrainingGroundRespawn.clear(player.getUUID());

        SRERole oldRole = game != null ? game.getRole(player) : null;
        if (oldRole != null) {
            ModdedRoleRemoved.EVENT.invoker().removeModdedRole(player, oldRole);
            game.removeRole(player);
        }

        PlayerModifierClear.clearAll(player);
        GameUtils.resetPlayer(player);

        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        if (ability != null) {
            ability.clear();
        }
        WeaponHealthTracker.clearFor(player);

        player.displayClientMessage(Component.translatable(
                "message.qihai.training_ground.exit_cleared"), true);
    }
}
