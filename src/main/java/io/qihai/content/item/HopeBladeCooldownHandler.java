package io.qihai.content.item;

import io.qihai.register.QihaiItems;
import io.wifi.starrailexpress.contract.combat.ItemCooldownModifierApi;
import io.wifi.starrailexpress.contract.combat.WeaponCombatEvents;
import io.wifi.starrailexpress.contract.combat.WeaponCombatEvents.MeleeActionKind;
import io.wifi.starrailexpress.contract.combat.WeaponCombatEvents.StabVerdict;
import io.wifi.starrailexpress.event.OnKillPlayerTriggered;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 希望之刃刺杀冷却强制为 0（走近战契约，不改上游 KnifeStabPayload）。
 * 刺杀校验进入 {@code killPlayer} 时，若光末羁留无弹则装填 1 发。
 */
public final class HopeBladeCooldownHandler {

    private HopeBladeCooldownHandler() {
    }

    public static void register() {
        // 在 ROLE_MECHANIC 之前写入，确保傀儡体等路径读到的已是 0
        WeaponCombatEvents.BEFORE_MELEE_COMBAT.register(
                WeaponCombatEvents.PHASE_SECURITY_GUARD,
                (ctx, current) -> {
                    if (ctx.actionKind() != MeleeActionKind.KNIFE_STAB) {
                        return current;
                    }
                    if (!(ctx.weaponStack().getItem() instanceof HopeBladeItem)) {
                        return current;
                    }
                    if (current.resolvedCooldownTicks() <= 0) {
                        return current;
                    }
                    return new StabVerdict.Proceed(
                            current.resolvedTarget(),
                            0,
                            current.consumeWeaponStack(),
                            current.bypassMeleeImmunity());
                });

        // 兜底：若冷却落在 KNIFE / 希望之刃条目上，仍压成 0
        ItemCooldownModifierApi.AFTER_ROLE_RULES.register((player, item, original, scaled) ->
                isHopeBladeCooldown(player, item) ? 0 : scaled);

        OnKillPlayerTriggered.EVENT.register((victim, spawnBody, killer, deathReason, forceDeath) -> {
            if (!(killer instanceof ServerPlayer attacker)) {
                return TrueFalseResult.PASS;
            }
            if (!(attacker.getMainHandItem().getItem() instanceof HopeBladeItem)) {
                return TrueFalseResult.PASS;
            }
            if (!GameConstants.DeathReasons.KNIFE.equals(deathReason)) {
                return TrueFalseResult.PASS;
            }
            LightEndStayItem.reloadIfEmpty(attacker);
            return TrueFalseResult.PASS;
        });
    }

    private static boolean isHopeBladeCooldown(Player player, Item item) {
        if (item instanceof HopeBladeItem) {
            return true;
        }
        if (item != TMMItems.KNIFE) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        return (QihaiItems.HOPE_BLADE != null && main.is(QihaiItems.HOPE_BLADE))
                || main.getItem() instanceof HopeBladeItem;
    }
}
