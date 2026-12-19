package io.qihai.role.lasthope;

import io.qihai.content.item.HopeJetpackItem;
import io.qihai.register.QihaiItems;
import io.wifi.starrailexpress.cca.AreasWorldComponent;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import io.wifi.starrailexpress.api.RoleSelectionRules;
import io.wifi.starrailexpress.api.TMMRoles;
import org.agmas.noellesroles.role.ModRoles;

/**
 * 「最后的希望」空中图装备：无限耐久喷气背包（飞行员上升速度）、无限耐久鞘翅、10 烟花火箭。
 * 判定与原先「影隼可刷新」空中图一致。
 */
public final class LastHopeAirGearHandler {

    private LastHopeAirGearHandler() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                HopeJetpackItem.tickEffect(player);
            }
        });
    }

    /** 本图会刷新影隼时发放空中装备。 */
    public static void grantIfAirMap(ServerPlayer player) {
        if (player == null || !mapCanSpawnShadowFalcon(player)) {
            return;
        }
        if (QihaiItems.HOPE_JETPACK != null) {
            player.getInventory().add(LastHopeKit.mark(HopeJetpackItem.createStack()));
        }
        ItemStack elytra = new ItemStack(Items.ELYTRA);
        elytra.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        player.getInventory().add(LastHopeKit.mark(elytra));
        player.getInventory().add(LastHopeKit.mark(new ItemStack(Items.FIREWORK_ROCKET, 10)));
    }

    /**
     * 当前地图是否会刷新影隼：地图未禁用且角色符合本局抽取规则。
     */
    public static boolean mapCanSpawnShadowFalcon(ServerPlayer player) {
        AreasWorldComponent areas = AreasWorldComponent.KEY.get(player.level());
        if (areas == null) {
            return false;
        }
        if (areas.disabledRoles != null
                && areas.disabledRoles.contains(ModRoles.SHADOW_FALCON_ID.toString())) {
            return false;
        }
        return RoleSelectionRules.roundMaximum(TMMRoles.getRole(ModRoles.SHADOW_FALCON_ID)) > 0;
    }
}
