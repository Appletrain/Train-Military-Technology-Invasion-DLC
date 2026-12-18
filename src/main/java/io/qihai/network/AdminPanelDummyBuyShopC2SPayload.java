package io.qihai.network;

import io.wifi.starrailexpress.contract.economy.EconomyEvents.LedgerCategory;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.TrainingDummyTracker;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.DynamicShopComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.ShopContent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/** 管理面板：让训练人偶购买当前身份商店中的物品。 */
public record AdminPanelDummyBuyShopC2SPayload(UUID dummyId, int index) implements CustomPacketPayload {

    public static final Type<AdminPanelDummyBuyShopC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_buy_shop"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummyBuyShopC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUUID(payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId());
                        buf.writeVarInt(payload.index());
                    },
                    buf -> new AdminPanelDummyBuyShopC2SPayload(buf.readUUID(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummyBuyShopC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummyBuyShopC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dummy_buy", 80L)
                || payload.dummyId() == null || payload.index() < 0) {
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(actor.server, payload.dummyId());
        if (dummy == null) {
            AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(dummy.level());
        SRERole role = game != null ? game.getRole(dummy) : null;
        List<ShopEntry> entries = role == null ? List.of() : ShopContent.getShopEntries(role.identifier());
        if (payload.index() >= entries.size()) {
            actor.sendSystemMessage(Component.translatable(
                    "screen.qihai.admin_panel.training_dummy.shop.fail",
                    dummy.getGameProfile().getName(), ""));
            return;
        }
        ShopEntry entry = entries.get(payload.index());
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(dummy);
        DynamicShopComponent dyn = DynamicShopComponent.KEY.get(dummy);
        int price = dyn != null ? dyn.effectivePrice(entry) : entry.price();
        String itemName = entry.stack().getHoverName().getString();
        if (shop == null || shop.balance < price || !entry.canBuy(dummy) || !entry.onBuy(dummy)) {
            actor.sendSystemMessage(Component.translatable(
                    "screen.qihai.admin_panel.training_dummy.shop.fail",
                    dummy.getGameProfile().getName(), itemName));
            AdminPanelDummyInfoSyncS2CPayload.sendTo(actor, dummy.getUUID());
            return;
        }
        shop.award(-price, LedgerCategory.MODIFIER_EFFECT);
        actor.sendSystemMessage(Component.translatable(
                "screen.qihai.admin_panel.training_dummy.shop.bought",
                dummy.getGameProfile().getName(), itemName, price));
        AdminPanelAuditLog.log(actor.server, actor,
                "screen.qihai.admin_panel.audit.dummy_buy",
                dummy.getGameProfile().getName(), itemName, String.valueOf(price));
        AdminPanelDummyInfoSyncS2CPayload.sendTo(actor, dummy.getUUID());
    }
}
