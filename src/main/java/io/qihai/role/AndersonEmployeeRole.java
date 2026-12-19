package io.qihai.role;

import com.habitrain.core.api.role.v3.definition.RoleCompatibilityProfile;
import io.wifi.starrailexpress.api.EggRole;
import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;

/**
 * 安德森员工 — 中立独立胜利角色。
 * <p>
 * 自然刷新：继承 {@link EggRole}，仅在彩蛋局开启时参与刷新，
 * 且 {@code enableChance=10000}（万分之 10000 = 100%）。
 * 自然刷新人数门槛由 anderson_employee.json 的 min_players 控制。
 * <p>
 * 禁止角色自选卡选择（Core 2.1+ {@code canBeSelfSelected(false)}；更旧 Core 用 flag 兜底）；
 * {@code /forceRole} / 控制面板预定不受影响。
 * 本局出现时：其他中立改为随机平民身份，并额外刷新 1 杀手 + 1 警长阵营职业。
 * <p>
 * 胜利结算见 {@link AndersonEmployeeWinHandler}（不依赖 {@code CustomWinnerRole}）。
 */
public class AndersonEmployeeRole extends EggRole {

    public static final int COLOR = 0xFF4A6FA5;
    public AndersonEmployeeRole(ResourceLocation id) {
        super(
                id,
                COLOR,
                false,
                false,
                MoodType.FAKE,
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,
                true
        );
        this.setCanSeeCoin(true)
                .setNeutrals(true)
                .setCanSeeTeammateKillerRole(false)
                .setCanUseInstinctAndNightVision(false)
                .setDarknessImmune(false)
                // 受关灯 Blindness/Darkness；关灯不阻止奔跑（无额外清减速以外的限制）
                .setCanIgnoreBlackout(false)
                .setDefaultMax(1)
                // 万分之 10000（100%）；且不可被赌徒等随机出
                .setDefaultEnableChance(10000)
                .setCanBeRandomedByOtherRoles(false)
                .setCanSetSpawnInfoInConfig(false)
                // 允许被他人本能透视看到（默认 DEFAULT/DEFAULT）
                .setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.DEFAULT)
                .setRoleData(AndersonEmployeeRoleData::new);
        addFlag(RoleCompatibilityProfile.SELF_SELECT_DISABLED_FLAG);
    }

    /**
     * Habitrain applyCommonProfiles 可能在 roleFactory 之后把 canBeRandomed 盖回 true；
     * 赌徒池走 {@link SRERole#canBeRandomed()}，此处硬锁 false。
     */
    @Override
    public boolean canBeRandomed() {
        return false;
    }

    @Override
    public boolean canBeRandomedDefination() {
        return false;
    }

    @Override
    public SRERole setCanBeRandomedByOtherRoles(boolean flag) {
        this.canBeRandomed = false;
        return this;
    }
}
