package io.qihai.content.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 武器命中分区：头部 / 身体 / 四肢。
 * <p>
 * 血条武器对玩家的命中使用 {@link WeaponHitbox} 的头、躯干、手臂、腿分区盒。
 * 高度比例只在没有命中点时作兜底。
 */
public enum WeaponHitZone {
    HEAD,
    BODY,
    LIMBS;

    /** 碰撞箱高度比例：此值及以上视为头部（约头部方块，不含上胸） */
    public static final float HEAD_MIN_RATIO = 0.82f;
    /** 碰撞箱高度比例：低于此值视为腿 */
    public static final float LEG_MAX_RATIO = 0.42f;
    /** 正面命中时，横向偏离中线超过半宽的该比例视为手臂 */
    public static final double ARM_LATERAL_RATIO = 0.55;

    /**
     * 仅按高度比例划分（无法区分手臂与身体）。
     *
     * @param heightRatio {@code (hitY - bbMinY) / bbHeight}，建议限制在 {@code [0, 1]}
     */
    public static WeaponHitZone fromHeightRatio(float heightRatio) {
        float r = Math.max(0f, Math.min(1f, heightRatio));
        if (r >= HEAD_MIN_RATIO) {
            return HEAD;
        }
        if (r < LEG_MAX_RATIO) {
            return LIMBS;
        }
        return BODY;
    }

    /** 按命中点区分头、身、手臂与腿。玩家走分区碰撞箱，其他实体按高度比例。 */
    public static WeaponHitZone fromHit(Entity entity, Vec3 hit) {
        if (entity instanceof net.minecraft.world.entity.player.Player player) {
            WeaponHitZone zone = WeaponHitbox.zoneAt(player, hit);
            if (zone != null) {
                return zone;
            }
        }
        return fromHeightRatio(heightRatio(entity, hit));
    }

    /** 命中点在实体碰撞箱内的高度比例 {@code [0,1]}。 */
    public static float heightRatio(Entity entity, Vec3 hit) {
        AABB box = entity.getBoundingBox();
        double height = box.getYsize();
        if (height <= 1.0E-4) {
            return 0.5f;
        }
        float ratio = (float) ((hit.y - box.minY) / height);
        return Math.max(0f, Math.min(1f, ratio));
    }

    /**
     * 服务端权威分区判定（不信任客户端上报的 hitX/hitY/hitZ 或 hitHeightRatio，彻底杜绝爆头伪造）：
     * <ol>
     *   <li>优先取服务端射手视线与 {@link WeaponHitbox} 精确分区盒的交点</li>
     *   <li>若因网络延迟擦过精确子盒外侧（但仍在 {@link ServerFirearmValidator} 容差盒内），取射手视线上距目标中心最近点按高度比例判定</li>
     * </ol>
     */
    public static WeaponHitZone resolveAuthoritative(ServerPlayer shooter, ServerPlayer target, double range) {
        if (shooter == null || target == null) {
            return BODY;
        }
        WeaponHitbox.PartHit serverHit = WeaponHitbox.clip(shooter, target, range);
        if (serverHit != null) {
            return serverHit.zone();
        }
        Vec3 eye = shooter.getEyePosition();
        Vec3 dir = shooter.getLookAngle();
        Vec3 center = target.getBoundingBox().getCenter();
        double t = Math.max(0.0, Math.min(range, center.subtract(eye).dot(dir)));
        Vec3 closestOnRay = eye.add(dir.scale(t));
        WeaponHitZone nearZone = WeaponHitbox.zoneAt(target, closestOnRay);
        if (nearZone != null) {
            return nearZone;
        }
        return fromHeightRatio(heightRatio(target, closestOnRay));
    }
}

