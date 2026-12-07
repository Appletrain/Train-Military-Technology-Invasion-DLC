package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.item.TrainingGroundEditSelection;
import io.qihai.content.item.TrainingGroundZone;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * 同步训练场框选与激活区；手持「训练场编辑」的玩家在客户端绘制同一线框。
 */
public record TrainingGroundEditSyncS2CPayload(
        boolean hasSelection,
        @Nullable ResourceLocation selectionDim,
        @Nullable BlockPos pos1,
        @Nullable BlockPos pos2,
        boolean zoneActive,
        @Nullable ResourceLocation zoneDim,
        double zoneMinX,
        double zoneMinY,
        double zoneMinZ,
        double zoneMaxX,
        double zoneMaxY,
        double zoneMaxZ
) implements CustomPacketPayload {

    public static final Type<TrainingGroundEditSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "training_ground_edit_sync"));

    public static final StreamCodec<FriendlyByteBuf, TrainingGroundEditSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeBoolean(payload.hasSelection());
                        if (payload.hasSelection()) {
                            buf.writeResourceLocation(payload.selectionDim());
                            writeOptionalPos(buf, payload.pos1());
                            writeOptionalPos(buf, payload.pos2());
                        }
                        buf.writeBoolean(payload.zoneActive());
                        if (payload.zoneActive()) {
                            buf.writeResourceLocation(payload.zoneDim());
                            buf.writeDouble(payload.zoneMinX());
                            buf.writeDouble(payload.zoneMinY());
                            buf.writeDouble(payload.zoneMinZ());
                            buf.writeDouble(payload.zoneMaxX());
                            buf.writeDouble(payload.zoneMaxY());
                            buf.writeDouble(payload.zoneMaxZ());
                        }
                    },
                    buf -> {
                        boolean hasSelection = buf.readBoolean();
                        ResourceLocation selDim = null;
                        BlockPos p1 = null;
                        BlockPos p2 = null;
                        if (hasSelection) {
                            selDim = buf.readResourceLocation();
                            p1 = readOptionalPos(buf);
                            p2 = readOptionalPos(buf);
                        }
                        boolean zoneActive = buf.readBoolean();
                        ResourceLocation zDim = null;
                        double minX = 0, minY = 0, minZ = 0, maxX = 0, maxY = 0, maxZ = 0;
                        if (zoneActive) {
                            zDim = buf.readResourceLocation();
                            minX = buf.readDouble();
                            minY = buf.readDouble();
                            minZ = buf.readDouble();
                            maxX = buf.readDouble();
                            maxY = buf.readDouble();
                            maxZ = buf.readDouble();
                        }
                        return new TrainingGroundEditSyncS2CPayload(
                                hasSelection, selDim, p1, p2,
                                zoneActive, zDim, minX, minY, minZ, maxX, maxY, maxZ);
                    });

    private static void writeOptionalPos(FriendlyByteBuf buf, @Nullable BlockPos pos) {
        buf.writeBoolean(pos != null);
        if (pos != null) {
            buf.writeBlockPos(pos);
        }
    }

    @Nullable
    private static BlockPos readOptionalPos(FriendlyByteBuf buf) {
        return buf.readBoolean() ? buf.readBlockPos() : null;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static TrainingGroundEditSyncS2CPayload current() {
        TrainingGroundEditSelection.State sel = TrainingGroundEditSelection.getSharedServer();
        boolean hasSelection = sel != null && !sel.isEmpty() && sel.dimension() != null;
        TrainingGroundZone.Active zone = TrainingGroundZone.getServerActive();
        boolean zoneActive = zone != null && zone.box() != null && zone.dimension() != null;
        AABB box = zoneActive ? zone.box() : null;
        return new TrainingGroundEditSyncS2CPayload(
                hasSelection,
                hasSelection ? sel.dimension().location() : null,
                hasSelection ? sel.pos1() : null,
                hasSelection ? sel.pos2() : null,
                zoneActive,
                zoneActive ? zone.dimension().location() : null,
                box != null ? box.minX : 0,
                box != null ? box.minY : 0,
                box != null ? box.minZ : 0,
                box != null ? box.maxX : 0,
                box != null ? box.maxY : 0,
                box != null ? box.maxZ : 0);
    }

    public static void sendTo(ServerPlayer player) {
        if (player != null) {
            ServerPlayNetworking.send(player, current());
        }
    }

    public static void broadcast(@Nullable MinecraftServer server) {
        if (server == null) {
            return;
        }
        TrainingGroundEditSyncS2CPayload payload = current();
        for (ServerPlayer player : PlayerLookup.all(server)) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public void applyClient() {
        if (hasSelection && selectionDim != null) {
            ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, selectionDim);
            TrainingGroundEditSelection.applyClientSync(
                    new TrainingGroundEditSelection.State(dim, pos1, pos2));
        } else {
            TrainingGroundEditSelection.clearClient();
        }
        if (zoneActive && zoneDim != null) {
            ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, zoneDim);
            TrainingGroundZone.applyClientActive(new TrainingGroundZone.Active(
                    dim, new AABB(zoneMinX, zoneMinY, zoneMinZ, zoneMaxX, zoneMaxY, zoneMaxZ)));
        } else {
            TrainingGroundZone.clearClient();
        }
    }
}
