package io.qihai.content.combat;

/**
 * 机械步枪 / QH2 分区伤害。
 */
public final class MechanicalRifleZoneDamage {

    /** 头部命中伤害 */
    public static final int HEAD = 35;
    /** 身体命中伤害 */
    public static final int BODY = 25;
    /** 四肢命中伤害 */
    public static final int LIMBS = 15;

    private MechanicalRifleZoneDamage() {
    }

    public static int damageOf(WeaponHitZone zone) {
        return switch (zone) {
            case HEAD -> HEAD;
            case BODY -> BODY;
            case LIMBS -> LIMBS;
        };
    }
}
