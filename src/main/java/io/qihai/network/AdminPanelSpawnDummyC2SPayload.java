package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.entity.TrainingDummyEntity;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/** 管理面板：在操作者附近生成训练人偶（名字由服务端按生成顺序分配）。 */
public record AdminPanelSpawnDummyC2SPayload(String name) implements CustomPacketPayload {

    public static final Type<AdminPanelSpawnDummyC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_spawn_dummy"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelSpawnDummyC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> QihaiNetCodecs.writeUtfBounded(
                            buf, payload.name(), QihaiNetCodecs.MAX_NAME_LEN),
                    buf -> new AdminPanelSpawnDummyC2SPayload(buf.readUtf(QihaiNetCodecs.MAX_NAME_LEN)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelSpawnDummyC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelSpawnDummyC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_spawn_dummy", 200L)) {
            return;
        }
        String spawned = TrainingDummyEntity.spawnAt(actor);
        if (spawned != null) {
            AdminPanelAuditLog.log(actor.server, actor,
                    "screen.qihai.admin_panel.audit.spawn_dummy", spawned);
        }
    }
}
