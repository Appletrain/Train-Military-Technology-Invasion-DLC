package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * 同步一名玩家的武器血条状态。
 * <p>
 * {@code baseHealth < 0} 表示清除该玩家的血条显示。
 * 客户端用 {@code baseHealth + lastHurtGameTime} 按游戏时间推算当前血量（含脱战回血）。
 */
public record WeaponHealthSyncS2CPayload(UUID playerId, int baseHealth, long lastHurtGameTime)
        implements CustomPacketPayload {

    public static final Type<WeaponHealthSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "weapon_health_sync"));
    public static final StreamCodec<FriendlyByteBuf, WeaponHealthSyncS2CPayload> CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC, WeaponHealthSyncS2CPayload::playerId,
                    ByteBufCodecs.VAR_INT, WeaponHealthSyncS2CPayload::baseHealth,
                    ByteBufCodecs.VAR_LONG, WeaponHealthSyncS2CPayload::lastHurtGameTime,
                    WeaponHealthSyncS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }
}
