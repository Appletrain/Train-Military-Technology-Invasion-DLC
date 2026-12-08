package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.TrainingDummyTracker;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 同步当前训练人偶 id 与名字列表。 */
public record AdminPanelDummySyncS2CPayload(List<Entry> entries) implements CustomPacketPayload {

    public record Entry(UUID id, String name) {
    }

    public static final Type<AdminPanelDummySyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummySyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> QihaiNetCodecs.writeBoundedList(
                            buf, payload.entries(), QihaiNetCodecs.MAX_SMALL_LIST,
                            (b, entry) -> {
                                b.writeUUID(entry.id());
                                QihaiNetCodecs.writeUtfBounded(b, entry.name(), QihaiNetCodecs.MAX_NAME_LEN);
                            }),
                    buf -> new AdminPanelDummySyncS2CPayload(
                            QihaiNetCodecs.readBoundedList(
                                    buf, QihaiNetCodecs.MAX_SMALL_LIST,
                                    b -> new Entry(b.readUUID(), b.readUtf(QihaiNetCodecs.MAX_NAME_LEN)))));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void sendTo(ServerPlayer player, List<TrainingDummyTracker.DummyEntry> entries) {
        List<Entry> mapped = new ArrayList<>();
        if (entries != null) {
            for (TrainingDummyTracker.DummyEntry entry : entries) {
                if (entry != null && entry.id() != null && entry.name() != null && !entry.name().isBlank()) {
                    mapped.add(new Entry(entry.id(), entry.name()));
                }
            }
        }
        ServerPlayNetworking.send(player, new AdminPanelDummySyncS2CPayload(List.copyOf(mapped)));
    }
}
