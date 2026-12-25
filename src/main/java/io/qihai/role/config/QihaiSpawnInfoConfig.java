package io.qihai.role.config;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiModifiers;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.noellesroles.config.SpawnInfoConfig;

/**
 * 将本模组角色 / 修饰符默认刷新参数幂等写入 {@code config/starrailexpress-spawninfo.json}，
 * 以便接入 xiaoyu「角色概率生成修改终端」（{@code DispatchTerminal}）统一调参。
 * <p>
 * 已有手改条目不覆盖；仅补缺。下一局由上游 {@code applyRoleChanceFromConfig} 生效。
 */
public final class QihaiSpawnInfoConfig {

    private QihaiSpawnInfoConfig() {
    }

    /** 角色提交后与开服时调用（幂等）。 */
    public static void ensureEntry() {
        try {
            SpawnInfoConfig cfg = SpawnInfoConfig.instance();
            if (cfg == null || cfg.roleDetails == null || cfg.roleDetails.maps == null) {
                return;
            }
            boolean dirty = false;
            dirty |= ensureRole(cfg, QihaiRoles.ANDERSON_EMPLOYEE);
            dirty |= ensureRole(cfg, QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT);
            dirty |= ensureRole(cfg, QihaiRoles.AR_FALCON_ASSAULT);
            dirty |= ensureRole(cfg, QihaiRoles.AR_FALCON_DEADSHOT);
            dirty |= ensureRole(cfg, QihaiRoles.AR_FALCON_THUNDER);
            dirty |= ensureRole(cfg, QihaiRoles.AR_FALCON_BLITZ);
            dirty |= ensureRole(cfg, QihaiRoles.AR_FALCON_RECON);
            dirty |= ensureRole(cfg, QihaiRoles.GOC_AGENT);
            dirty |= ensureRole(cfg, QihaiRoles.ELEVEN_MERCHANT);
            dirty |= ensureRole(cfg, QihaiRoles.LAST_HOPE);
            dirty |= ensureRole(cfg, QihaiRoles.OLDER_TRAPPER);
            if (cfg.modifierDetails != null && cfg.modifierDetails.maps != null) {
                dirty |= ensureModifier(cfg, QihaiModifiers.LAST_HOPE_QUESTION);
            }
            if (dirty) {
                SpawnInfoConfig.HANDLER.save();
            }
        } catch (Throwable t) {
            QihaiMod.LOGGER.warn("[qihai] 补写 spawninfo 失败（不影响游戏）: {}", t.toString());
        }
    }

    private static boolean ensureRole(SpawnInfoConfig cfg, SRERole role) {
        if (role == null || !role.canSetSpawnInfoInConfig()) {
            return false;
        }
        ResourceLocation id = role.identifier();
        if (cfg.roleDetails.maps.containsKey(id)) {
            return false;
        }
        cfg.roleDetails.maps.put(id, new SpawnInfoConfig.SpawnInfo(
                role.defaultEnableNeedPlayerCount,
                role.defaultEnableMaxPlayerCount,
                role.defaultEnableChance,
                role.defaultMaxCount,
                role.defaultSpawnMaps));
        QihaiMod.LOGGER.info(
                "[qihai] spawninfo 已补写角色: {} (max={}, chance={}, minPlayer={}, maxPlayer={})",
                id, role.defaultMaxCount, role.defaultEnableChance,
                role.defaultEnableNeedPlayerCount, role.defaultEnableMaxPlayerCount);
        return true;
    }

    private static boolean ensureModifier(SpawnInfoConfig cfg, SREModifier modifier) {
        if (modifier == null || !modifier.canSetSpawnInfoInConfig()) {
            return false;
        }
        ResourceLocation id = modifier.identifier();
        if (cfg.modifierDetails.maps.containsKey(id)) {
            return false;
        }
        java.util.ArrayList<String> defaultMaps = modifier.spawnInfo != null && modifier.spawnInfo.map != null
                ? new java.util.ArrayList<>(modifier.spawnInfo.map)
                : new java.util.ArrayList<>();
        cfg.modifierDetails.maps.put(id, new SpawnInfoConfig.SpawnInfo(
                modifier.defaultNeedPlayerCount,
                modifier.defaultMaxPlayerCount,
                modifier.defaultEnableChance,
                modifier.defaultMaxCount,
                defaultMaps));
        QihaiMod.LOGGER.info(
                "[qihai] spawninfo 已补写修饰符: {} (max={}, chance={}, minPlayer={}, maxPlayer={})",
                id, modifier.defaultMaxCount, modifier.defaultEnableChance,
                modifier.defaultNeedPlayerCount, modifier.defaultMaxPlayerCount);
        return true;
    }
}
