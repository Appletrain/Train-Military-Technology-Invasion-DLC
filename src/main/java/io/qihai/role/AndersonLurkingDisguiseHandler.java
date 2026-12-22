package io.qihai.role;

import io.qihai.QihaiMod;
import io.qihai.content.item.InfiniteConductorKey;
import io.qihai.content.item.PistolMagazineItem;
import io.qihai.network.AndersonLurkingDisguiseSyncS2CPayload;
import io.qihai.register.QihaiItems;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.role.RoleRuntime;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import io.wifi.starrailexpress.index.SREDataComponentTypes;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.harpymodloader.SREDisableManager;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.agmas.harpymodloader.events.OnGamePlayerRolesConfirm;
import org.agmas.noellesroles.content.item.LetterItem;
import org.agmas.noellesroles.init.ModItems;
import org.agmas.noellesroles.role.ModRoles;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 安德森潜伏伪装机器人：
 * <ul>
 *   <li>仅当本局已刷新安德森员工时，有 50% 概率从平民位刷新 1 名</li>
 *   <li>开局伪装：90% 随机无辜者身份，10% 警卫（场上已有警卫则回落无辜者）；玩家只收到伪装身份报幕</li>
 *   <li>因此可直接使用伪装身份的物品、技能与属性（真实 getRole 即为伪装职业）</li>
 *   <li>真实身份写入 {@link AndersonLurkingDisguiseTracker}</li>
 *   <li>激活后切回真实机器人职业并得知身份，将全部金币交给安德森员工；保留开局信件与房间钥匙，其余物品掉落，并发放半自动手枪 QH3 型与一个手枪弹夹</li>
 *   <li>也可右键场上激活信标自主激活</li>
 *   <li>游戏结束揭晓真实潜伏机器人身份（结算/回放不再显示伪装职业）</li>
 * </ul>
 */
public final class AndersonLurkingDisguiseHandler {

    /** 避免 changeRole 递归触发伪装。 */
    private static final Set<UUID> APPLYING = ConcurrentHashMap.newKeySet();
    /** 本局已有安德森员工时，刷新潜伏机器人的概率。 */
    private static final float SPAWN_CHANCE = 0.5f;
    /** 伪装为警卫的概率；其余为随机无辜者。 */
    private static final float GUARD_DISGUISE_CHANCE = 0.1f;

    private AndersonLurkingDisguiseHandler() {
    }

    public static void clearAll() {
        APPLYING.clear();
    }

    public static void register() {
        OnGameEnd.EVENT.register((level, game) -> {
            revealTrueIdentityForGameEnd(level, game);
            AndersonLurkingDisguiseTracker.clear();
            AndersonLurkingDisguiseSyncS2CPayload.syncAll();
            AndersonEmployeeCandleHandler.destroy();
            AndersonEmployeeSpawnTracker.clear();
        });
        OnGamePlayerRolesConfirm.EVENT.register(AndersonLurkingDisguiseHandler::onRolesConfirm);
        ModdedRoleAssigned.EVENT.register(AndersonLurkingDisguiseHandler::onRoleAssigned);
        AndersonActivationBeaconHandler.register();
    }

    /**
     * 结算揭晓：未激活的潜伏机器人改回真实身份，回放名单不再显示伪装职业。
     * 不发报幕、不触发伪装监听。
     */
    private static void revealTrueIdentityForGameEnd(ServerLevel level, SREGameWorldComponent game) {
        SRERole trueRole = QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT;
        if (level == null || trueRole == null) {
            return;
        }
        Set<UUID> ids = AndersonLurkingDisguiseTracker.unactivatedIds();
        if (ids.isEmpty()) {
            return;
        }
        for (UUID id : ids) {
            ServerPlayer player = level.getServer() != null
                    ? level.getServer().getPlayerList().getPlayer(id)
                    : null;
            if (alreadyTrueRole(game, player, id, trueRole)) {
                continue;
            }
            APPLYING.add(id);
            try {
                if (player != null) {
                    RoleUtils.changeRole(player, trueRole, false, false, false, true);
                } else if (game != null) {
                    game.addRole(id, trueRole);
                }
            } finally {
                APPLYING.remove(id);
            }
        }
        if (game != null) {
            RoleRuntime.replay().updateRolesFromComponent(game);
        }
        QihaiMod.LOGGER.info("Revealed lurking disguise robot true identity for {} player(s) at game end",
                ids.size());
    }

    private static boolean alreadyTrueRole(SREGameWorldComponent game, ServerPlayer player, UUID id, SRERole trueRole) {
        if (game == null || trueRole == null) {
            return false;
        }
        SRERole current = player != null ? game.getRole(player) : game.getRole(id);
        return current != null && current.identifier().equals(trueRole.identifier());
    }

    /** 潜伏机器人右键信标自主激活。 */
    public static boolean selfActivate(ServerPlayer robot) {
        return activateRobot(null, robot);
    }

    /**
     * 激活潜伏机器人：标记激活、切回真实职业、转交金币、保留开局信与钥匙并掉落其余物品、填充屏障、发放 QH3 与一个手枪弹夹、移除信标。
     *
     * @param employee 安德森员工（可为 null：自主激活时自动寻找场上员工接收金币）
     * @return true 若成功激活
     */
    public static boolean activateRobot(@Nullable ServerPlayer employee, ServerPlayer robot) {
        if (robot == null || !AndersonLurkingDisguiseTracker.isActivatable(robot)) {
            return false;
        }
        if (!PlayerParticipation.isActive(robot)) {
            return false;
        }
        if (employee != null && !PlayerParticipation.isActive(employee)) {
            return false;
        }
        SRERole trueRole = QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT;
        if (trueRole == null) {
            return false;
        }

        ServerPlayer coinReceiver = employee != null
                ? employee
                : findAndersonEmployee(robot.serverLevel());
        int transferred = coinReceiver != null
                ? transferAllCoins(robot, coinReceiver)
                : discardAllCoins(robot);

        AndersonLurkingDisguiseTracker.markActivated(robot.getUUID());
        AndersonLurkingDisguiseSyncS2CPayload.syncAll();
        APPLYING.add(robot.getUUID());
        try {
            // 切换为真实机器人职业与属性；随后整理背包
            RoleUtils.changeRole(robot, trueRole, false, false, false);
            PlayerModifierClear.clearAll(robot);
            refitActivatedInventory(robot);
            robot.containerMenu.broadcastChanges();
            RoleUtils.sendWelcomeAnnouncement(robot, trueRole);
        } finally {
            APPLYING.remove(robot.getUUID());
        }

        AndersonActivationBeaconHandler.destroy();
        AndersonEmployeeCandleHandler.refreshTracking();
        AndersonFactionFollowHandler.onRobotActivated(robot);

        if (employee != null) {
            employee.displayClientMessage(
                    Component.translatable("message.qihai.anderson.device_activated", transferred)
                            .withStyle(ChatFormatting.GREEN),
                    true);
            robot.displayClientMessage(
                    Component.translatable("message.qihai.anderson.device_activated.self", transferred)
                            .withStyle(ChatFormatting.GOLD),
                    true);
            QihaiMod.LOGGER.info(
                    "Anderson employee {} activated lurking robot {} (coins={})",
                    employee.getScoreboardName(),
                    robot.getScoreboardName(),
                    transferred);
        } else {
            robot.displayClientMessage(
                    Component.translatable("message.qihai.anderson.device_self_activated", transferred)
                            .withStyle(ChatFormatting.GOLD),
                    true);
            if (coinReceiver != null) {
                coinReceiver.displayClientMessage(
                        Component.translatable("message.qihai.anderson.device_activated", transferred)
                                .withStyle(ChatFormatting.GREEN),
                        true);
            }
            QihaiMod.LOGGER.info(
                    "Lurking robot {} self-activated via beacon (coins={} to {})",
                    robot.getScoreboardName(),
                    transferred,
                    coinReceiver != null ? coinReceiver.getScoreboardName() : "none");
        }
        AndersonSpectatorIdentityRestrict.onRobotActivated(robot.serverLevel());
        AndersonLurkingActivationFeedback.showAwaken(robot);
        return true;
    }

    /**
     * 保留开局信件（含赞助者替换外观）与房间钥匙，其余物品掉落
     * （含 STOP 后发放的无限乘务员钥匙 / 普通乘务员钥匙）；
     * 不再填充屏障；激活后由职业 {@code cantPickupItem} 禁止拾取掉落物。
     * 再发放半自动手枪 QH3 型与一个满弹手枪弹夹。
     */
    private static void refitActivatedInventory(ServerPlayer robot) {
        Inventory inventory = robot.getInventory();
        List<ItemStack> keep = new ArrayList<>();
        List<ItemStack> drop = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            classifyActivatedStack(stack, keep, drop);
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        ItemStack carried = robot.containerMenu.getCarried();
        if (!carried.isEmpty()) {
            classifyActivatedStack(carried, keep, drop);
            robot.containerMenu.setCarried(ItemStack.EMPTY);
        }
        int place = 0;
        for (ItemStack stack : keep) {
            place = nextKeeperSlot(place);
            if (place < 0) {
                drop.add(stack);
                continue;
            }
            inventory.setItem(place, stack);
            place++;
        }
        for (ItemStack stack : drop) {
            robot.drop(stack, false);
        }
        // 兜底：若乘务员钥匙仍留在身上（例如被其它逻辑回填），再强制爆出
        dropRemainingConductorKeys(robot);
        giveOrDrop(robot, new ItemStack(QihaiItems.SEMI_AUTO_PISTOL_MK3));
        giveOrDrop(robot, PistolMagazineItem.createFull());
        robot.displayClientMessage(
                Component.translatable("message.qihai.anderson.lurking.got_qh3")
                        .withStyle(ChatFormatting.GREEN),
                true);
    }

    /** 无限/普通乘务员钥匙一律掉落；仅开局信件与房间钥匙保留。 */
    private static void classifyActivatedStack(ItemStack stack, List<ItemStack> keep, List<ItemStack> drop) {
        if (isConductorKeyToDrop(stack)) {
            drop.add(stack.copy());
            return;
        }
        if (isStarterLetterOrKey(stack)) {
            keep.add(stack.copy());
            return;
        }
        drop.add(stack.copy());
    }

    /** STOP 阶段发放的无限乘务员钥匙，以及普通乘务员钥匙，激活时均应掉落。 */
    private static boolean isConductorKeyToDrop(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return InfiniteConductorKey.isInfiniteConductorKey(stack) || stack.is(ModItems.MASTER_KEY_P);
    }

    private static void dropRemainingConductorKeys(ServerPlayer robot) {
        Inventory inventory = robot.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!isConductorKeyToDrop(stack)) {
                continue;
            }
            inventory.setItem(slot, ItemStack.EMPTY);
            robot.drop(stack.copy(), false);
        }
        ItemStack carried = robot.containerMenu.getCarried();
        if (isConductorKeyToDrop(carried)) {
            robot.containerMenu.setCarried(ItemStack.EMPTY);
            robot.drop(carried.copy(), false);
        }
    }

    /** 开局发放的房间钥匙、信件，以及替换信件外观的赞助者物品（不含乘务员钥匙）。 */
    private static boolean isStarterLetterOrKey(ItemStack stack) {
        if (isConductorKeyToDrop(stack)) {
            return false;
        }
        return stack.is(TMMItems.KEY)
                || stack.getItem() instanceof LetterItem
                || stack.has(SREDataComponentTypes.SPONSOR_INTRO);
    }

    /** 快捷栏、主背包与副手（不含护甲栏）。 */
    private static int nextKeeperSlot(int from) {
        for (int slot = from; slot < 41; slot++) {
            if (slot <= 8 || (slot >= 9 && slot <= 35) || slot == 40) {
                return slot;
            }
        }
        return -1;
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Nullable
    private static ServerPlayer findAndersonEmployee(ServerLevel level) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null || QihaiRoles.ANDERSON_EMPLOYEE == null) {
            return null;
        }
        for (ServerPlayer p : level.players()) {
            if (!PlayerParticipation.isActive(p)) {
                continue;
            }
            if (game.isRole(p, QihaiRoles.ANDERSON_EMPLOYEE)) {
                return p;
            }
        }
        return null;
    }

    /** 将机器人全部金币转给安德森员工；无金币时返回 0。 */
    private static int transferAllCoins(ServerPlayer from, ServerPlayer to) {
        int balance = ShopEntry.Currency.MONEY.getBalance(from);
        if (balance <= 0) {
            return 0;
        }
        ShopEntry.Currency.MONEY.add(from, -balance);
        ShopEntry.Currency.MONEY.add(to, balance);
        return balance;
    }

    /** 无员工接收时清空机器人金币。 */
    private static int discardAllCoins(ServerPlayer from) {
        int balance = ShopEntry.Currency.MONEY.getBalance(from);
        if (balance <= 0) {
            return 0;
        }
        ShopEntry.Currency.MONEY.add(from, -balance);
        return balance;
    }

    private static void onRolesConfirm(ServerLevel serverWorld, Map<Player, SRERole> roleAssignments) {
        // 新一局分配开始时清空上一局残留
        AndersonLurkingDisguiseTracker.clear();
        rollSpawn(serverWorld, roleAssignments);
        for (Map.Entry<Player, SRERole> entry : roleAssignments.entrySet()) {
            SRERole assigned = entry.getValue();
            if (!isLurkingRobotRole(assigned)) {
                continue;
            }
            Player player = entry.getKey();
            SRERole disguise = pickDisguise(serverWorld.getRandom(), roleAssignments);
            AndersonLurkingDisguiseTracker.record(
                    player.getUUID(),
                    QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID,
                    disguise.identifier());
            entry.setValue(disguise);
            QihaiMod.LOGGER.info(
                    "Lurking disguise robot {} → disguise as {}",
                    player.getScoreboardName(),
                    disguise.identifier());
        }
        AndersonLurkingDisguiseSyncS2CPayload.syncAll();
    }

    /**
     * 无安德森员工时撤掉机器人；有员工时以 {@link #SPAWN_CHANCE} 从平民位补 1 名。
     * 职业池本身不刷新此角色（{@code setDefaultMax(0)}），避免与这次判定叠乘。
     */
    private static void rollSpawn(ServerLevel serverWorld, Map<Player, SRERole> roleAssignments) {
        List<Player> existing = new ArrayList<>();
        for (Map.Entry<Player, SRERole> entry : roleAssignments.entrySet()) {
            if (isLurkingRobotRole(entry.getValue())) {
                existing.add(entry.getKey());
            }
        }
        for (Player player : existing) {
            roleAssignments.put(player, TMMRoles.CIVILIAN);
        }

        boolean hasAnderson = roleAssignments.values().stream()
                .anyMatch(role -> role != null && role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID));
        if (!hasAnderson) {
            if (!existing.isEmpty()) {
                QihaiMod.LOGGER.info("Lurking disguise robot removed: Anderson Employee is absent");
            }
            return;
        }
        if (serverWorld.getRandom().nextFloat() >= SPAWN_CHANCE) {
            QihaiMod.LOGGER.info("Lurking disguise robot did not spawn (50% roll)");
            return;
        }

        List<Player> convertible = new ArrayList<>();
        for (Map.Entry<Player, SRERole> entry : roleAssignments.entrySet()) {
            if (isConvertibleCivilianSlot(entry.getValue())) {
                convertible.add(entry.getKey());
            }
        }
        if (convertible.isEmpty() || QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT == null) {
            QihaiMod.LOGGER.info("Lurking disguise robot roll succeeded, but no civilian slot is available");
            return;
        }
        Collections.shuffle(convertible, new java.util.Random(serverWorld.getRandom().nextLong()));
        Player chosen = convertible.get(0);
        roleAssignments.put(chosen, QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT);
        QihaiMod.LOGGER.info("Lurking disguise robot assigned to {}", chosen.getScoreboardName());
    }

    /** 可被替换为潜伏机器人的平民位：无辜者，且不是警长、杀手或中立。 */
    private static boolean isConvertibleCivilianSlot(SRERole role) {
        if (role == null) {
            return false;
        }
        return role.isInnocent() && !role.isVigilanteTeam() && !role.canUseKiller() && !role.isNeutrals();
    }

    /**
     * 处理中途强制分配机器人职业的情况（开局已在 rolesConfirm 替换，不会走到这里）。
     * 已激活的机器人保持真实身份，不再伪装。
     */
    private static void onRoleAssigned(ServerPlayer player, SRERole role) {
        if (!isLurkingRobotRole(role) || APPLYING.contains(player.getUUID())) {
            return;
        }
        if (AndersonLurkingDisguiseTracker.isActivated(player)) {
            return;
        }
        if (player.getServer() == null) {
            return;
        }
        player.getServer().execute(() -> applyDisguiseAfterAssign(player));
    }

    private static void applyDisguiseAfterAssign(ServerPlayer player) {
        if (APPLYING.contains(player.getUUID()) || AndersonLurkingDisguiseTracker.isActivated(player)) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        SRERole current = game != null ? game.getRole(player) : null;
        if (!isLurkingRobotRole(current)) {
            return;
        }
        Map<Player, SRERole> snapshot = snapshotAssignments(player.serverLevel());
        SRERole disguise = pickDisguise(player.getRandom(), snapshot);
        AndersonLurkingDisguiseTracker.record(
                player.getUUID(),
                QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID,
                disguise.identifier());
        APPLYING.add(player.getUUID());
        try {
            RoleUtils.changeRole(player, disguise, false, false, true);
            RoleUtils.sendWelcomeAnnouncement(player, disguise);
            QihaiMod.LOGGER.info(
                    "Lurking disguise robot {} (mid-game) → disguise as {}",
                    player.getScoreboardName(),
                    disguise.identifier());
        } finally {
            APPLYING.remove(player.getUUID());
        }
        AndersonLurkingDisguiseSyncS2CPayload.syncAll();
    }

    /**
     * 90% 随机无辜者，10% 警卫。
     * 警卫已占用、被禁用或不可用时回落无辜者，不再伪装义警。
     */
    private static SRERole pickDisguise(RandomSource random, Map<Player, SRERole> assignments) {
        Map<Player, SRERole> map = assignments != null ? assignments : Map.of();
        if (random.nextFloat() < GUARD_DISGUISE_CHANCE) {
            SRERole guard = pickGuardDisguise(map);
            if (guard != null) {
                return guard;
            }
        }
        return RandomInnocentCivilianPicker.pickOrCivilian(map);
    }

    @Nullable
    private static SRERole pickGuardDisguise(Map<Player, SRERole> assignments) {
        SRERole guard = ModRoles.GUARD;
        if (guard == null || SREDisableManager.isRoleDisabled(guard)) {
            return null;
        }
        boolean taken = assignments.values().stream()
                .anyMatch(r -> r != null && r.identifier().equals(guard.identifier()));
        return taken ? null : guard;
    }

    private static Map<Player, SRERole> snapshotAssignments(ServerLevel level) {
        Map<Player, SRERole> snapshot = new HashMap<>();
        if (level == null) {
            return snapshot;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return snapshot;
        }
        for (ServerPlayer p : level.players()) {
            SRERole role = game.getRole(p);
            if (role != null) {
                snapshot.put(p, role);
            }
        }
        return snapshot;
    }

    private static boolean isLurkingRobotRole(SRERole role) {
        return role != null
                && role.identifier().equals(QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID);
    }
}
