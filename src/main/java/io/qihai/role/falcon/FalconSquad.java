package io.qihai.role.falcon;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.content.item.EmployeeCardItem;
import io.qihai.content.item.MagazineItem;
import io.qihai.content.item.PistolMagazineItem;
import io.qihai.content.item.SemiAutoRifleMagazineItem;
import io.qihai.register.QihaiItems;
import io.qihai.register.QihaiRoles;
import io.qihai.role.AndersonAllyGlowHandler;
import io.qihai.role.AndersonEmployeeSpawnTracker;
import io.qihai.role.AndersonLurkingDisguiseTracker;
import io.qihai.role.PlayerModifierClear;
import io.wifi.starrailexpress.api.role.RoleRuntime;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 猎鹰小队工具：五个 AR 猎鹰角色的统称、成员判定与召唤。
 * <p>
 * 小队成员均设置 {@code setCanBeRandomedByOtherRoles(false)}，
 * 因此不会进入赌徒等角色的随机池，也无法被失忆患者等角色复制。
 */
public final class FalconSquad {

    /** SRERole flag，标识猎鹰小队成员。 */
    public static final String FLAG = "falcon_squad";

    /** 征召改身份期间为 true（供工卡掉落等逻辑排除征召）。 */
    private static final ThreadLocal<Boolean> RECRUITING = ThreadLocal.withInitial(() -> false);

    private FalconSquad() {
    }

    /** 当前是否正在将玩家征召为猎鹰小队。 */
    public static boolean isRecruiting() {
        return Boolean.TRUE.equals(RECRUITING.get());
    }

    /** 员工卡等级（无卡视为 0）。 */
    public static int cardLevelOf(ServerPlayer summoner) {
        ItemStack card = EmployeeCardItem.findHeldCard(summoner);
        if (card == null) {
            return 0;
        }
        return EmployeeCardItem.getLevel(card);
    }

    /**
     * 按员工卡等级返回召唤人数下限：
     * 0 → 0；1–2 → 1；3–4 → 2；5 → 3。
     */
    public static int minSummonCountFor(ServerPlayer summoner) {
        return minSummonCountForLevel(cardLevelOf(summoner));
    }

    /**
     * 按员工卡等级返回召唤人数上限：
     * 0 → 1；1–2 → 2；3–4 → 3；5 → 4。
     */
    public static int maxSummonCountFor(ServerPlayer summoner) {
        return maxSummonCountForLevel(cardLevelOf(summoner));
    }

    public static int minSummonCountForLevel(int level) {
        if (level <= 0) {
            return 0;
        }
        if (level <= 2) {
            return 1;
        }
        if (level <= 4) {
            return 2;
        }
        return 3;
    }

    public static int maxSummonCountForLevel(int level) {
        if (level <= 0) {
            return 1;
        }
        if (level <= 2) {
            return 2;
        }
        if (level <= 4) {
            return 3;
        }
        return 4;
    }

    /** 按突击 → 死射 → 雷暴 → 急袭 → 侦查顺序返回五个角色。 */
    public static List<SRERole> members() {
        List<SRERole> list = new ArrayList<>(5);
        if (QihaiRoles.AR_FALCON_ASSAULT != null) {
            list.add(QihaiRoles.AR_FALCON_ASSAULT);
        }
        if (QihaiRoles.AR_FALCON_DEADSHOT != null) {
            list.add(QihaiRoles.AR_FALCON_DEADSHOT);
        }
        if (QihaiRoles.AR_FALCON_THUNDER != null) {
            list.add(QihaiRoles.AR_FALCON_THUNDER);
        }
        if (QihaiRoles.AR_FALCON_BLITZ != null) {
            list.add(QihaiRoles.AR_FALCON_BLITZ);
        }
        if (QihaiRoles.AR_FALCON_RECON != null) {
            list.add(QihaiRoles.AR_FALCON_RECON);
        }
        return list;
    }

    public static boolean isMember(SRERole role) {
        return role != null && role.isFlag(FLAG);
    }

    public static boolean isMember(ResourceLocation roleId) {
        if (roleId == null) {
            return false;
        }
        return roleId.equals(QihaiRoles.AR_FALCON_ASSAULT_ID)
                || roleId.equals(QihaiRoles.AR_FALCON_DEADSHOT_ID)
                || roleId.equals(QihaiRoles.AR_FALCON_THUNDER_ID)
                || roleId.equals(QihaiRoles.AR_FALCON_BLITZ_ID)
                || roleId.equals(QihaiRoles.AR_FALCON_RECON_ID);
    }

    /** 本局可召唤的已阵亡候选人数。 */
    public static int countDeadCandidates(ServerPlayer summoner) {
        return collectDeadCandidates(summoner).size();
    }

    /**
     * 引导开始时：向可征召死亡玩家发送远程链接（提示按 G 响应）。
     *
     * @return 收到提示的死亡玩家人数
     */
    public static int broadcastRemoteLinkToDeadPlayers(ServerPlayer summoner) {
        List<ServerPlayer> dead = collectDeadCandidates(summoner);
        Component link = Component.translatable("message.qihai.anderson.summon.remote_link")
                .withStyle(ChatFormatting.AQUA);
        for (ServerPlayer target : dead) {
            target.sendSystemMessage(link);
        }
        return dead.size();
    }

    /** 是否为可征召的死亡（旁观）玩家。 */
    public static boolean isEligibleDeadCandidate(ServerPlayer player) {
        if (player == null || !player.isSpectator() || PlayerParticipation.isActive(player)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null) {
            return false;
        }
        SRERole role = game.getRole(player);
        if (role == null || isMember(role)) {
            return false;
        }
        return !role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID);
    }

    /** 第一轮目标人数：工卡等级下限～上限之间随机（含端点）。 */
    public static int rollFirstWaveQuota(ServerPlayer summoner) {
        int min = minSummonCountFor(summoner);
        int max = maxSummonCountFor(summoner);
        int roleCap = Math.max(0, availableSquadRoles(summoner.serverLevel()).size());
        max = Math.min(max, Math.max(min, roleCap));
        if (max < min) {
            return Math.max(0, roleCap);
        }
        if (max == min) {
            return min;
        }
        return min + summoner.getRandom().nextInt(max - min + 1);
    }

    /**
     * 完成一轮召唤：
     * <ul>
     *   <li>第 1/2 轮：从 G 响应者中复活（不足则先复活已响应者）</li>
     *   <li>第 3 轮：强制从死亡玩家随机补满差额</li>
     * </ul>
     *
     * @return 本轮实际复活人数
     */
    public static int completeSummonWave(ServerPlayer summoner) {
        int wave = FalconSummonProgress.nextWave();
        int want;
        int assigned;
        // 仅安德森员工开启的远程链接才从 G 响应者复活；否则强制从死亡玩家补人
        boolean useResponders = wave <= 2 && FalconRemoteLinkTracker.isAndersonEmployeeLinkOpen();
        if (wave <= 1) {
            want = rollFirstWaveQuota(summoner);
            assigned = useResponders
                    ? reviveFromRespondersUpTo(summoner, want)
                    : forceReviveFromDeadUpTo(summoner, want);
        } else if (wave == 2) {
            want = FalconSummonProgress.remaining();
            assigned = useResponders
                    ? reviveFromRespondersUpTo(summoner, want)
                    : forceReviveFromDeadUpTo(summoner, want);
        } else {
            want = FalconSummonProgress.remaining();
            assigned = forceReviveFromDeadUpTo(summoner, want);
        }
        FalconSummonProgress.onWaveCompleted(wave, want, assigned);
        if (assigned > 0) {
            grantMechanicalRifleQh2ToActivatedRobots(summoner.serverLevel());
        }
        return assigned;
    }

    /** 从响应者中复活至多 {@code want} 人（响应不足时复活全部响应者）。 */
    public static int reviveFromRespondersUpTo(ServerPlayer summoner, int want) {
        if (want <= 0) {
            return 0;
        }
        List<SRERole> squad = availableSquadRoles(summoner.serverLevel());
        if (squad.isEmpty()) {
            return 0;
        }
        List<ServerPlayer> responders = new ArrayList<>();
        for (ServerPlayer p : FalconRemoteLinkTracker.onlineResponders(summoner.serverLevel())) {
            if (isEligibleDeadCandidate(p) && p != summoner) {
                responders.add(p);
            }
        }
        if (responders.isEmpty()) {
            return 0;
        }
        Collections.shuffle(responders);
        Collections.shuffle(squad);
        int count = Math.min(want, Math.min(responders.size(), squad.size()));
        List<Vec3> slots = adjacentSlots(summoner);
        for (int i = 0; i < count; i++) {
            reviveAsFalcon(responders.get(i), squad.get(i), slots.get(i % slots.size()));
        }
        return count;
    }

    /** 强制从可征召死亡玩家中随机复活至多 {@code want} 人。 */
    public static int forceReviveFromDeadUpTo(ServerPlayer summoner, int want) {
        if (want <= 0) {
            return 0;
        }
        List<SRERole> squad = availableSquadRoles(summoner.serverLevel());
        if (squad.isEmpty()) {
            return 0;
        }
        List<ServerPlayer> dead = collectDeadCandidates(summoner);
        if (dead.isEmpty()) {
            return 0;
        }
        Collections.shuffle(dead);
        Collections.shuffle(squad);
        int count = Math.min(want, Math.min(dead.size(), squad.size()));
        List<Vec3> slots = adjacentSlots(summoner);
        for (int i = 0; i < count; i++) {
            reviveAsFalcon(dead.get(i), squad.get(i), slots.get(i % slots.size()));
        }
        return count;
    }

    /** 尚未被存活玩家占用的猎鹰身份。 */
    public static List<SRERole> availableSquadRoles(ServerLevel level) {
        List<SRERole> all = members();
        if (level == null || all.isEmpty()) {
            return all;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return new ArrayList<>(all);
        }
        java.util.HashSet<ResourceLocation> taken = new java.util.HashSet<>();
        for (ServerPlayer p : level.players()) {
            if (!PlayerParticipation.isActive(p)) {
                continue;
            }
            SRERole role = game.getRole(p);
            if (isMember(role)) {
                taken.add(role.identifier());
            }
        }
        List<SRERole> free = new ArrayList<>();
        for (SRERole role : all) {
            if (!taken.contains(role.identifier())) {
                free.add(role);
            }
        }
        return free;
    }

    /**
     * 从本局已阵亡玩家中随机征召（旧逻辑，保留备用）。
     *
     * @return 成功召唤人数；不足下限时返回 -1
     */
    public static int summonFromDeadPlayers(ServerPlayer summoner) {
        int minCount = minSummonCountFor(summoner);
        List<ServerPlayer> dead = collectDeadCandidates(summoner);
        if (dead.size() < minCount) {
            return -1;
        }
        int maxCount = maxSummonCountFor(summoner);
        int count = minCount;
        int maxPick = Math.min(maxCount, dead.size());
        if (maxPick > minCount) {
            count += summoner.getRandom().nextInt(maxPick - minCount + 1);
        }
        return forceReviveFromDeadUpTo(summoner, count);
    }

    /**
     * 召唤者面朝方向的前、后、左、右各一格（水平）。
     * 顺序：前 → 后 → 左 → 右。
     */
    public static List<Vec3> adjacentSlots(ServerPlayer summoner) {
        float yawRad = summoner.getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yawRad);
        double fz = Mth.cos(yawRad);
        // 右方向 = 前方向顺时针 90°
        double rx = fz;
        double rz = -fx;

        double x = summoner.getX();
        double y = summoner.getY();
        double z = summoner.getZ();

        List<Vec3> slots = new ArrayList<>(4);
        slots.add(new Vec3(x + fx, y, z + fz)); // 前
        slots.add(new Vec3(x - fx, y, z - fz)); // 后
        slots.add(new Vec3(x - rx, y, z - rz)); // 左
        slots.add(new Vec3(x + rx, y, z + rz)); // 右
        return slots;
    }

    private static List<ServerPlayer> collectDeadCandidates(ServerPlayer summoner) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(summoner.level());
        List<ServerPlayer> dead = new ArrayList<>();
        for (ServerPlayer other : summoner.serverLevel().players()) {
            if (other == summoner) {
                continue;
            }
            if (!other.isSpectator()) {
                continue;
            }
            if (PlayerParticipation.isActive(other)) {
                continue;
            }
            SRERole role = game.getRole(other);
            if (role == null || isMember(role)) {
                continue;
            }
            if (role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID)) {
                continue;
            }
            dead.add(other);
        }
        return dead;
    }

    private static void reviveAsFalcon(ServerPlayer target, SRERole falconRole, Vec3 pos) {
        // 故意不清除原尸体
        target.getInventory().clearContent();
        GameUtils.revivePlayer(target, pos.x, pos.y, pos.z);
        RECRUITING.set(true);
        try {
            RoleUtils.changeRole(target, falconRole, true);
        } finally {
            RECRUITING.remove();
        }
        PlayerModifierClear.clearAll(target);
        AndersonAllyGlowHandler.grantHourGlow(target);
        // 激活猎鹰：清空背包后发放武器。急袭 QH3+手枪弹夹；死射射手步枪；其余机械步枪QH2型+弹夹。
        target.getInventory().clearContent();
        if (falconRole.identifier().equals(QihaiRoles.AR_FALCON_DEADSHOT_ID)) {
            grantSemiAutoRifle(target);
        } else if (falconRole.identifier().equals(QihaiRoles.AR_FALCON_BLITZ_ID)) {
            grantSemiAutoPistolQh3(target);
        } else {
            grantMechanicalRifle(target, "message.qihai.falcon_squad.got_rifle");
        }
        RoleRuntime.replay().recordPlayerRevival(target.getUUID(), falconRole);
        RoleUtils.sendWelcomeAnnouncement(target);
    }

    /**
     * 给予已激活的安德森潜伏伪装机器人机械步枪 QH2 型与一个步枪弹夹（不清空其背包）。
     * 员工召唤与机器人自召共用本局一次发放。
     */
    private static void grantMechanicalRifleQh2ToActivatedRobots(ServerLevel level) {
        if (level == null || !AndersonLurkingDisguiseTracker.hasActivatedRobot()) {
            return;
        }
        if (AndersonEmployeeSpawnTracker.isRobotFalconRifleGranted()) {
            return;
        }
        boolean grantedAny = false;
        for (ServerPlayer player : level.players()) {
            if (!AndersonLurkingDisguiseTracker.isActivated(player)) {
                continue;
            }
            if (!PlayerParticipation.isActive(player)) {
                continue;
            }
            giveOrDrop(player, new ItemStack(QihaiItems.MECHANICAL_RIFLE_MK2));
            giveOrDrop(player, MagazineItem.createFull());
            player.displayClientMessage(
                    Component.translatable("message.qihai.anderson.got_rifle_on_falcon")
                            .withStyle(ChatFormatting.GREEN),
                    true);
            grantedAny = true;
        }
        if (grantedAny) {
            AndersonEmployeeSpawnTracker.setRobotFalconRifleGranted(true);
        }
    }

    /** 发放机械步枪QH2型 + 2 个满弹弹夹。 */
    private static void grantMechanicalRifle(ServerPlayer player, String messageKey) {
        giveOrDrop(player, new ItemStack(QihaiItems.MECHANICAL_RIFLE_MK2));
        giveOrDrop(player, MagazineItem.createFull());
        giveOrDrop(player, MagazineItem.createFull());
        player.displayClientMessage(
                Component.translatable(messageKey).withStyle(ChatFormatting.GREEN),
                true);
    }

    /** 急袭：半自动手枪 QH3 型 + 2 个满弹手枪弹夹。 */
    private static void grantSemiAutoPistolQh3(ServerPlayer player) {
        giveOrDrop(player, new ItemStack(QihaiItems.SEMI_AUTO_PISTOL_MK3));
        giveOrDrop(player, PistolMagazineItem.createFull());
        giveOrDrop(player, PistolMagazineItem.createFull());
        player.displayClientMessage(
                Component.translatable("message.qihai.falcon_squad.got_pistol")
                        .withStyle(ChatFormatting.GREEN),
                true);
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static void grantSemiAutoRifle(ServerPlayer player) {
        giveOrDrop(player, new ItemStack(QihaiItems.SEMI_AUTO_RIFLE));
        giveOrDrop(player, SemiAutoRifleMagazineItem.createFull());
        player.displayClientMessage(
                Component.translatable("message.qihai.falcon_squad.got_semi_auto_rifle")
                        .withStyle(ChatFormatting.GREEN),
                true);
    }
}
