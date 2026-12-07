package io.qihai.network;

import io.qihai.QihaiMod;
import io.wifi.starrailexpress.SRE;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.replay.GameReplayData;
import io.wifi.starrailexpress.api.replay.ReplayTimelineEvent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 同步管理面板「玩家信息」：物品栏、行为、金币、理智。
 */
public record AdminPanelInfoSyncS2CPayload(
        String playerName,
        int coins,
        float sanity,
        boolean moodEditable,
        List<InvSlot> inventory,
        List<String> actions
) implements CustomPacketPayload {

    public record InvSlot(String itemId, int count, String displayName) {
    }

    public static final int INV_SLOT_COUNT = 41;
    public static final int MAX_ACTIONS = 60;

    public static final Type<AdminPanelInfoSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_info_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelInfoSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUtf(payload.playerName() == null ? "" : payload.playerName());
                        buf.writeVarInt(payload.coins());
                        buf.writeFloat(payload.sanity());
                        buf.writeBoolean(payload.moodEditable());
                        List<InvSlot> inv = payload.inventory();
                        buf.writeVarInt(inv.size());
                        for (InvSlot slot : inv) {
                            buf.writeUtf(slot.itemId() == null ? "" : slot.itemId());
                            buf.writeVarInt(slot.count());
                            buf.writeUtf(slot.displayName() == null ? "" : slot.displayName());
                        }
                        List<String> acts = payload.actions();
                        buf.writeVarInt(acts.size());
                        for (String line : acts) {
                            buf.writeUtf(line == null ? "" : line, 512);
                        }
                    },
                    buf -> {
                        String name = buf.readUtf();
                        int coins = buf.readVarInt();
                        float sanity = buf.readFloat();
                        boolean editable = buf.readBoolean();
                        int invSize = Math.min(buf.readVarInt(), INV_SLOT_COUNT);
                        List<InvSlot> inv = new ArrayList<>(invSize);
                        for (int i = 0; i < invSize; i++) {
                            inv.add(new InvSlot(buf.readUtf(), buf.readVarInt(), buf.readUtf()));
                        }
                        int actSize = Math.min(buf.readVarInt(), MAX_ACTIONS);
                        List<String> acts = new ArrayList<>(actSize);
                        for (int i = 0; i < actSize; i++) {
                            acts.add(buf.readUtf(512));
                        }
                        return new AdminPanelInfoSyncS2CPayload(name, coins, sanity, editable, inv, acts);
                    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void sendEmpty(ServerPlayer viewer) {
        ServerPlayNetworking.send(viewer, new AdminPanelInfoSyncS2CPayload(
                "", 0, 1f, false, List.of(), List.of()));
    }

    public static void sendTo(ServerPlayer viewer, String targetName) {
        if (targetName == null || targetName.isBlank()) {
            sendEmpty(viewer);
            return;
        }
        ServerPlayer target = viewer.server.getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            sendEmpty(viewer);
            return;
        }

        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(target);
        SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(target);
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(target.level());
        SRERole role = game != null ? game.getRole(target) : null;
        boolean moodEditable = role != null && role.getMoodType() == SRERole.MoodType.REAL;

        int coins = shop != null ? shop.balance : 0;
        float sanity = mood != null ? mood.getMood() : 1f;

        List<InvSlot> inv = snapshotInventory(target);
        List<String> actions = collectActions(target.getUUID(), target.getGameProfile().getName());

        ServerPlayNetworking.send(viewer, new AdminPanelInfoSyncS2CPayload(
                target.getGameProfile().getName(), coins, sanity, moodEditable, inv, actions));
    }

    private static List<InvSlot> snapshotInventory(ServerPlayer player) {
        Inventory inv = player.getInventory();
        List<InvSlot> slots = new ArrayList<>(INV_SLOT_COUNT);
        // 0-35 主背包（含快捷栏），36-39 盔甲（靴→盔），40 副手
        for (int i = 0; i < 36; i++) {
            slots.add(toSlot(inv.getItem(i)));
        }
        slots.add(toSlot(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET)));
        slots.add(toSlot(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS)));
        slots.add(toSlot(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)));
        slots.add(toSlot(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)));
        slots.add(toSlot(player.getOffhandItem()));
        return slots;
    }

    private static InvSlot toSlot(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return new InvSlot("", 0, "");
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return new InvSlot(
                id != null ? id.toString() : "",
                stack.getCount(),
                stack.getHoverName().getString());
    }

    private static List<String> collectActions(UUID uuid, String playerName) {
        List<String> out = new ArrayList<>();
        try {
            for (ReplayTimelineEvent event : SRE.REPLAY_MANAGER.getTimelineEvents(false)) {
                if (!involvesPlayer(event, uuid)) {
                    continue;
                }
                Component text = event.text();
                if (text == null) {
                    continue;
                }
                String line = text.getString();
                if (line != null && !line.isBlank()) {
                    out.add(line);
                }
            }
        } catch (Exception ignored) {
        }

        if (out.isEmpty()) {
            try {
                GameReplayData data = SRE.REPLAY_MANAGER.currentReplayData;
                if (data != null) {
                    for (GameReplayData.ReplayEvent event : data.getTimeline()) {
                        if (event == null || event.isHidden()) {
                            continue;
                        }
                        if (!uuid.equals(event.getSourcePlayer()) && !uuid.equals(event.getTargetPlayer())) {
                            continue;
                        }
                        String line = formatRawEvent(event, playerName);
                        if (line != null && !line.isBlank()) {
                            out.add(line);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        if (out.size() > MAX_ACTIONS) {
            return new ArrayList<>(out.subList(out.size() - MAX_ACTIONS, out.size()));
        }
        return out;
    }

    private static boolean involvesPlayer(ReplayTimelineEvent event, UUID uuid) {
        if (event.actor() != null && uuid.equals(event.actor().uuid())) {
            return true;
        }
        return event.target() != null && uuid.equals(event.target().uuid());
    }

    private static String formatRawEvent(GameReplayData.ReplayEvent event, String playerName) {
        String type = event.getType() != null ? event.getType().name() : "EVENT";
        String msg = event.getMessage();
        if (msg != null && !msg.isBlank()) {
            return type + ": " + msg;
        }
        String item = event.getItemUsed();
        if (item != null && !item.isBlank() && !"minecraft:air".equals(item)) {
            return playerName + " · " + type + " · " + item;
        }
        return playerName + " · " + type;
    }
}
