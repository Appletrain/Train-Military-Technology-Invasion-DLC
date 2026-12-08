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
                        QihaiNetCodecs.writeBoundedList(
                                buf, payload.entries(), QihaiNetCodecs.MAX_PLAYER_LIST,
                                (b, e) -> {
                                    QihaiNetCodecs.writeUtfBounded(b, e.playerName(), QihaiNetCodecs.MAX_NAME_LEN);
                                    QihaiNetCodecs.writeUtfBounded(b, e.roleId(), QihaiNetCodecs.MAX_ID_LEN);
                                });
                    },
                    buf -> {
                        boolean running = buf.readBoolean();
                        List<Entry> list = QihaiNetCodecs.readBoundedList(
                                buf, QihaiNetCodecs.MAX_PLAYER_LIST,
                                b -> new Entry(
                                        b.readUtf(QihaiNetCodecs.MAX_NAME_LEN),
                                        b.readUtf(QihaiNetCodecs.MAX_ID_LEN)));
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
