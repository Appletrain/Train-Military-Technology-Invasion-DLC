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
     * 优先用射手视线与 {@link WeaponHitbox} 的交点；
     * 否则用落在分区盒上的客户端命中点；再否则按高度比例，最后视为身体。
     */
    public static WeaponHitZone resolve(ServerPlayer shooter, ServerPlayer target,
                                        Vec3 clientHit, float clientRatio, double range) {
        WeaponHitbox.PartHit serverHit = WeaponHitbox.clip(shooter, target, range);
        if (serverHit != null) {
            return serverHit.zone();
        }
        if (clientHit != null) {
            WeaponHitZone fromClient = WeaponHitbox.zoneAt(target, clientHit);
            if (fromClient != null) {
                return fromClient;
            }
        }
        if (clientRatio >= 0f && clientRatio <= 1f) {
            return fromHeightRatio(clientRatio);
        }
        return BODY;
    }
}
