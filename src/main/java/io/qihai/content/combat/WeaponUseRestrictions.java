package io.qihai.content.combat;

import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.content.item.HandCuffsItem;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 血量机制武器等使用限制（与主模组手铐及禁攻状态效果逻辑对齐）。
 */
public final class WeaponUseRestrictions {

    private WeaponUseRestrictions() {
    }

    /** 被手铐铐住或处于禁攻状态（如雷暴定身期间）时不可射击 / 换弹。 */
    public static boolean isBlocked(Player player) {
        if (player == null) {
            return true;
        }
        return HandCuffsItem.hasHandCuff(player)
                || (ModEffects.USED_BANED != null && player.hasEffect(ModEffects.USED_BANED));
    }
}

