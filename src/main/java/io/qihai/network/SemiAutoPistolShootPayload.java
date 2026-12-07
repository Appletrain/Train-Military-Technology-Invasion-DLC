package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.combat.SemiAutoPistolZoneDamage;
import io.qihai.content.combat.WeaponHealthTracker;
import io.qihai.content.combat.WeaponHitZone;
import io.qihai.content.item.SemiAutoPistolItem;
import io.qihai.content.item.SemiAutoPistolQh2FireGate;
import io.qihai.content.item.SemiAutoPistolReloadHandler;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.gunfx.GunTracers;
import org.jetbrains.annotations.NotNull;

/**
 * 半自动手枪开火：左轮音效/弹道；消耗 1 发。
 * 命中按分区扣武器血条：头 25、身 15、四肢 10。
 *
 * @param target         命中实体 id；未命中为 -1
 * @param hitX           命中点世界坐标；无命中点时为 NaN
 * @param hitY           命中点世界坐标；无命中点时为 NaN
 * @param hitZ           命中点世界坐标；无命中点时为 NaN
 * @param hitHeightRatio 命中点高度比例 {@code [0,1]}；无命中点时为 -1
 */
public record SemiAutoPistolShootPayload(int target, float hitX, float hitY, float hitZ, float hitHeightRatio)
        implements CustomPacketPayload {

    /** 左轮射击默认音量 5；先前为 2/3，再降低一半 → 1/3。 */
    public static final float SHOOT_VOLUME = 5f * (1f / 3f);

    public static final Type<SemiAutoPistolShootPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "semi_auto_pistol_shoot"));
    public static final StreamCodec<FriendlyByteBuf, SemiAutoPistolShootPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, SemiAutoPistolShootPayload::target,
                    ByteBufCodecs.FLOAT, SemiAutoPistolShootPayload::hitX,
                    ByteBufCodecs.FLOAT, SemiAutoPistolShootPayload::hitY,
                    ByteBufCodecs.FLOAT, SemiAutoPistolShootPayload::hitZ,
                    ByteBufCodecs.FLOAT, SemiAutoPistolShootPayload::hitHeightRatio,
                    SemiAutoPistolShootPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, SemiAutoPistolShootPayload::receive);
    }

    private static void receive(@NotNull SemiAutoPistolShootPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        handle(context.player(), payload);
    }

    /** 服务端按当前准星开火（训练人偶右键等）。 */
    public static void fireLooking(@NotNull ServerPlayer player) {
        net.minecraft.world.phys.HitResult collision = SemiAutoPistolItem.getGunTarget(player);
        int targetId = -1;
        float hitX = Float.NaN;
        float hitY = Float.NaN;
        float hitZ = Float.NaN;
        float hitHeightRatio = -1f;
        if (collision instanceof net.minecraft.world.phys.EntityHitResult entityHit) {
            targetId = entityHit.getEntity().getId();
            var loc = entityHit.getLocation();
            hitX = (float) loc.x;
            hitY = (float) loc.y;
            hitZ = (float) loc.z;
            hitHeightRatio = io.qihai.content.combat.WeaponHitZone.heightRatio(entityHit.getEntity(), loc);
        }
        handle(player, new SemiAutoPistolShootPayload(targetId, hitX, hitY, hitZ, hitHeightRatio));
    }

    private static void handle(@NotNull ServerPlayer player, @NotNull SemiAutoPistolShootPayload payload) {
        ItemStack stack = player.getMainHandItem();
        if (!SemiAutoPistolItem.isSemiAutoPistol(stack)) {
            return;
        }
        if (!SemiAutoPistolItem.canShoot(stack, player)) {
            return;
        }
        boolean qh2 = SemiAutoPistolItem.isQh2(stack);
        if (qh2 && !SemiAutoPistolQh2FireGate.tryBeginShot(player)) {
            return;
        }
        // 射击会中断换弹
        SemiAutoPistolReloadHandler.cancel(player, true);

        if (!player.isCreative()) {
            stack.setDamageValue(stack.getDamageValue() + 1);
        }
        if (!qh2) {
            player.getCooldowns().addCooldown(stack.getItem(), SemiAutoPistolItem.SHOT_COOLDOWN_TICKS);
        }

        float pitch = 1f + player.getRandom().nextFloat() * 0.1f - 0.05f;
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_CLICK, SoundSource.PLAYERS, 0.5f, pitch);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_SHOOT, SoundSource.PLAYERS, SHOOT_VOLUME, pitch);

        double rangeSqr = SemiAutoPistolItem.SHOOT_RANGE * SemiAutoPistolItem.SHOOT_RANGE;
        Entity hit = payload.target() >= 0 ? player.serverLevel().getEntity(payload.target()) : null;
        if (hit != null && hit.distanceToSqr(player) > rangeSqr) {
            hit = null;
        }
        GunTracers.broadcast(player, hit, SemiAutoPistolItem.SHOOT_RANGE);

        ShootMuzzleS2CPayload muzzle = new ShootMuzzleS2CPayload(player.getId());
        for (ServerPlayer tracking : PlayerLookup.tracking(player)) {
            PacketTracker.sendToClient(tracking, muzzle);
        }
        PacketTracker.sendToClient(player, muzzle);

        if (hit instanceof ServerPlayer target
                && GameUtils.isPlayerAliveAndSurvivalIgnoreShitSplit(target)) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            var role = game != null ? game.getRole(player) : null;
            if (role != null && !role.onGunHit(player, target)) {
                return;
            }
            WeaponHitZone zone = WeaponHitZone.resolve(
                    player, target, hitPoint(payload), payload.hitHeightRatio(), SemiAutoPistolItem.SHOOT_RANGE);
            int damage = SemiAutoPistolZoneDamage.damageOf(zone);
            WeaponHealthTracker.applyHit(player, target, GameConstants.DeathReasons.GUN_SHOT, damage);
        }
    }

    private static net.minecraft.world.phys.Vec3 hitPoint(SemiAutoPistolShootPayload payload) {
        if (Float.isNaN(payload.hitX()) || Float.isNaN(payload.hitY()) || Float.isNaN(payload.hitZ())) {
            return null;
        }
        return new net.minecraft.world.phys.Vec3(payload.hitX(), payload.hitY(), payload.hitZ());
    }
}
