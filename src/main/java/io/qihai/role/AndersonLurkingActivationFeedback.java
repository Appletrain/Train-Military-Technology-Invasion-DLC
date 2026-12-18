package io.qihai.role;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.content.item.InfiniteConductorKey;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnKillPlayerTriggered;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.game.ServerTaskInfoClasses;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 未激活潜伏伪装机器人攻击安德森员工：本次攻击免疫，并向攻击者弹出 {@code STOP!}。
 * STOP！结束后：物品栏上方提示「前往进行自激活」、发放无限乘务员钥匙。
 * 员工或信标激活后：向机器人弹出 {@code 醒来！}。
 */
public final class AndersonLurkingActivationFeedback {

    /** 与 showTitle 的 (fadeIn, stay, fadeOut) 一致，提示完全结束后再结算。 */
    private static final int STOP_TITLE_TICKS = 5 + 40 + 10;

    private static final Set<UUID> AFTERMATH_SCHEDULED = ConcurrentHashMap.newKeySet();

    private AndersonLurkingActivationFeedback() {
    }

    public static void clearAll() {
        AFTERMATH_SCHEDULED.clear();
    }

    public static void register() {
        InfiniteConductorKey.register();
        OnKillPlayerTriggered.EVENT.register((victim, spawnBody, killer, deathReason, forceDeath) -> {
            if (forceDeath || !shouldBlockAttack(killer, victim)) {
                return TrueFalseResult.PASS;
            }
            showStop((ServerPlayer) killer);
            return TrueFalseResult.FALSE;
        });
        AttackEntityCallback.EVENT.register((attacker, level, hand, entity, hitResult) -> {
            if (level.isClientSide() || !(attacker instanceof ServerPlayer shooter)
                    || !(entity instanceof ServerPlayer target)) {
                return InteractionResult.PASS;
            }
            if (!shouldBlockAttack(shooter, target)) {
                return InteractionResult.PASS;
            }
            showStop(shooter);
            return InteractionResult.FAIL;
        });
    }

    /** 武器虚拟血条命中前调用：若应免疫则弹出 STOP! 并返回 true。 */
    public static boolean blockWeaponHit(ServerPlayer shooter, ServerPlayer target) {
        if (!shouldBlockAttack(shooter, target)) {
            return false;
        }
        showStop(shooter);
        return true;
    }

    /** 激活成功后向机器人弹出「醒来！」。 */
    public static void showAwaken(ServerPlayer robot) {
        if (robot == null) {
            return;
        }
        AFTERMATH_SCHEDULED.remove(robot.getUUID());
        showTitle(robot, Component.translatable("message.qihai.anderson.lurking.awaken")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    private static boolean shouldBlockAttack(Player attacker, Player victim) {
        if (!(attacker instanceof ServerPlayer shooter) || !(victim instanceof ServerPlayer target)) {
            return false;
        }
        if (!PlayerParticipation.isActive(shooter) || !PlayerParticipation.isActive(target)) {
            return false;
        }
        if (!AndersonLurkingDisguiseTracker.isActivatable(shooter)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(target.level());
        return game != null
                && QihaiRoles.ANDERSON_EMPLOYEE != null
                && game.isRole(target, QihaiRoles.ANDERSON_EMPLOYEE);
    }

    private static void showStop(ServerPlayer player) {
        showTitle(player, Component.translatable("message.qihai.anderson.lurking.stop")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        scheduleAftermath(player);
    }

    private static void scheduleAftermath(ServerPlayer player) {
        UUID id = player.getUUID();
        if (AndersonLurkingDisguiseTracker.hasStopAftermath(player) || !AFTERMATH_SCHEDULED.add(id)) {
            return;
        }
        GameUtils.serverAsynTaskLists.add(new ServerTaskInfoClasses.SchedulerTask(STOP_TITLE_TICKS, () -> {
            AFTERMATH_SCHEDULED.remove(id);
            ServerPlayer online = player.server.getPlayerList().getPlayer(id);
            if (online == null
                    || !AndersonLurkingDisguiseTracker.isActivatable(online)
                    || !PlayerParticipation.isActive(online)) {
                return;
            }
            applyAftermath(online);
        }));
    }

    private static void applyAftermath(ServerPlayer robot) {
        AndersonLurkingDisguiseTracker.markStopAftermath(robot.getUUID());
        robot.displayClientMessage(
                Component.translatable("message.qihai.anderson.lurking.go_self_activate")
                        .withStyle(ChatFormatting.YELLOW),
                true);
        InfiniteConductorKey.grantIfAbsent(robot);
    }

    private static void showTitle(ServerPlayer player, Component title) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
    }
}
