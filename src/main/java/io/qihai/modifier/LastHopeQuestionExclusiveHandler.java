package io.qihai.modifier;

import io.qihai.register.QihaiModifiers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.events.ModifierAssigned;
import org.agmas.harpymodloader.events.ModifierRemoved;
import org.agmas.harpymodloader.modifiers.SREModifier;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * 「最后的希望？」独占与全场唯一：
 * <ul>
 *   <li>获得本修饰符时：清除该玩家其余全部修饰符</li>
 *   <li>已拥有本修饰符时又被分配其他修饰符：立刻移除后者</li>
 *   <li>全场最多 1 人持有：若已有持有者，撤销后来者的本修饰符（管理面板/指令兜底）</li>
 * </ul>
 */
public final class LastHopeQuestionExclusiveHandler {

    private LastHopeQuestionExclusiveHandler() {
    }

    public static void register() {
        ModifierAssigned.EVENT.register(LastHopeQuestionExclusiveHandler::onAssigned);
    }

    private static void onAssigned(Player player, SREModifier modifier) {
        if (!(player instanceof ServerPlayer serverPlayer) || modifier == null) {
            return;
        }
        if (QihaiModifiers.LAST_HOPE_QUESTION == null) {
            return;
        }
        if (modifier.equals(QihaiModifiers.LAST_HOPE_QUESTION)) {
            if (!claimUnique(serverPlayer)) {
                return;
            }
            stripOthers(serverPlayer);
            return;
        }
        WorldModifierComponent wmc = WorldModifierComponent.KEY.get(serverPlayer.level());
        if (wmc != null && wmc.isModifier(serverPlayer.getUUID(), QihaiModifiers.LAST_HOPE_QUESTION)) {
            removeOne(serverPlayer, wmc, modifier);
        }
    }

    /**
     * 全场唯一：若已有其他玩家持有「最后的希望？」，撤销本次分配并返回 false。
     */
    private static boolean claimUnique(ServerPlayer newlyAssigned) {
        WorldModifierComponent wmc = WorldModifierComponent.KEY.get(newlyAssigned.level());
        if (wmc == null || QihaiModifiers.LAST_HOPE_QUESTION == null) {
            return true;
        }
        UUID self = newlyAssigned.getUUID();
        for (ServerPlayer other : newlyAssigned.serverLevel().players()) {
            if (other == null || other.getUUID().equals(self)) {
                continue;
            }
            if (wmc.isModifier(other.getUUID(), QihaiModifiers.LAST_HOPE_QUESTION)) {
                removeOne(newlyAssigned, wmc, QihaiModifiers.LAST_HOPE_QUESTION);
                return false;
            }
        }
        return true;
    }

    /**
     * 管理面板等未触发 {@link ModifierAssigned} 的路径也可直接调用。
     */
    public static void enforce(ServerPlayer player) {
        if (player == null || QihaiModifiers.LAST_HOPE_QUESTION == null) {
            return;
        }
        WorldModifierComponent wmc = WorldModifierComponent.KEY.get(player.level());
        if (wmc == null || !wmc.isModifier(player.getUUID(), QihaiModifiers.LAST_HOPE_QUESTION)) {
            return;
        }
        stripOthers(player);
    }

    private static void stripOthers(ServerPlayer player) {
        WorldModifierComponent wmc = WorldModifierComponent.KEY.get(player.level());
        if (wmc == null || QihaiModifiers.LAST_HOPE_QUESTION == null) {
            return;
        }
        UUID uuid = player.getUUID();
        HashSet<SREModifier> current = wmc.getModifiers(uuid);
        if (current == null || current.isEmpty()) {
            return;
        }
        List<SREModifier> toRemove = new ArrayList<>();
        for (SREModifier mod : current) {
            if (mod != null && !mod.equals(QihaiModifiers.LAST_HOPE_QUESTION)) {
                toRemove.add(mod);
            }
        }
        for (SREModifier mod : toRemove) {
            removeOne(player, wmc, mod);
        }
    }

    private static void removeOne(ServerPlayer player, WorldModifierComponent wmc, SREModifier modifier) {
        if (modifier == null) {
            return;
        }
        ModifierRemoved.EVENT.invoker().removeModifier(player, modifier);
        wmc.clearModifier(player.getUUID(), modifier);
    }
}
