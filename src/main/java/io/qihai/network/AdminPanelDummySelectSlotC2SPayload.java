package io.qihai.network;

import com.mojang.datafixers.util.Pair;
import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.TrainingDummyTracker;
import io.qihai.content.entity.TrainingDummyEntity;
import io.qihai.content.entity.TrainingDummyFakePlayer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/** 管理面板：切换训练人偶当前选中的快捷栏格。 */
public record AdminPanelDummySelectSlotC2SPayload(UUID dummyId, int slot) implements CustomPacketPayload {

    public static final Type<AdminPanelDummySelectSlotC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_select_slot"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummySelectSlotC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUUID(payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId());
                        buf.writeVarInt(payload.slot());
                    },
                    buf -> new AdminPanelDummySelectSlotC2SPayload(buf.readUUID(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummySelectSlotC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummySelectSlotC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dummy_slot", 50L)
                || payload.dummyId() == null) {
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(actor.server, payload.dummyId());
        if (dummy == null) {
            AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
            return;
        }
        int slot = Mth.clamp(payload.slot(), 0, TrainingDummyEntity.HOTBAR_SIZE - 1);
        if (dummy instanceof TrainingDummyFakePlayer fake) {
            fake.selectHotbarSlot(slot);
        } else {
            dummy.getInventory().selected = slot;
        }
        // 假人无真实客户端；1.21 detectEquipmentUpdates 为 private，主动向同维度真实玩家单次下发主副手包。
        syncHeldEquipment(dummy);
        dummy.inventoryMenu.broadcastChanges();
        AdminPanelDummyInfoSyncS2CPayload.sendTo(actor, dummy.getUUID());
    }

    private static void syncHeldEquipment(ServerPlayer dummy) {
        ItemStack main = dummy.getInventory().getSelected().copy();
        ItemStack off = dummy.getOffhandItem().copy();
        ClientboundSetEquipmentPacket packet = new ClientboundSetEquipmentPacket(
                dummy.getId(),
                List.of(
                        Pair.of(EquipmentSlot.MAINHAND, main),
                        Pair.of(EquipmentSlot.OFFHAND, off)));
        for (ServerPlayer viewer : dummy.server.getPlayerList().getPlayers()) {
            if (viewer != dummy && !(viewer instanceof TrainingDummyFakePlayer) && viewer.level() == dummy.level()) {
                viewer.connection.send(packet);
            }
        }
    }
}
