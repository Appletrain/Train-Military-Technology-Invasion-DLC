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
 * 「最后的希望？」独占：拥有者不得同时持有其他修饰符。
 * <ul>
 *   <li>获得本修饰符时：清除该玩家其余全部修饰符</li>
 *   <li>已拥有本修饰符时又被分配其他修饰符：立刻移除后者</li>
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
            stripOthers(serverPlayer);
            return;
        }
        WorldModifierComponent wmc = WorldModifierComponent.KEY.get(serverPlayer.level());
        if (wmc != null && wmc.isModifier(serverPlayer.getUUID(), QihaiModifiers.LAST_HOPE_QUESTION)) {
            removeOne(serverPlayer, wmc, modifier);
        }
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
        wmc.removeModifier(player.getUUID(), modifier);
    }
}
