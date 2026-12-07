package io.qihai.content.combat;

/**
 * 武器虚拟血条常量与有效血量推算。
 * <p>
 * 最大值为 {@link #MAX}。脱战 {@link #REGEN_DELAY_SECONDS} 秒后，
 * 每秒回复 {@link #REGEN_PER_SECOND} 点，直至回满。
 */
public final class WeaponHealth {

    /** 血条最大值 */
    public static final int MAX = 100;

    /** 脱战后开始回血的等待时间（秒） */
    public static final int REGEN_DELAY_SECONDS = 30;

    /** 开始回血后每秒回复量 */
    public static final int REGEN_PER_SECOND = 1;

    /**
     * 致命血条伤害被护盾、免疫一次的道具或技能挡下后，血条回到的数值。
     */
    public static final int SHIELD_RESTORE = 75;

    /**
     * 默认单次命中伤害（待定）。各武器通常使用自己的分区/固定伤害。
     */
    public static final int HIT_DAMAGE = 0;

    private WeaponHealth() {
    }

    public static int regenDelayTicks() {
        return REGEN_DELAY_SECONDS * 20;
    }

    /**
     * 由受伤时的基准血量与时间推算当前血量（脱战延迟后每秒回复）。
     *
     * @param baseHealth       最后一次受伤结算后的血量
     * @param lastHurtGameTime 最后一次受伤的游戏时间；{@code <= 0} 表示尚未受伤
     * @param gameTime         当前游戏时间
     */
    public static int getEffectiveHealth(int baseHealth, long lastHurtGameTime, long gameTime) {
        int max = MAX;
        int base = Math.max(0, Math.min(baseHealth, max));
        if (base >= max || lastHurtGameTime <= 0) {
            return base;
        }
        long regenStart = lastHurtGameTime + regenDelayTicks();
        if (gameTime <= regenStart) {
            return base;
        }
        long regained = ((gameTime - regenStart) / 20L) * (long) REGEN_PER_SECOND;
        long effective = base + regained;
        if (effective >= max) {
            return max;
        }
        return (int) effective;
    }
}
