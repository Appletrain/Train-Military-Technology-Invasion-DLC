package io.qihai.role;

import com.habitrain.core.api.role.v3.definition.RoleCompatibilityProfile;
import io.qihai.role.falcon.ArFalconRole;
import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * 安德森潜伏伪装机器人。
 * <p>
 * 开局伪装：90% 为平民，10% 为警卫。玩家只得知伪装身份，并可使用其物品 / 技能 / 属性。
 * 可被安德森员工蹲下直视激活（双方不动 5 秒）；激活后得知真实身份，
 * 可与安德森员工互相透视；右键员工尸体打开其背包（只取不放）；不免疫黑暗致死。
 * 激活后 4 倍常规体力、双倍体力恢复速度；无本能透视 / 夜视；免疫黑暗致死与减速；仍受关灯视觉效果，关灯期间可奔跑；
 * 无法被标记类技能标记；无法被鹈鹕吞噬；无法拾取掉落物。
 * 真实身份见 {@link AndersonLurkingDisguiseTracker}。
 * 不进入常规职业池；仅当本局已刷新安德森员工时，有 50% 概率从平民位刷新。
 * 无法被赌徒等角色随机出，也无法被失忆患者等角色复制。
 */
public class AndersonLurkingDisguiseRobotRole extends NormalRole {

    public static final int COLOR = 0xFF5A6B7A;

    public AndersonLurkingDisguiseRobotRole(ResourceLocation id) {
        super(
                id,
                COLOR,
                false,
                false,
                MoodType.FAKE,
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS * ArFalconRole.STAMINA_MULTIPLIER,
                true
        );
        this.setDefaultMax(0)
                .setCanSeeCoin(true)
                .setCanBeRandomedByOtherRoles(false)
                .setCanUseInstinctAndNightVision(false)
                .setDarknessImmune(true)
                // 仍受关灯 Blindness/Darkness；仅靠清减速保证可奔跑
                .setCanIgnoreBlackout(false)
                // 激活后允许被他人本能透视看到
                .setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.DEFAULT)
                .setRoleData(AndersonLurkingDisguiseRobotRoleData::new);
        addFlag(RoleCompatibilityProfile.SELF_SELECT_DISABLED_FLAG);
    }

    @Override
    public void serverTick(ServerPlayer player) {
        ArFalconRole.applyDoubleStaminaRecovery(player, getMaxSprintTime(player));
    }

    @Override
    public void clientTick(Player player) {
        ArFalconRole.applyDoubleStaminaRecovery(player, getMaxSprintTime(player));
    }

    /**
     * 激活后（本职业即为真实身份）无法拾取地面掉落物。
     * 开局伪装阶段走伪装职业，不会走到这里。
     */
    @Override
    public Predicate<Item> cantPickupItem(Player player) {
        return item -> true;
    }

    /** 激活后可从安德森员工尸体取走物品（配合 {@link AndersonEmployeeCorpseLoot} 菜单）。 */
    @Override
    public boolean canTakePlayerBodyItem(Player player, Container container, int slot, ItemStack stack) {
        if (AndersonLurkingDisguiseTracker.isActivated(player)) {
            return true;
        }
        return super.canTakePlayerBodyItem(player, container, slot, stack);
    }

    /**
     * Habitrain applyCommonProfiles 可能在 roleFactory 之后把 canBeRandomed 盖回 true；
     * 赌徒 / 失忆患者等池走 {@link SRERole#canBeRandomed()}，此处硬锁 false。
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
