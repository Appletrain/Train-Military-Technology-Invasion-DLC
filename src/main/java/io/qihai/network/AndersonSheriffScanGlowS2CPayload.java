package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 员工附近扫描命中警长：同步高亮结束时间与目标 UUID（仅发给该员工）。
 */
public record AndersonSheriffScanGlowS2CPayload(long highlightEndGameTime, List<UUID> playerIds)
        implements CustomPacketPayload {

    public static final Type<AndersonSheriffScanGlowS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "anderson_sheriff_scan_glow"));
    public static final StreamCodec<FriendlyByteBuf, AndersonSheriffScanGlowS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeVarLong(payload.highlightEndGameTime());
                        List<UUID> ids = payload.playerIds();
                        buf.writeVarInt(ids.size());
                        for (UUID id : ids) {
                            UUIDUtil.STREAM_CODEC.encode(buf, id);
                        }
                    },
                    buf -> {
                        long end = buf.readVarLong();
                        int size = buf.readVarInt();
                        List<UUID> ids = new ArrayList<>(size);
                        for (int i = 0; i < size; i++) {
                            ids.add(UUIDUtil.STREAM_CODEC.decode(buf));
                        }
                        return new AndersonSheriffScanGlowS2CPayload(end, ids);
                    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void sendTo(ServerPlayer viewer, long highlightEndGameTime, List<UUID> playerIds) {
        if (viewer == null) {
            return;
        }
        ServerPlayNetworking.send(viewer, new AndersonSheriffScanGlowS2CPayload(
                highlightEndGameTime, List.copyOf(playerIds)));
    }
}
