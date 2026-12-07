package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiItems;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.SREDataComponentTypes;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 一缕曙光开火：一次性；无冷却；命中则击杀。
 */
public record RayOfDawnShootC2SPayload(int target) implements CustomPacketPayload {

    public static final Type<RayOfDawnShootC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "ray_of_dawn_shoot"));
    public static final StreamCodec<FriendlyByteBuf, RayOfDawnShootC2SPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, RayOfDawnShootC2SPayload::target,
                    RayOfDawnShootC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, RayOfDawnShootC2SPayload::receive);
    }

    private static void receive(@NotNull RayOfDawnShootC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        ItemStack main = player.getMainHandItem();
        if (QihaiItems.DAWN_RAY == null || !main.is(QihaiItems.DAWN_RAY)) {
            return;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(player)) {
            return;
        }
        if (Boolean.TRUE.equals(main.getOrDefault(SREDataComponentTypes.USED, false))) {
            return;
        }
        if (!player.isCreative()) {
            main.set(SREDataComponentTypes.USED, true);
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
            GameUtils.killPlayer(target, true, player, GameConstants.DeathReasons.DERRINGER);
        }
    }
}
