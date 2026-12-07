package io.qihai.network;

import io.qihai.QihaiMod;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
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

/**
 * 同步对局状态与在线玩家当前职业（供管理面板「更改身份」页使用）。
 */
public record AdminPanelRoleSyncS2CPayload(
        boolean gameRunning,
        List<Entry> entries
) implements CustomPacketPayload {

    public record Entry(String playerName, String roleId) {
    }

    public static final Type<AdminPanelRoleSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_role_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelRoleSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeBoolean(payload.gameRunning());
                        buf.writeVarInt(payload.entries().size());
                        for (Entry e : payload.entries()) {
                            buf.writeUtf(e.playerName());
                            buf.writeUtf(e.roleId());
                        }
                    },
                    buf -> {
                        boolean running = buf.readBoolean();
                        int size = buf.readVarInt();
                        List<Entry> list = new ArrayList<>(size);
                        for (int i = 0; i < size; i++) {
                            list.add(new Entry(buf.readUtf(), buf.readUtf()));
                        }
                        return new AdminPanelRoleSyncS2CPayload(running, list);
                    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void sendTo(ServerPlayer viewer) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(viewer.level());
        boolean running = GameUtils.isGameRunning(viewer.level());
        List<Entry> entries = new ArrayList<>();
        for (ServerPlayer p : viewer.server.getPlayerList().getPlayers()) {
            SRERole role = game != null ? game.getRole(p) : null;
            String roleId = role != null ? role.identifier().toString() : "";
            entries.add(new Entry(p.getGameProfile().getName(), roleId));
        }
        ServerPlayNetworking.send(viewer, new AdminPanelRoleSyncS2CPayload(running, entries));
    }

    public Map<String, ResourceLocation> toRoleMap() {
        Map<String, ResourceLocation> map = new HashMap<>();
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
