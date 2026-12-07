package io.qihai.content.combat;

import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * 血条武器专用命中碰撞箱（不改变玩家实体碰撞箱）。
 * <p>
 * 以脚底中心为原点、面朝 +Z 为前方，随身体水平朝向旋转；蹲下时按当前身高相对 1.8 缩放。
 * 头部、躯干、左右臂、左右腿分开求交，取最近的一块。
 */
public final class WeaponHitbox {

    /** 站立身高，用于把当前碰撞箱高度折算成缩放。 */
    public static final double STANDING_HEIGHT = 1.8;

    private static final Part[] PARTS = {
            new Part(WeaponHitZone.HEAD, box(-0.25, 1.42, -0.25, 0.25, 1.95, 0.25)),
            new Part(WeaponHitZone.BODY, box(-0.25, 0.75, -0.20, 0.25, 1.48, 0.20)),
            new Part(WeaponHitZone.LIMBS, box(-0.72, 0.72, -0.15, -0.22, 1.50, 0.15)),
            new Part(WeaponHitZone.LIMBS, box(0.22, 0.72, -0.15, 0.72, 1.50, 0.15)),
            new Part(WeaponHitZone.LIMBS, box(-0.26, 0.0, -0.15, 0.02, 0.80, 0.15)),
            new Part(WeaponHitZone.LIMBS, box(-0.02, 0.0, -0.15, 0.26, 0.80, 0.15))
    };

    private WeaponHitbox() {
    }

    public record PartHit(WeaponHitZone zone, Vec3 pos) {
    }

    /**
     * 若分区盒比原版视线命中更近（或命中同一名玩家的壳层内侧），改用分区命中点。
     * 方块与其他实体仍以原版结果为准。
     */
    public static HitResult refine(Player shooter, HitResult vanilla, double range) {
        if (shooter == null || vanilla == null || shooter.level() == null) {
            return vanilla;
        }
        Vec3 eye = shooter.getEyePosition();
        Vec3 end = eye.add(shooter.getLookAngle().scale(range));
        double vanillaDist = vanilla.getLocation().distanceTo(eye);
        Player vanillaPlayer = vanilla instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof Player player ? player : null;

        Player bestPlayer = null;
        PartHit best = null;
        double bestDist = Double.MAX_VALUE;
        AABB search = shooter.getBoundingBox().inflate(range);
        for (Player candidate : shooter.level().getEntitiesOfClass(Player.class, search, player ->
                player != shooter && GameUtils.isPlayerAliveAndSurvivalIgnoreShitSplit(player))) {
            PartHit hit = clipRay(candidate, eye, end);
            if (hit == null) {
                continue;
            }
            double dist = hit.pos().distanceTo(eye);
            double slack = candidate == vanillaPlayer ? 1.25 : 0.0;
            if (dist > vanillaDist + slack) {
                continue;
            }
            if (dist < bestDist) {
                bestDist = dist;
                best = hit;
                bestPlayer = candidate;
            }
        }
        if (best == null || bestPlayer == null) {
            return vanilla;
        }
        return new EntityHitResult(bestPlayer, best.pos());
    }

    /** 射手视线与目标分区盒的最近交点；不相交则 null。 */
    public static PartHit clip(Player shooter, Player target, double range) {
        if (shooter == null || target == null || shooter == target) {
            return null;
        }
        Vec3 eye = shooter.getEyePosition();
        Vec3 end = eye.add(shooter.getLookAngle().scale(range));
        PartHit hit = clipRay(target, eye, end);
        if (hit == null) {
            return null;
        }
        if (hit.pos().distanceToSqr(eye) > range * range) {
            return null;
        }
        return hit;
    }

    /** 命中点落在哪一块分区盒上（含少量外扩）；不在任何盒内则 null。 */
    public static WeaponHitZone zoneAt(Player target, Vec3 world) {
        if (target == null || world == null) {
            return null;
        }
        Frame frame = frame(target);
        Vec3 local = frame.toLocal(world);
        WeaponHitZone found = null;
        for (Part part : PARTS) {
            if (part.box.inflate(0.08).contains(local)) {
                found = part.zone;
            }
        }
        return found;
    }

    private static PartHit clipRay(Player target, Vec3 worldStart, Vec3 worldEnd) {
        Frame frame = frame(target);
        Vec3 start = frame.toLocal(worldStart);
        Vec3 end = frame.toLocal(worldEnd);
        PartHit best = null;
        double bestDist = Double.MAX_VALUE;
        for (Part part : PARTS) {
            Optional<Vec3> clip = part.box.clip(start, end);
            if (clip.isEmpty()) {
                continue;
            }
            Vec3 world = frame.toWorld(clip.get());
            double dist = world.distanceToSqr(worldStart);
            if (dist < bestDist) {
                bestDist = dist;
                best = new PartHit(part.zone, world);
            }
        }
        return best;
    }

    private static Frame frame(Player target) {
        double scaleY = Math.max(0.2, target.getBbHeight() / STANDING_HEIGHT);
        double yawRad = Math.toRadians(target.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        Vec3 right = new Vec3(-Math.cos(yawRad), 0.0, -Math.sin(yawRad));
        return new Frame(target.position(), right, forward, scaleY);
    }

    private static AABB box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return new AABB(x0, y0, z0, x1, y1, z1);
    }

    private record Part(WeaponHitZone zone, AABB box) {
    }

    private record Frame(Vec3 feet, Vec3 right, Vec3 forward, double scaleY) {
        Vec3 toLocal(Vec3 world) {
            Vec3 delta = world.subtract(feet);
            return new Vec3(delta.dot(right), delta.y / scaleY, delta.dot(forward));
        }

        Vec3 toWorld(Vec3 local) {
            return feet.add(right.scale(local.x)).add(forward.scale(local.z)).add(0.0, local.y * scaleY, 0.0);
        }
    }
}
