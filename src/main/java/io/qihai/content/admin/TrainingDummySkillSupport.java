package io.qihai.content.admin;

import io.qihai.content.entity.TrainingDummyFakePlayer;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 训练人偶施法：不消耗金币，成功后统一冷却 5 秒。
 */
public final class TrainingDummySkillSupport {

    public static final int COOLDOWN_SECONDS = 5;
    public static final int COOLDOWN_TICKS = COOLDOWN_SECONDS * 20;
    private static final int TEMP_BALANCE = 100_000;

    private TrainingDummySkillSupport() {
    }

    public static boolean isTrainingDummy(ServerPlayer player) {
        return player instanceof TrainingDummyFakePlayer;
    }

    /** 在临时补足金币的前提下执行技能，结束后退还金币；成功则强制 5 秒冷却。 */
    public static boolean runWithoutCoinCost(ServerPlayer dummy, Supplier<Boolean> action) {
        if (dummy == null || action == null) {
            return false;
        }
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(dummy);
        int oldBalance = shop != null ? shop.balance : 0;
        if (shop != null && shop.balance < TEMP_BALANCE) {
            shop.balance = TEMP_BALANCE;
        }
        try {
            boolean used = Boolean.TRUE.equals(action.get());
            if (used) {
                applyShortCooldown(dummy);
            }
            return used;
        } finally {
            if (shop != null) {
                shop.balance = oldBalance;
            }
        }
    }

    public static void applyShortCooldown(ServerPlayer dummy) {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(dummy);
        if (ability == null) {
            return;
        }
        ability.setCooldown(COOLDOWN_TICKS);
        SRERole role = currentRole(dummy);
        if (role == null) {
            ability.sync();
            return;
        }
        List<RoleSkill.Definition> defs = RoleSkill.getDefinitions(role);
        ability.ensureSkills(defs);
        for (RoleSkill.Definition def : defs) {
            if (def != null && def.id() != null) {
                ability.setSkillCooldown(def.id(), COOLDOWN_TICKS);
            }
        }
        ability.sync();
    }

    @Nullable
    private static SRERole currentRole(ServerPlayer dummy) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(dummy.level());
        return game != null ? game.getRole(dummy) : null;
    }

    public static boolean beginUse(ServerPlayer dummy, @Nullable UUID target, boolean shifted) {
        return runWithoutCoinCost(dummy, () -> {
            boolean wasShift = dummy.isShiftKeyDown();
            dummy.setShiftKeyDown(shifted);
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(dummy.level());
            boolean skillWasAvailable = game != null && game.isSkillAvailable;
            if (game != null) {
                game.isSkillAvailable = true;
            }
            try {
                return RoleSkill.beginUse(dummy, target, -1, RoleSkill.Phase.PRESS, shifted);
            } finally {
                dummy.setShiftKeyDown(wasShift);
                if (game != null) {
                    game.isSkillAvailable = skillWasAvailable;
                }
            }
        });
    }
}
