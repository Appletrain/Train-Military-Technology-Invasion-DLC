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
 * 光末羁留开火：需有弹药（上限 1）；命中则击杀；只要校验命中即装填 1 发（含护盾/盾牌挡下未击杀）。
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
        if (player.getCooldowns().isOnCooldown(main.getItem())) {
            return;
        }
        if (!io.qihai.content.combat.ServerFirearmValidator.canFire(player, "light_end_stay_shoot", 200L)) {
            return;
        }

        // 无弹不可开；创造模式不耗弹
        if (!player.isCreative()) {
            if (!LightEndStayItem.consumeAmmo(main)) {
                return;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, main);
        } else if (!LightEndStayItem.hasAmmo(main)) {
            return;
        }
        player.getCooldowns().addCooldown(main.getItem(), LightEndStayItem.SHOT_COOLDOWN_TICKS);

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
        if (hit == null) {
            return;
        }
        if (hit instanceof ServerPlayer target) {
            var game = io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.getNullable(player.level());
            var role = game != null ? game.getRole(player) : null;
            if (role == null || role.onGunHit(player, target)) {
                GameUtils.killPlayer(target, true, player, GameConstants.DeathReasons.DERRINGER);
            }
        }
        LightEndStayItem.loadOneBullet(player);
    }
}
