package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.combat.MechanicalRifleZoneDamage;
import io.qihai.content.combat.WeaponHealthTracker;
import io.qihai.content.combat.WeaponHitZone;
import io.qihai.content.item.MechanicalRifleItem;
import io.qihai.content.item.MechanicalRifleReloadHandler;
import io.qihai.content.item.MechanicalRifleSprint;
import io.qihai.role.falcon.ArFalconDeadshotRoleData;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.network.PacketTracker;
import io.wifi.starrailexpress.network.original.ShootMuzzleS2CPayload;
import io.wifi.starrailexpress.util.HorseDamageUtil;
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
 * 机械步枪开火：左轮弹道；音量为左轮的 1/15；消耗 1 发。
 * 命中按分区（头/身/四肢）扣武器血条，伤害见 {@link MechanicalRifleZoneDamage}。
 *
 * @param target         命中实体 id；未命中为 -1
 * @param hitX           命中点世界坐标；无命中点时为 NaN
 * @param hitY           命中点世界坐标；无命中点时为 NaN
 * @param hitZ           命中点世界坐标；无命中点时为 NaN
 * @param hitHeightRatio 命中点高度比例 {@code [0,1]}；无命中点时为 -1
 */
public record MechanicalRifleShootPayload(int target, float hitX, float hitY, float hitZ, float hitHeightRatio)
        implements CustomPacketPayload {

    /** 左轮射击默认音量 5；原为 1/10，再降低 1/3 → 2/30 = 1/15。 */
    public static final float SHOOT_VOLUME = 5f * (1f / 10f) * (2f / 3f);

    public static final Type<MechanicalRifleShootPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "mechanical_rifle_shoot"));
    public static final StreamCodec<FriendlyByteBuf, MechanicalRifleShootPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, MechanicalRifleShootPayload::target,
                    ByteBufCodecs.FLOAT, MechanicalRifleShootPayload::hitX,
                    ByteBufCodecs.FLOAT, MechanicalRifleShootPayload::hitY,
                    ByteBufCodecs.FLOAT, MechanicalRifleShootPayload::hitZ,
                    ByteBufCodecs.FLOAT, MechanicalRifleShootPayload::hitHeightRatio,
                    MechanicalRifleShootPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, MechanicalRifleShootPayload::receive);
    }

    private static void receive(@NotNull MechanicalRifleShootPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        handle(context.player(), payload);
    }

    /** 服务端按当前准星开火（训练人偶右键等）。 */
    public static void fireLooking(@NotNull ServerPlayer player) {
        net.minecraft.world.phys.HitResult collision = MechanicalRifleItem.getGunTarget(player);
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
            hitHeightRatio = MechanicalRifleItem.heightRatio(entityHit.getEntity(), loc);
        }
        handle(player, new MechanicalRifleShootPayload(targetId, hitX, hitY, hitZ, hitHeightRatio));
    }

    private static void handle(@NotNull ServerPlayer player, @NotNull MechanicalRifleShootPayload payload) {
        ItemStack stack = player.getMainHandItem();
        if (!MechanicalRifleItem.isMechanicalRifle(stack)) {
            return;
        }
        if (!MechanicalRifleItem.canShoot(stack, player)) {
            return;
        }
        MechanicalRifleReloadHandler.cancel(player, true);
        ArFalconDeadshotRoleData.breakStealthIfActive(player);

        if (!player.isCreative()) {
            stack.setDamageValue(stack.getDamageValue() + 1);
        }
        player.getCooldowns().addCooldown(stack.getItem(),
                MechanicalRifleItem.getShotCooldownTicks(player));
        MechanicalRifleSprint.stopSprint(player);

        float pitch = 1f + player.getRandom().nextFloat() * 0.1f - 0.05f;
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_CLICK, SoundSource.PLAYERS, 0.5f, pitch);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_SHOOT, SoundSource.PLAYERS, SHOOT_VOLUME, pitch);

        double rangeSqr = MechanicalRifleItem.SHOOT_RANGE * MechanicalRifleItem.SHOOT_RANGE;
        Entity hit = payload.target() >= 0 ? player.serverLevel().getEntity(payload.target()) : null;
        if (hit != null && hit.distanceToSqr(player) > rangeSqr) {
            hit = null;
        }
        GunTracers.broadcast(player, hit, MechanicalRifleItem.SHOOT_RANGE);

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
                    player, target, hitPoint(payload), payload.hitHeightRatio(), MechanicalRifleItem.SHOOT_RANGE);
            int damage = MechanicalRifleZoneDamage.damageOf(zone);
            WeaponHealthTracker.applyHit(player, target, GameConstants.DeathReasons.GUN_SHOT, damage);
        } else {
            HorseDamageUtil.tryDamageHorse(hit, player, 8.0F, MechanicalRifleItem.SHOOT_RANGE);
        }
    }

    private static net.minecraft.world.phys.Vec3 hitPoint(MechanicalRifleShootPayload payload) {
        if (Float.isNaN(payload.hitX()) || Float.isNaN(payload.hitY()) || Float.isNaN(payload.hitZ())) {
            return null;
        }
        return new net.minecraft.world.phys.Vec3(payload.hitX(), payload.hitY(), payload.hitZ());
    }
}
