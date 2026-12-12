package io.qihai.network;

import io.qihai.QihaiMod;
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
 * 一缕曙光开火：命中则击杀；随后销毁手中物品；无冷却。
 */
public record DawnRayShootC2SPayload(int target) implements CustomPacketPayload {

    public static final Type<DawnRayShootC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "dawn_ray_shoot"));
    public static final StreamCodec<FriendlyByteBuf, DawnRayShootC2SPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, DawnRayShootC2SPayload::target, DawnRayShootC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, DawnRayShootC2SPayload::receive);
    }

    private static void receive(@NotNull DawnRayShootC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        ItemStack main = player.getMainHandItem();
        if (QihaiItems.DAWN_RAY == null || !main.is(QihaiItems.DAWN_RAY)) {
            return;
        }
        if (!io.qihai.content.combat.ServerFirearmValidator.canFire(player, "dawn_ray_shoot", 100L)) {
            return;
        }

        // 先销毁手中一缕曙光，防止击杀回调重入导致同帧二次消费
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_CLICK, SoundSource.PLAYERS, 0.5f,
                1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_SHOOT, SoundSource.PLAYERS, 2.2f,
                1f + player.getRandom().nextFloat() * 0.1f - 0.05f);

        for (ServerPlayer tracking : PlayerLookup.tracking(player)) {
            PacketTracker.sendToClient(tracking, new ShootMuzzleS2CPayload(player.getId()));
        }
        PacketTracker.sendToClient(player, new ShootMuzzleS2CPayload(player.getId()));

        Entity hit = io.qihai.content.combat.ServerFirearmValidator.validateHitTarget(
                player, payload.target(), 30.0, true);
        if (hit instanceof ServerPlayer target) {
            var game = io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.getNullable(player.level());
            var role = game != null ? game.getRole(player) : null;
            if (role == null || role.onGunHit(player, target)) {
                GameUtils.killPlayer(target, true, player, GameConstants.DeathReasons.REVOLVER);
            }
        }
    }
}
