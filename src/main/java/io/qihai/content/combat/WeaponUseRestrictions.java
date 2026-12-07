package io.qihai.content.combat;

import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.content.item.HandCuffsItem;

/**
 * 血量机制武器等使用限制（与主模组手铐逻辑对齐）。
 */
public final class WeaponUseRestrictions {

    private WeaponUseRestrictions() {
    }

    /** 被手铐铐住时不可射击 / 换弹。 */
    public static boolean isBlocked(Player player) {
        return player != null && HandCuffsItem.hasHandCuff(player);
    }
}
