package io.qihai.role;

import net.minecraft.server.level.ServerPlayer;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.events.ModifierRemoved;
import org.agmas.harpymodloader.modifiers.SREModifier;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * 清除玩家身上全部修饰符（触发 {@link ModifierRemoved} 后从 CCA 移除）。
 */
public final class PlayerModifierClear {

    private PlayerModifierClear() {
    }

    public static void clearAll(ServerPlayer player) {
        if (player == null || player.level() == null) {
            return;
        }
        WorldModifierComponent wmc = WorldModifierComponent.KEY.get(player.level());
        if (wmc == null) {
            return;
        }
        HashSet<SREModifier> current = wmc.getModifiers(player.getUUID());
        if (current == null || current.isEmpty()) {
            return;
        }
        List<SREModifier> snapshot = new ArrayList<>(current);
        for (SREModifier modifier : snapshot) {
            if (modifier == null) {
                continue;
            }
            ModifierRemoved.EVENT.invoker().removeModifier(player, modifier);
            wmc.removeModifier(player.getUUID(), modifier);
        }
    }
}
