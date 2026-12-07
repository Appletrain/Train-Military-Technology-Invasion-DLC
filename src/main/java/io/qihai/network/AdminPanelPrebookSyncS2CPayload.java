package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelPrebookSavedData;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 同步局外预定名单与对局是否进行中。 */
public record AdminPanelPrebookSyncS2CPayload(
        boolean gameRunning,
        List<Entry> entries,
        List<Entry> modifiers
) implements CustomPacketPayload {

    public record Entry(String playerName, String roleId) {
    }

    public static final Type<AdminPanelPrebookSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_prebook_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelPrebookSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeBoolean(payload.gameRunning());
                        writeEntries(buf, payload.entries());
                        writeEntries(buf, payload.modifiers());
                    },
                    buf -> new AdminPanelPrebookSyncS2CPayload(
                            buf.readBoolean(), readEntries(buf), readEntries(buf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void sendTo(ServerPlayer viewer) {
        boolean running = GameUtils.isGameRunning(viewer.level());
        List<Entry> entries = new ArrayList<>();
        List<Entry> modifiers = new ArrayList<>();
        AdminPanelPrebookSavedData data = AdminPanelPrebookSavedData.get(viewer.server);
        for (Map.Entry<String, ResourceLocation> e : data.bookings().entrySet()) {
            entries.add(new Entry(e.getKey(), e.getValue().toString()));
        }
        for (Map.Entry<String, ResourceLocation> e : data.modifiers().entrySet()) {
            modifiers.add(new Entry(e.getKey(), e.getValue().toString()));
        }
        ServerPlayNetworking.send(viewer, new AdminPanelPrebookSyncS2CPayload(running, entries, modifiers));
    }

    public Map<String, ResourceLocation> toBookingMap() {
        return toMap(entries);
    }

    public Map<String, ResourceLocation> toModifierMap() {
        return toMap(modifiers);
    }

    private static void writeEntries(FriendlyByteBuf buf, List<Entry> entries) {
        List<Entry> list = entries == null ? List.of() : entries;
        buf.writeVarInt(list.size());
        for (Entry e : list) {
            buf.writeUtf(e.playerName());
            buf.writeUtf(e.roleId());
        }
    }

    private static List<Entry> readEntries(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<Entry> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(new Entry(buf.readUtf(), buf.readUtf()));
        }
        return list;
    }

    private static Map<String, ResourceLocation> toMap(List<Entry> entries) {
        Map<String, ResourceLocation> map = new HashMap<>();
        if (entries == null) {
            return map;
        }
        for (Entry e : entries) {
            if (e.roleId() == null || e.roleId().isBlank()) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(e.roleId());
            if (id != null) {
                map.put(e.playerName(), id);
            }
        }
        return map;
    }
}
