package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.role.AndersonLurkingDisguiseTracker;
import io.wifi.starrailexpress.SRE;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 同步潜伏伪装机器人的伪装身份与激活状态，供旁观准星 HUD 使用。
 */
public record AndersonLurkingDisguiseSyncS2CPayload(List<Entry> entries) implements CustomPacketPayload {

    public static final Type<AndersonLurkingDisguiseSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "lurking_disguise_sync"));
    public static final StreamCodec<FriendlyByteBuf, AndersonLurkingDisguiseSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeVarInt(payload.entries().size());
                        for (Entry entry : payload.entries()) {
                            UUIDUtil.STREAM_CODEC.encode(buf, entry.playerId());
                            buf.writeBoolean(entry.disguiseRoleId() != null);
                            if (entry.disguiseRoleId() != null) {
                                ResourceLocation.STREAM_CODEC.encode(buf, entry.disguiseRoleId());
                            }
                            buf.writeBoolean(entry.activated());
                        }
                    },
                    buf -> {
                        int size = buf.readVarInt();
                        List<Entry> list = new ArrayList<>(size);
                        for (int i = 0; i < size; i++) {
                            UUID id = UUIDUtil.STREAM_CODEC.decode(buf);
                            ResourceLocation disguise = buf.readBoolean()
                                    ? ResourceLocation.STREAM_CODEC.decode(buf)
                                    : null;
                            boolean activated = buf.readBoolean();
                            list.add(new Entry(id, disguise, activated));
                        }
                        return new AndersonLurkingDisguiseSyncS2CPayload(list);
                    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void syncAll() {
        MinecraftServer server = SRE.SERVER;
        if (server == null) {
            return;
        }
        AndersonLurkingDisguiseSyncS2CPayload payload = fromTracker();
        for (ServerPlayer player : PlayerLookup.all(server)) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public static void sendTo(ServerPlayer player) {
        if (player != null) {
            ServerPlayNetworking.send(player, fromTracker());
        }
    }

    private static AndersonLurkingDisguiseSyncS2CPayload fromTracker() {
        List<Entry> entries = new ArrayList<>();
        for (AndersonLurkingDisguiseTracker.Snapshot snapshot : AndersonLurkingDisguiseTracker.snapshots()) {
            entries.add(new Entry(snapshot.playerId(), snapshot.disguiseRoleId(), snapshot.activated()));
        }
        return new AndersonLurkingDisguiseSyncS2CPayload(entries);
    }

    public record Entry(UUID playerId, ResourceLocation disguiseRoleId, boolean activated) {
    }
}
