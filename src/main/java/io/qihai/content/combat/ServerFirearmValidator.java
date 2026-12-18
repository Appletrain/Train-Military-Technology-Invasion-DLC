package io.qihai.content.combat;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.content.entity.TrainingDummyFakePlayer;
import io.qihai.content.item.TrainingGroundZone;
import io.qihai.network.QihaiNetCodecs;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.content.entity.CanyuesaHorseEntity;
import org.agmas.noellesroles.content.entity.MorphlingKnifeDummyEntity;
import org.agmas.noellesroles.content.entity.PigeonEntity;
import org.agmas.noellesroles.content.entity.PuppeteerBodyEntity;
import org.agmas.noellesroles.content.entity.RainbowHorseEntity;
import org.agmas.noellesroles.content.entity.SuperPigHorseEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * 服务端权威枪械开火校验器：
 * <ul>
 *   <li>拦截死亡/旁观者、手铐/禁攻状态、{@link SRERole#onUseGun} 限制与高频发包洪泛</li>
 *   <li>拦截自伤、跨训练场越界、超射程、360° 静默自瞄（带延迟容差的视线射线 AABB 相交校验）以及穿墙射击（多点方块碰撞遮挡校验）</li>
 * </ul>
 */
public final class ServerFirearmValidator {

    /** 兼顾约 200ms 网络延迟移动与肢体外扩的受击盒容差（格），同时严格拒绝背身/屏幕外伪造目标 ID。 */
    public static final double RAY_AIM_TOLERANCE = 0.75;
    private static final double WALL_OCCLUSION_EPSILON = 0.35;

    private ServerFirearmValidator() {
    }

    public static boolean canFire(@Nullable ServerPlayer shooter, String rateChannel, long minIntervalMs) {
        if (shooter == null || shooter.isRemoved() || !shooter.isAlive() || shooter.isSpectator()) {
            return false;
        }
        if (!PlayerParticipation.isActive(shooter) && !shooter.isCreative()) {
            return false;
        }
        if (WeaponUseRestrictions.isBlocked(shooter)) {
            return false;
        }
        if (minIntervalMs > 0
                && !(shooter instanceof TrainingDummyFakePlayer)
                && !QihaiNetCodecs.allowRateLimited(shooter, rateChannel, minIntervalMs)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.getNullable(shooter.level());
        SRERole role = game != null ? game.getRole(shooter) : null;
        return role == null || role.onUseGun(shooter);
    }

    @Nullable
    public static Entity validateHitTarget(
            @Nullable ServerPlayer shooter, int clientTargetId, double maxRange, boolean playersOnly) {
        if (shooter == null || clientTargetId < 0 || maxRange <= 0.0) {
            return null;
        }
        Entity candidate = shooter.serverLevel().getEntity(clientTargetId);
        if (candidate == null || candidate == shooter || !candidate.isAlive() || candidate.isSpectator()) {
            return null;
        }
        if (!TrainingGroundZone.canAffect(shooter, candidate)) {
            return null;
        }
        if (candidate instanceof Player targetPlayer) {
            if (!GameUtils.isPlayerAliveAndSurvivalIgnoreShitSplit(targetPlayer)) {
                return null;
            }
        } else if (playersOnly || !isShootableNonPlayer(candidate)) {
            return null;
        }

        Vec3 eye = shooter.getEyePosition();
        double maxDistWithSlack = maxRange + 1.5;
        if (eye.distanceToSqr(candidate.getBoundingBox().getCenter()) > maxDistWithSlack * maxDistWithSlack) {
            return null;
        }

        Vec3 look = shooter.getLookAngle();
        Vec3 rayEnd = eye.add(look.scale(maxRange + 1.0));
        AABB aimBox = candidate.getBoundingBox().inflate(RAY_AIM_TOLERANCE);
        Optional<Vec3> rayHit = aimBox.contains(eye) ? Optional.of(eye) : aimBox.clip(eye, rayEnd);
        if (rayHit.isEmpty()) {
            return null;
        }

        if (!hasLineOfSight(shooter, eye, rayHit.get(), candidate)) {
            return null;
        }
        return candidate;
    }

    public static boolean isShootableNonPlayer(@Nullable Entity entity) {
        return entity instanceof PuppeteerBodyEntity
                || entity instanceof PigeonEntity
                || entity instanceof MorphlingKnifeDummyEntity
                || entity instanceof RainbowHorseEntity
                || entity instanceof CanyuesaHorseEntity
                || entity instanceof SuperPigHorseEntity;
    }

    private static boolean hasLineOfSight(ServerPlayer shooter, Vec3 eye, Vec3 aimHitPoint, Entity target) {
        if (isUnoccludedRay(shooter, eye, aimHitPoint)) {
            return true;
        }
        if (isUnoccludedRay(shooter, eye, target.getEyePosition())) {
            return true;
        }
        return isUnoccludedRay(shooter, eye, target.getBoundingBox().getCenter());
    }

    private static boolean isUnoccludedRay(ServerPlayer shooter, Vec3 from, Vec3 to) {
        double targetDist = from.distanceTo(to);
        if (targetDist <= WALL_OCCLUSION_EPSILON) {
            return true;
        }
        BlockHitResult blockHit = shooter.level().clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        if (blockHit.getType() == HitResult.Type.MISS) {
            return true;
        }
        double blockDist = from.distanceTo(blockHit.getLocation());
        return blockDist + WALL_OCCLUSION_EPSILON >= targetDist;
    }
}
