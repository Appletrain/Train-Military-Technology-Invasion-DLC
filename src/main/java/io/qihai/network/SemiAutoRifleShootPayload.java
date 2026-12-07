package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.combat.SemiAutoRifleZoneDamage;
import io.qihai.content.combat.WeaponHealthTracker;
import io.qihai.content.combat.WeaponHitZone;
import io.qihai.content.item.MechanicalRifleReloadHandler;
import io.qihai.content.item.SemiAutoRifleItem;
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
 * 射手步枪开火 — 数值与音效对齐 {@link MechanicalRifleShootPayload}。
 */
public record SemiAutoRifleShootPayload(int target, float hitX, float hitY, float hitZ, float hitHeightRatio)
        implements CustomPacketPayload {

    public static final float SHOOT_VOLUME = MechanicalRifleShootPayload.SHOOT_VOLUME;

    public static final Type<SemiAutoRifleShootPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "semi_auto_rifle_shoot"));
    public static final StreamCodec<FriendlyByteBuf, SemiAutoRifleShootPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, SemiAutoRifleShootPayload::target,
                    ByteBufCodecs.FLOAT, SemiAutoRifleShootPayload::hitX,
                    ByteBufCodecs.FLOAT, SemiAutoRifleShootPayload::hitY,
                    ByteBufCodecs.FLOAT, SemiAutoRifleShootPayload::hitZ,
                    ByteBufCodecs.FLOAT, SemiAutoRifleShootPayload::hitHeightRatio,
                    SemiAutoRifleShootPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, SemiAutoRifleShootPayload::receive);
    }

    private static void receive(@NotNull SemiAutoRifleShootPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        handle(context.player(), payload);
    }

    /** 服务端按当前准星开火（训练人偶左键等）。 */
    public static void fireLooking(@NotNull ServerPlayer player) {
        net.minecraft.world.phys.HitResult collision = SemiAutoRifleItem.getGunTarget(player);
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
            hitHeightRatio = SemiAutoRifleItem.heightRatio(entityHit.getEntity(), loc);
        }
        handle(player, new SemiAutoRifleShootPayload(targetId, hitX, hitY, hitZ, hitHeightRatio));
    }

    private static void handle(@NotNull ServerPlayer player, @NotNull SemiAutoRifleShootPayload payload) {
        ItemStack stack = player.getMainHandItem();
        if (!SemiAutoRifleItem.isSemiAutoRifle(stack)) {
            return;
        }
        if (!SemiAutoRifleItem.canShoot(stack, player)) {
            return;
        }
        MechanicalRifleReloadHandler.cancel(player, true);
        boolean deadshotExecute = ArFalconDeadshotRoleData.isSkillActive(player);

        if (!player.isCreative()) {
            stack.setDamageValue(stack.getDamageValue() + 1);
        }
        if (deadshotExecute) {
            // 打出必杀弹：清空弹药，之后需重新装弹
            ArFalconDeadshotRoleData.onExecuteShotFired(player);
        } else {
            ArFalconDeadshotRoleData.breakStealthIfActive(player);
        }
        player.getCooldowns().addCooldown(stack.getItem(),
                SemiAutoRifleItem.getShotCooldownTicks(player));

        float pitch = 1f + player.getRandom().nextFloat() * 0.1f - 0.05f;
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_CLICK, SoundSource.PLAYERS, 0.5f, pitch);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_REVOLVER_SHOOT, SoundSource.PLAYERS, SHOOT_VOLUME, pitch);

        double rangeSqr = SemiAutoRifleItem.SHOOT_RANGE * SemiAutoRifleItem.SHOOT_RANGE;
        Entity hit = payload.target() >= 0 ? player.serverLevel().getEntity(payload.target()) : null;
        if (hit != null && hit.distanceToSqr(player) > rangeSqr) {
            hit = null;
        }
        GunTracers.broadcast(player, hit, SemiAutoRifleItem.SHOOT_RANGE);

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
            if (ArFalconDeadshotRoleData.isSkillActive(player)) {
                GameUtils.killPlayer(target, true, player, GameConstants.DeathReasons.GUN_SHOT);
            } else {
                WeaponHitZone zone = WeaponHitZone.resolve(
                        player, target, hitPoint(payload), payload.hitHeightRatio(), SemiAutoRifleItem.SHOOT_RANGE);
                int damage = SemiAutoRifleZoneDamage.damageOf(zone);
                WeaponHealthTracker.applyHit(player, target, GameConstants.DeathReasons.GUN_SHOT, damage);
            }
        } else {
            HorseDamageUtil.tryDamageHorse(hit, player, 8.0F, SemiAutoRifleItem.SHOOT_RANGE);
        }
    }

    private static net.minecraft.world.phys.Vec3 hitPoint(SemiAutoRifleShootPayload payload) {
        if (Float.isNaN(payload.hitX()) || Float.isNaN(payload.hitY()) || Float.isNaN(payload.hitZ())) {
            return null;
        }
        return new net.minecraft.world.phys.Vec3(payload.hitX(), payload.hitY(), payload.hitZ());
    }
}
