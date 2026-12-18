package io.qihai.role.falcon;

import com.habitrain.core.api.role.v2.definition.RoleCompatibilityProfile;
import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.util.PlayerStaminaGetter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.agmas.noellesroles.init.ModEffects;

import java.util.function.Predicate;

/**
 * 猎鹰小队成员基类。
 * <p>
 * 五个 AR 猎鹰角色并称为「猎鹰小队」：
 * <ul>
 *   <li>无法被赌徒等角色随机出（{@link #setCanBeRandomedByOtherRoles(false)}）</li>
 *   <li>无法被失忆患者等角色复制（同上，API 共用）</li>
 * </ul>
 * 具体机制由各子类 / 设计者后续填写；默认不刷出。
 * 4 倍常规体力、双倍体力恢复速度；无本能透视 / 夜视；免疫黑暗致死与减速；仍受关灯视觉效果，关灯期间可奔跑；
 * 无法被标记类技能标记；无法被鹈鹕吞噬。无法拾取掉落物。
 */
public abstract class ArFalconRole extends NormalRole {

    /** 相对平民的体力上限倍率 */
    public static final int STAMINA_MULTIPLIER = 4;
    /**
     * 相对常规的额外恢复量（tick）。
     * 引擎基础恢复为 0.4/tick；再加等量即可实现双倍恢复。
     */
    private static final float EXTRA_STAMINA_RECOVERY = 0.4f;

    protected ArFalconRole(ResourceLocation id, int color) {
        super(id, color, false, false, MoodType.FAKE,
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS * STAMINA_MULTIPLIER, true);
        this.setDefaultMax(0)
                .setCanSeeCoin(true)
                .setCanUseInstinctAndNightVision(false)
                .setDarknessImmune(true)
                // 仍受关灯 Blindness/Darkness；仅靠清减速保证可奔跑
                .setCanIgnoreBlackout(false)
                // 允许被他人本能透视看到
                .setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.DEFAULT)
                .setCanBeRandomedByOtherRoles(false)
                .addFlag(FalconSquad.FLAG);
        addFlag(RoleCompatibilityProfile.SELF_SELECT_DISABLED_FLAG);
    }

    @Override
    public void serverTick(ServerPlayer player) {
        applyDoubleStaminaRecovery(player, getMaxSprintTime(player));
    }

    @Override
    public void clientTick(Player player) {
        applyDoubleStaminaRecovery(player, getMaxSprintTime(player));
    }

    /** 猎鹰入场后无法拾取地面掉落物。 */
    @Override
    public Predicate<Item> cantPickupItem(Player player) {
        return item -> true;
    }

    /**
     * 在引擎常规恢复之外再补一份基础恢复，使非冲刺时总恢复速度为常规的两倍。
     * 客户端与服务端各自独立结算体力，两侧都需要执行。
     *
     * @param baseMaxSprint 职业基础体力上限（tick），不含药水倍率
     */
    public static void applyDoubleStaminaRecovery(Player player, float baseMaxSprint) {
        if (!PlayerParticipation.isActive(player) || player.isSprinting()) {
            return;
        }
        if (!(player instanceof PlayerStaminaGetter stamina)) {
            return;
        }
        float current = stamina.starrailexpress$getStamina();
        if (current < 0f) {
            return;
        }
        float max = baseMaxSprint * ModEffects.getStaminaCapacityMultiplier(player);
        if (current >= max) {
            return;
        }
        stamina.starrailexpress$setStamina(Math.min(current + EXTRA_STAMINA_RECOVERY, max));
    }
}
