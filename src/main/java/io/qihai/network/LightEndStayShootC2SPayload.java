package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.item.LightEndStayItem;
import io.qihai.register.QihaiItems;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.network.PacketTracker;
import io.wifi.starrailexpress.network.original.ShootMuzzleS2CPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 光末羁留开火：需有弹药（上限 1）；命中则击杀。无范围缓慢等特殊效果。
 */
public record LightEndStayShootC2SPayload(int target) implements CustomPacketPayload {

    public static final Type<LightEndStayShootC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "light_end_stay_shoot"));
    public static final StreamCodec<FriendlyByteBuf, LightEndStayShootC2SPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, LightEndStayShootC2SPayload::target,
                    LightEndStayShootC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, LightEndStayShootC2SPayload::receive);
    }

    private static void receive(@NotNull LightEndStayShootC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        ItemStack main = player.getMainHandItem();
        if (QihaiItems.LIGHT_END_STAY == null || !main.is(QihaiItems.LIGHT_END_STAY)) {
            return;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(player)) {
            return;
        }

        // 无弹不可开；创世模式不耗弹
        if (!player.isCreative()) {
            if (!LightEndStayItem.consumeAmmo(main)) {
                return;
            }
            // 写回主手，同步 AMMO_COUNT
            player.setItemInHand(InteractionHand.MAIN_HAND, main);
        } else if (!LightEndStayItem.hasAmmo(main)) {
            return;
        }

        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_CLICK, SoundSource.PLAYERS, 0.5f,
                1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_SHOOT, SoundSource.PLAYERS, 5f,
                1f + player.getRandom().nextFloat() * 0.1f - 0.05f);

        for (ServerPlayer tracking : PlayerLookup.tracking(player)) {
            PacketTracker.sendToClient(tracking, new ShootMuzzleS2CPayload(player.getId()));
        }
        PacketTracker.sendToClient(player, new ShootMuzzleS2CPayload(player.getId()));

        Entity hit = player.serverLevel().getEntity(payload.target());
        if (hit instanceof ServerPlayer target
                && GameUtils.isPlayerAliveAndSurvival(target)
                && target.distanceToSqr(player) < 30 * 30) {
            // killPlayer 内会触发 OnPlayerKilledPlayerIdentifier → loadOneBullet
            GameUtils.killPlayer(target, true, player, GameConstants.DeathReasons.DERRINGER);
        }
    }
}
