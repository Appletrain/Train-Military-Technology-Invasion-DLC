package io.qihai.lifecycle;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.content.admin.AdminPanelActionHistory;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.DarkRoomTracker;
import io.qihai.content.admin.DummyShopAvatarSelect;
import io.qihai.content.admin.TrainingDummyTracker;
import io.qihai.content.combat.WeaponHealthTracker;
import io.qihai.content.item.HopeJetpackItem;
import io.qihai.content.item.MechanicalRifleReloadHandler;
import io.qihai.content.item.SemiAutoPistolQh2FireGate;
import io.qihai.content.item.SemiAutoPistolReloadHandler;
import io.qihai.content.item.TimedMagazineRefillTracker;
import io.qihai.content.item.TrackMoveBinding;
import io.qihai.content.item.TrainingGroundEditSelection;
import io.qihai.content.item.TrainingGroundExitCleanup;
import io.qihai.content.item.TrainingGroundIsolation;
import io.qihai.content.item.TrainingGroundRespawn;
import io.qihai.content.item.TrainingGroundZone;
import io.qihai.modifier.LastHopeQuestionDeathHandler;
import io.qihai.role.AdminPanelPrebookHandler;
import io.qihai.role.AndersonActivationBeaconHandler;
import io.qihai.role.AndersonAllyGlowHandler;
import io.qihai.role.AndersonEmployeeCandleHandler;
import io.qihai.role.AndersonEmployeeSpawnTracker;
import io.qihai.role.AndersonEmployeeSummonHandler;
import io.qihai.role.AndersonGroupOverloadBuff;
import io.qihai.role.AndersonLurkingActivationFeedback;
import io.qihai.role.AndersonLurkingDisguiseHandler;
import io.qihai.role.AndersonLurkingDisguiseTracker;
import io.qihai.role.falcon.ArFalconAssaultRoleData;
import io.qihai.role.falcon.ArFalconBlitzRoleData;
import io.qihai.role.falcon.ArFalconDeadshotRoleData;
import io.qihai.role.falcon.ArFalconReconVisionTracker;
import io.qihai.role.falcon.ArFalconThunderRoleData;
import io.qihai.role.falcon.FalconAndersonScan;
import io.qihai.role.falcon.FalconRemoteLinkTracker;
import io.qihai.role.falcon.FalconSquadLinkHandler;
import io.qihai.role.falcon.FalconSummonProgress;
import io.qihai.role.config.QihaiSpawnInfoConfig;
import io.qihai.role.lasthope.LastHopeCheckpoint;
import io.qihai.role.lasthope.LastHopeRedemptionHandler;
import io.qihai.role.lasthope.LastHopeRoleData;
import io.qihai.role.oldertrapper.OlderTrapTriggerTracker;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.UUID;

/**
 * 统一管理服务端全局静态状态与效果所有权的生命周期清理（切档 / 关服 / 对局起止 / 玩家退出）。
 */
public final class QihaiServerLifecycle {

    private static final List<String> ALL_EFFECT_OWNERS = List.of(
            HopeJetpackItem.EFFECT_OWNER,
            AndersonAllyGlowHandler.EFFECT_OWNER,
            AndersonEmployeeSummonHandler.CHANNEL_EFFECT_OWNER,
            ArFalconAssaultRoleData.EFFECT_OWNER,
            ArFalconBlitzRoleData.EFFECT_OWNER,
            ArFalconDeadshotRoleData.EFFECT_OWNER,
            ArFalconThunderRoleData.CASTER_EFFECT_OWNER,
            ArFalconThunderRoleData.ROOT_EFFECT_OWNER,
            LastHopeRoleData.GLOW_EFFECT_OWNER,
            LastHopeRedemptionHandler.SILENCE_EFFECT_OWNER,
            LastHopeQuestionDeathHandler.WEAVING_EFFECT_OWNER
    );

    private static boolean registered;

    private QihaiServerLifecycle() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        OnGameStarted.EVENT.register(level -> resetTransientWeaponAndCombatTimers());
        OnGameEnd.EVENT.register((level, game) -> {
            resetTransientWeaponAndCombatTimers();
            FalconSquadLinkHandler.clear();
        });
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((player, deathReason) -> {
            if (player != null) {
                UUID id = player.getUUID();
                MechanicalRifleReloadHandler.clearPlayer(id);
                SemiAutoPistolReloadHandler.clearPlayer(id);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.player.getUUID();
            AdminPanelActionHistory.clear(id);
            TrackMoveBinding.unbind(id);
            TrainingGroundRespawn.clear(id);
            TrainingGroundExitCleanup.clearTracking(id);
            HopeJetpackItem.clearPlayer(id);
            MechanicalRifleReloadHandler.clearPlayer(id);
            SemiAutoPistolReloadHandler.clearPlayer(id);
            TimedMagazineRefillTracker.clearPlayerAll(id);
            for (String owner : ALL_EFFECT_OWNERS) {
                EffectOwnershipApi.forceClean(id, owner);
            }
        });

        // 开服再补一次：保证 xiaoyu 概率终端能读到本模组可编辑条目
        ServerLifecycleEvents.SERVER_STARTED.register(server -> QihaiSpawnInfoConfig.ensureEntry());
        ServerLifecycleEvents.SERVER_STOPPING.register(QihaiServerLifecycle::onServerStopping);
    }

    private static void resetTransientWeaponAndCombatTimers() {
        MechanicalRifleReloadHandler.clearAll();
        SemiAutoPistolReloadHandler.clearAll();
        SemiAutoPistolQh2FireGate.clearAll();
        TimedMagazineRefillTracker.clearAllTrackers();
        HopeJetpackItem.clearAll();
        DummyShopAvatarSelect.clearAll();
    }

    private static void onServerStopping(MinecraftServer server) {
        TrainingDummyTracker.clearAndRemoveAll(server);
        TrackMoveBinding.clearAll(server);

        AdminPanelActionHistory.clearAll();
        AdminPanelAuditLog.clear();
        AdminPanelPrebookHandler.clearPending();
        DarkRoomTracker.clear();
        DummyShopAvatarSelect.clearAll();

        TrainingGroundZone.clearServerRaw();
        TrainingGroundEditSelection.clearServer();
        TrainingGroundIsolation.clearCurrentThread();
        TrainingGroundRespawn.clearAll();
        TrainingGroundExitCleanup.clearAll();

        resetTransientWeaponAndCombatTimers();
        WeaponHealthTracker.clearRaw();
        OlderTrapTriggerTracker.clear();

        LastHopeCheckpoint.clearAll();
        LastHopeRedemptionHandler.clearServerStop();
        LastHopeQuestionDeathHandler.clearServerStop();

        AndersonLurkingDisguiseTracker.clear();
        AndersonLurkingDisguiseHandler.clearAll();
        AndersonLurkingActivationFeedback.clearAll();
        AndersonActivationBeaconHandler.clearRefs();
        AndersonEmployeeCandleHandler.clearRefs();
        AndersonEmployeeSpawnTracker.clear();
        AndersonAllyGlowHandler.clearState();
        AndersonGroupOverloadBuff.clearAll();

        FalconRemoteLinkTracker.clear();
        FalconSummonProgress.clear();
        FalconSquadLinkHandler.clear();
        FalconAndersonScan.clearRaw();
        ArFalconReconVisionTracker.clearRaw();
    }
}
