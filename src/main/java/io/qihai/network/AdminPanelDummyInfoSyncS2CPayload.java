package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.TrainingDummyTracker;
import io.qihai.content.entity.TrainingDummyEntity;
import io.qihai.content.entity.TrainingDummyFakePlayer;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.DynamicShopComponent;
import io.wifi.starrailexpress.cca.ParticipationComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.ShopContent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 同步选中训练人偶的名字与物品栏。 */
public record AdminPanelDummyInfoSyncS2CPayload(
        UUID dummyId,
        String name,
        List<AdminPanelInfoSyncS2CPayload.InvSlot> inventory,
        int selected,
        String roleId,
        boolean participating,
        int coins,
        List<ShopItem> shop,
        boolean locked
) implements CustomPacketPayload {

    public static final int MAX_SHOP = 32;

    public record ShopItem(String itemId, int count, String displayName, int price) {
    }

    public static final Type<AdminPanelDummyInfoSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_info_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummyInfoSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUUID(payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId());
                        QihaiNetCodecs.writeUtfBounded(buf, payload.name(), QihaiNetCodecs.MAX_NAME_LEN);
                        QihaiNetCodecs.writeBoundedList(
                                buf, payload.inventory(), TrainingDummyEntity.HOTBAR_SIZE,
                                (b, slot) -> {
                                    QihaiNetCodecs.writeUtfBounded(b, slot.itemId(), QihaiNetCodecs.MAX_ID_LEN);
                                    b.writeVarInt(slot.count());
                                    QihaiNetCodecs.writeUtfBounded(b, slot.displayName(), QihaiNetCodecs.MAX_TEXT_LEN);
                                });
                        buf.writeVarInt(payload.selected());
                        QihaiNetCodecs.writeUtfBounded(buf, payload.roleId(), QihaiNetCodecs.MAX_ID_LEN);
                        buf.writeBoolean(payload.participating());
                        buf.writeVarInt(payload.coins());
                        QihaiNetCodecs.writeBoundedList(buf, payload.shop(), MAX_SHOP, (b, item) -> {
                            QihaiNetCodecs.writeUtfBounded(b, item.itemId(), QihaiNetCodecs.MAX_ID_LEN);
                            b.writeVarInt(item.count());
                            QihaiNetCodecs.writeUtfBounded(b, item.displayName(), QihaiNetCodecs.MAX_TEXT_LEN);
                            b.writeVarInt(item.price());
                        });
                        buf.writeBoolean(payload.locked());
                    },
                    buf -> {
                        UUID id = buf.readUUID();
                        String name = buf.readUtf(QihaiNetCodecs.MAX_NAME_LEN);
                        List<AdminPanelInfoSyncS2CPayload.InvSlot> inv = QihaiNetCodecs.readBoundedList(
                                buf, TrainingDummyEntity.HOTBAR_SIZE,
                                b -> new AdminPanelInfoSyncS2CPayload.InvSlot(
                                        b.readUtf(QihaiNetCodecs.MAX_ID_LEN),
                                        b.readVarInt(),
                                        b.readUtf(QihaiNetCodecs.MAX_TEXT_LEN)));
                        int selected = buf.readVarInt();
                        String roleId = buf.readUtf(QihaiNetCodecs.MAX_ID_LEN);
                        boolean participating = buf.readBoolean();
                        int coins = buf.readVarInt();
                        List<ShopItem> shop = QihaiNetCodecs.readBoundedList(
                                buf, MAX_SHOP,
                                b -> new ShopItem(
                                        b.readUtf(QihaiNetCodecs.MAX_ID_LEN),
                                        b.readVarInt(),
                                        b.readUtf(QihaiNetCodecs.MAX_TEXT_LEN),
                                        b.readVarInt()));
                        boolean locked = buf.readBoolean();
                        return new AdminPanelDummyInfoSyncS2CPayload(
                                id, name, inv, selected, roleId, participating, coins, shop, locked);
                    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void sendEmpty(ServerPlayer viewer) {
        ServerPlayNetworking.send(viewer, new AdminPanelDummyInfoSyncS2CPayload(
                new UUID(0L, 0L), "", List.of(), 0, "", false, 0, List.of(), true));
    }

    public static void sendTo(ServerPlayer viewer, UUID dummyId) {
        if (viewer == null || dummyId == null || dummyId.getLeastSignificantBits() == 0L
                && dummyId.getMostSignificantBits() == 0L) {
            sendEmpty(viewer);
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(viewer.server, dummyId);
        if (dummy == null) {
            sendEmpty(viewer);
            return;
        }
        boolean locked = !(dummy instanceof TrainingDummyFakePlayer fake) || fake.isTpLocked();
        ServerPlayNetworking.send(viewer, new AdminPanelDummyInfoSyncS2CPayload(
                dummy.getUUID(), dummy.getGameProfile().getName(), snapshot(dummy),
                Mth.clamp(dummy.getInventory().selected, 0, TrainingDummyEntity.HOTBAR_SIZE - 1),
                currentRoleId(dummy), isParticipating(dummy), coins(dummy), shopSnapshot(dummy), locked));
    }

    private static boolean isParticipating(ServerPlayer dummy) {
        ParticipationComponent participation = ParticipationComponent.KEY.get(dummy.level());
        return participation != null && participation.isParticipating(dummy);
    }

    private static String currentRoleId(ServerPlayer dummy) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(dummy.level());
        SRERole role = game != null ? game.getRole(dummy) : null;
        return role != null && role.identifier() != null ? role.identifier().toString() : "";
    }

    private static int coins(ServerPlayer dummy) {
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(dummy);
        return shop != null ? shop.balance : 0;
    }

    private static List<ShopItem> shopSnapshot(ServerPlayer dummy) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(dummy.level());
        SRERole role = game != null ? game.getRole(dummy) : null;
        if (role == null || role.identifier() == null) {
            return List.of();
        }
        List<ShopEntry> entries = ShopContent.getShopEntries(role.identifier());
        if (entries == null || entries.isEmpty()) {
            return List.of();
        }
        DynamicShopComponent dyn = DynamicShopComponent.KEY.get(dummy);
        int n = Math.min(entries.size(), MAX_SHOP);
        List<ShopItem> shop = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ShopEntry entry = entries.get(i);
            ItemStack stack = entry.stack();
            ResourceLocation id = stack == null || stack.isEmpty()
                    ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
            int price = dyn != null ? dyn.effectivePrice(entry) : entry.price();
            shop.add(new ShopItem(
                    id != null ? id.toString() : "",
                    stack == null ? 0 : stack.getCount(),
                    stack == null || stack.isEmpty() ? "" : stack.getHoverName().getString(),
                    price));
        }
        return shop;
    }

    private static List<AdminPanelInfoSyncS2CPayload.InvSlot> snapshot(ServerPlayer dummy) {
        List<AdminPanelInfoSyncS2CPayload.InvSlot> slots = new ArrayList<>(TrainingDummyEntity.HOTBAR_SIZE);
        for (int i = 0; i < TrainingDummyEntity.HOTBAR_SIZE; i++) {
            slots.add(toSlot(dummy.getInventory().getItem(i)));
        }
        return slots;
    }

    private static AdminPanelInfoSyncS2CPayload.InvSlot toSlot(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return new AdminPanelInfoSyncS2CPayload.InvSlot("", 0, "");
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return new AdminPanelInfoSyncS2CPayload.InvSlot(
                id != null ? id.toString() : "",
                stack.getCount(),
                stack.getHoverName().getString());
    }
}
