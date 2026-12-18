package io.qihai.role.falcon;

import io.qihai.network.FalconHackVisionS2CPayload;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.contract.match.RoundTime;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.network.PacketTracker;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * 侦查「高效骇入」全局状态：全 AR 阵营 25 格透视窗口。
 */
public final class ArFalconReconVisionTracker {

    public static final int HACK_DURATION_TICKS = RoundTime.ticks(0, 10);
    public static final double HACK_SEE_RANGE = 25.0;

    private static long hackEndGameTime;

    private ArFalconReconVisionTracker() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(ArFalconReconVisionTracker::clearAndSync);
        OnGameEnd.EVENT.register((level, game) -> clearAndSync(level));
    }

    public static void clearRaw() {
        hackEndGameTime = 0;
    }

    public static void clearAndSync(ServerLevel level) {
        hackEndGameTime = 0;
        if (level == null || level.getServer() == null) {
            return;
        }
        FalconHackVisionS2CPayload packet = new FalconHackVisionS2CPayload(0L);
        for (ServerPlayer p : PlayerLookup.all(level.getServer())) {
            PacketTracker.sendToClient(p, packet);
        }
    }

    public static boolean isHackActive(ServerLevel level) {
        return level != null && hackEndGameTime > 0 && level.getGameTime() < hackEndGameTime;
    }

    public static long getHackEndGameTime() {
        return hackEndGameTime;
    }

    /** @return true 若成功开启 */
    public static boolean tryActivateHack(ServerPlayer recon) {
        ServerLevel level = recon.serverLevel();
        if (isHackActive(level)) {
            recon.displayClientMessage(
                    Component.translatable("message.qihai.recon.hack_busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        hackEndGameTime = level.getGameTime() + HACK_DURATION_TICKS;
        FalconHackVisionS2CPayload packet = new FalconHackVisionS2CPayload(hackEndGameTime);
        for (ServerPlayer p : PlayerLookup.all(level.getServer())) {
            PacketTracker.sendToClient(p, packet);
        }

        Component announce = Component.translatable("message.qihai.recon.hack_activated",
                        HACK_DURATION_TICKS / 20)
                .withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : level.players()) {
            if (isFalconMember(p)) {
                p.displayClientMessage(announce, true);
            }
        }
        return true;
    }

    public static boolean isFalconMember(ServerPlayer player) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null) {
            return false;
        }
        return FalconSquad.isMember(game.getRole(player));
    }

    /** 是否仍有存活的侦查（被动互透条件）。 */
    public static boolean hasLivingRecon(ServerLevel level) {
        if (level == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return false;
        }
        for (ServerPlayer p : level.players()) {
            if (!PlayerParticipation.isActive(p)) {
                continue;
            }
            if (game.isRole(p, io.qihai.register.QihaiRoles.AR_FALCON_RECON)) {
                return true;
            }
        }
        return false;
    }
}
