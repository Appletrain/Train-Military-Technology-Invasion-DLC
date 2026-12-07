package io.qihai.content.combat;

/**
 * 半自动手枪 / QH2 分区伤害。
 */
public final class SemiAutoPistolZoneDamage {

    /** 头部命中伤害 */
    public static final int HEAD = 25;
    /** 身体命中伤害 */
    public static final int BODY = 15;
    /** 四肢命中伤害 */
    public static final int LIMBS = 10;

    private SemiAutoPistolZoneDamage() {
    }

    public static int damageOf(WeaponHitZone zone) {
        return switch (zone) {
            case HEAD -> HEAD;
            case BODY -> BODY;
            case LIMBS -> LIMBS;
        };
    }
}
