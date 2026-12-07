package io.qihai.content.admin;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;
import org.agmas.noellesroles.role.BounsRoles;
import org.agmas.noellesroles.role.ModRoles;
import org.agmas.noellesroles.role.touhou.THMiscRoles;

import java.util.HashSet;
import java.util.Set;

/** 背包/商店界面用头像点选目标的身份。 */
public final class DummyShopAvatarRoles {

    private DummyShopAvatarRoles() {
    }

    public static boolean usesShopAvatars(String roleId) {
        return usesShopAvatars(parse(roleId));
    }

    public static boolean usesShopAvatars(ResourceLocation roleId) {
        if (roleId == null) {
            return false;
        }
        SRERole role = TMMRoles.ROLES.get(roleId);
        if (role != null && role.getAddChild() != null) {
            return true;
        }
        return ids().contains(roleId);
    }

    private static ResourceLocation parse(String roleId) {
        if (roleId == null || roleId.isBlank()) {
            return null;
        }
        return ResourceLocation.tryParse(roleId);
    }

    private static Set<ResourceLocation> ids() {
        Set<ResourceLocation> ids = new HashSet<>();
        add(ids, ModRoles.EXAMPLER_ID);
        add(ids, ModRoles.EXECUTIONER_ID);
        add(ids, ModRoles.MANIPULATOR_ID);
        add(ids, ModRoles.MORPHLING_ID);
        add(ids, ModRoles.PARTY_KILLER_ID);
        add(ids, ModRoles.SILENCER_ID);
        add(ids, ModRoles.SWAPPER_ID);
        add(ids, ModRoles.VOODOO_ID);
        add(ids, ModRoles.WARLOCK_ID);
        add(ids, ModRoles.WIZARD_ID);
        add(ids, ModRoles.AMON_ID);
        add(ids, ModRoles.MORTICIAN_BODYMAKER_ID);
        add(ids, BounsRoles.LENGXIAO_ID);
        add(ids, THMiscRoles.SHIKIEIKI_ID);
        return ids;
    }

    private static void add(Set<ResourceLocation> ids, ResourceLocation id) {
        if (id != null) {
            ids.add(id);
        }
    }
}
