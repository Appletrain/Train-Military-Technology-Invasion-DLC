package io.qihai;

import io.qihai.content.combat.WeaponHealthTracker;
import io.qihai.content.item.EmployeeCardItem;
import io.qihai.content.item.LightEndStayItem;
import io.qihai.content.item.TrackMoveBinding;
import io.qihai.content.item.TrackMoveItem;
import io.qihai.content.item.TrainingGroundEditItem;
import io.qihai.content.item.TrainingGroundExitCleanup;
import io.qihai.content.item.TrainingGroundIsolation;
import io.qihai.content.item.TrainingGroundRespawn;
import io.qihai.network.TrainingGroundEditSyncS2CPayload;
import io.qihai.content.item.MagazineRefillHandler;
import io.qihai.content.item.PistolMagazineRefillHandler;
import io.qihai.content.item.SemiAutoRifleMagazineRefillHandler;
import io.qihai.content.item.MechanicalRifleReloadHandler;
import io.qihai.content.item.SemiAutoPistolQh2FireGate;
import io.qihai.content.item.SemiAutoPistolReloadHandler;
import io.qihai.network.BlitzCameraS2CPayload;
import io.qihai.network.AdminPanelAuthSyncS2CPayload;
import io.qihai.network.AdminPanelAuthToggleC2SPayload;
import io.qihai.network.AdminPanelChangeRoleC2SPayload;
import io.qihai.network.AdminPanelCommandOpenC2SPayload;
import io.qihai.network.AdminPanelGiveModifierC2SPayload;
import io.qihai.network.AdminPanelHistorySyncS2CPayload;
import io.qihai.network.AdminPanelAuditSyncS2CPayload;
import io.qihai.network.AdminPanelAdjustTimeC2SPayload;
import io.qihai.network.AdminPanelFreezeTimeC2SPayload;
import io.qihai.network.AdminPanelInfoAdjustC2SPayload;
import io.qihai.network.AdminPanelInfoRefreshC2SPayload;
import io.qihai.network.AdminPanelInfoSyncS2CPayload;
import io.qihai.network.AdminPanelOpenC2SPayload;
import io.qihai.network.AdminPanelPrebookRefreshC2SPayload;
import io.qihai.network.AdminPanelPrebookSetC2SPayload;
import io.qihai.network.AdminPanelPrebookSyncS2CPayload;
import io.qihai.network.AdminPanelReapplyC2SPayload;
import io.qihai.network.AdminPanelRoleRefreshC2SPayload;
import io.qihai.network.AdminPanelRoleSyncS2CPayload;
import io.qihai.network.AdminPanelUndoC2SPayload;
import io.qihai.content.admin.AdminPanelActionHistory;
import io.qihai.content.admin.DarkRoomTracker;
import io.qihai.network.AdminPanelDarkRoomSyncS2CPayload;
import io.qihai.network.AdminPanelDarkRoomToggleC2SPayload;
import io.qihai.role.AdminPanelPrebookHandler;
import io.qihai.network.AndersonLurkingDisguiseSyncS2CPayload;
import io.qihai.network.AndersonSheriffScanGlowS2CPayload;
import io.qihai.network.FalconAndersonScanS2CPayload;
import io.qihai.network.FalconHackVisionS2CPayload;
import io.qihai.network.FalconRemoteLinkRespondC2SPayload;
import io.qihai.network.DawnRayShootC2SPayload;
import io.qihai.network.LightEndStayShootC2SPayload;
import io.qihai.network.LastHopeArriveS2CPayload;
import io.qihai.network.LastHopeCountdownS2CPayload;
import io.qihai.network.LastHopeRedemptionS2CPayload;
import io.qihai.network.MechanicalRifleReloadPayload;
import io.qihai.network.MechanicalRifleShootPayload;
import io.qihai.network.SemiAutoPistolReloadPayload;
import io.qihai.network.SemiAutoPistolShootPayload;
import io.qihai.network.SemiAutoRifleShootPayload;
import io.qihai.network.WeaponHealthSyncS2CPayload;
import io.qihai.network.AdminPanelSpawnDummyC2SPayload;
import io.qihai.network.AdminPanelDummyInfoRefreshC2SPayload;
import io.qihai.network.AdminPanelDummyInfoSyncS2CPayload;
import io.qihai.network.AdminPanelDummySelectSlotC2SPayload;
import io.qihai.network.AdminPanelDummyChangeRoleC2SPayload;
import io.qihai.network.AdminPanelDummyParticipateC2SPayload;
import io.qihai.network.AdminPanelDummyLockC2SPayload;
import io.qihai.network.AdminPanelDummyClickC2SPayload;
import io.qihai.network.AdminPanelDummyRemoveC2SPayload;
import io.qihai.network.AdminPanelDummyUseSkillC2SPayload;
import io.qihai.network.AdminPanelDummyBuyShopC2SPayload;
import io.qihai.network.AdminPanelDummySelectAvatarC2SPayload;
import io.qihai.network.AdminPanelDummyRefreshC2SPayload;
import io.qihai.network.AdminPanelDummySyncS2CPayload;
import io.qihai.register.QihaiEntities;
import io.qihai.register.QihaiItemGroups;
import io.qihai.register.QihaiItems;
import io.qihai.register.QihaiModifiers;
import io.qihai.register.QihaiRoles;
import io.qihai.register.QihaiSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * QiHai — StarRailExpress 附属模组入口。
 * <p>
 * 在此注册角色、物品、事件等。API 见主项目 docs/api.md 与 CreateExtention.md。
 * 职业数据优先使用 RoleData，尽量不要使用 CCA。
 */
public class QihaiMod implements ModInitializer {

    public static final String MOD_ID = "qihai";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("QiHai (StarRailExpress addon) initializing...");
        try {
            QihaiItems.register();
        } catch (Throwable t) {
            LOGGER.error("QihaiItems.register() aborted; continuing with remaining init", t);
        }
        try {
            QihaiItemGroups.register();
        } catch (Throwable t) {
            LOGGER.error("QihaiItemGroups.register() failed", t);
        }
        QihaiEntities.register();
        QihaiSounds.register();
        QihaiModifiers.register();
        QihaiRoles.register();
        SemiAutoPistolShootPayload.register();
        SemiAutoPistolReloadPayload.register();
        SemiAutoPistolReloadHandler.register();
        SemiAutoPistolQh2FireGate.register();
        MechanicalRifleShootPayload.register();
        MechanicalRifleReloadPayload.register();
        MechanicalRifleReloadHandler.register();
        SemiAutoRifleShootPayload.register();
        MagazineRefillHandler.register();
        PistolMagazineRefillHandler.register();
        SemiAutoRifleMagazineRefillHandler.register();
        WeaponHealthTracker.register();
        WeaponHealthSyncS2CPayload.register();
        FalconHackVisionS2CPayload.register();
        FalconAndersonScanS2CPayload.register();
        AndersonLurkingDisguiseSyncS2CPayload.register();
        AndersonSheriffScanGlowS2CPayload.register();
        LastHopeCountdownS2CPayload.register();
        LastHopeArriveS2CPayload.register();
        LastHopeRedemptionS2CPayload.register();
        BlitzCameraS2CPayload.register();
        AdminPanelOpenC2SPayload.register();
        AdminPanelCommandOpenC2SPayload.register();
        AdminPanelAuthToggleC2SPayload.register();
        AdminPanelAuthSyncS2CPayload.register();
        AdminPanelRoleSyncS2CPayload.register();
        AdminPanelRoleRefreshC2SPayload.register();
        AdminPanelChangeRoleC2SPayload.register();
        AdminPanelGiveModifierC2SPayload.register();
        AdminPanelPrebookSyncS2CPayload.register();
        AdminPanelPrebookSetC2SPayload.register();
        AdminPanelPrebookRefreshC2SPayload.register();
        AdminPanelHistorySyncS2CPayload.register();
        AdminPanelUndoC2SPayload.register();
        AdminPanelReapplyC2SPayload.register();
        AdminPanelInfoSyncS2CPayload.register();
        AdminPanelInfoRefreshC2SPayload.register();
        AdminPanelInfoAdjustC2SPayload.register();
        AdminPanelAdjustTimeC2SPayload.register();
        AdminPanelFreezeTimeC2SPayload.register();
        AdminPanelAuditSyncS2CPayload.register();
        AdminPanelDarkRoomSyncS2CPayload.register();
        AdminPanelDarkRoomToggleC2SPayload.register();
        AdminPanelSpawnDummyC2SPayload.register();
        AdminPanelDummySyncS2CPayload.register();
        AdminPanelDummyRefreshC2SPayload.register();
        AdminPanelDummyInfoSyncS2CPayload.register();
        AdminPanelDummyInfoRefreshC2SPayload.register();
        AdminPanelDummySelectSlotC2SPayload.register();
        AdminPanelDummyChangeRoleC2SPayload.register();
        AdminPanelDummyParticipateC2SPayload.register();
        AdminPanelDummyLockC2SPayload.register();
        AdminPanelDummyClickC2SPayload.register();
        AdminPanelDummyRemoveC2SPayload.register();
        AdminPanelDummyUseSkillC2SPayload.register();
        AdminPanelDummyBuyShopC2SPayload.register();
        AdminPanelDummySelectAvatarC2SPayload.register();
        DarkRoomTracker.register();
        FalconRemoteLinkRespondC2SPayload.register();
        LightEndStayShootC2SPayload.register();
        LightEndStayItem.registerEvents();
        DawnRayShootC2SPayload.register();
        // 须在安德森等 OnGamePlayerRolesConfirm 监听之后注册，使预定覆盖随机分配
        AdminPanelPrebookHandler.register();
        TrainingGroundEditSyncS2CPayload.register();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            AdminPanelAuthSyncS2CPayload.sendJoinSync(handler.player);
            AndersonLurkingDisguiseSyncS2CPayload.sendTo(handler.player);
            TrainingGroundEditSyncS2CPayload.sendTo(handler.player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            AdminPanelActionHistory.clear(handler.player.getUUID());
            TrackMoveBinding.unbind(handler.player.getUUID());
        });
        EmployeeCardItem.registerEvents();
        TrainingGroundEditItem.registerEvents();
        TrackMoveItem.registerEvents();
        TrainingGroundRespawn.register();
        TrainingGroundExitCleanup.register();
        TrainingGroundIsolation.register();
        LOGGER.info("QiHai initialized.");
    }
}
