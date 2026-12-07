package io.qihai.content.combat;

/**
 * 射手步枪分区伤害。
 */
public final class SemiAutoRifleZoneDamage {

    /** 头部命中伤害 */
    public static final int HEAD = 50;
    /** 身体命中伤害 */
    public static final int BODY = 35;
    /** 四肢命中伤害 */
    public static final int LIMBS = 30;

    private SemiAutoRifleZoneDamage() {
    }

    public static int damageOf(WeaponHitZone zone) {
        return switch (zone) {
            case HEAD -> HEAD;
            case BODY -> BODY;
            case LIMBS -> LIMBS;
        };
    }
}
