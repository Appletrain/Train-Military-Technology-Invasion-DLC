package io.qihai.client;


import io.wifi.starrailexpress.api.WorldInteractionRules;
import io.wifi.starrailexpress.event.client.OnRenderRoleName;
import io.wifi.starrailexpress.event.OnGettingPlayerSkin;
import io.qihai.role.AndersonEmployeeCandleHandler;
import io.qihai.role.AndersonActivationBeaconHandler;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.qihai.content.item.MechanicalRifleItem;
import io.wifi.starrailexpress.contract.client.PlayerPoseRenderRegistry;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.world.entity.HumanoidArm;
import io.qihai.QihaiMod;
import io.qihai.client.admin.AdminPanelAuditClient;
import io.qihai.client.admin.AdminPanelAuthClient;
import io.qihai.client.admin.AdminPanelDarkRoomClient;
import io.qihai.client.admin.AdminPanelDummyClient;
import io.qihai.client.admin.AdminPanelHistoryClient;
import io.qihai.client.admin.AdminPanelInfoClient;
import io.qihai.client.admin.AdminPanelPrebookClient;
import io.qihai.client.admin.AdminPanelRoleClient;
import io.qihai.client.screen.AdminPanelScreen;
import io.qihai.content.item.EmployeeCardItem;
import io.qihai.content.item.MechanicalRifleSprint;
import io.qihai.content.item.TrainingGroundEditSelection;
import io.qihai.content.item.TrainingGroundZone;
import io.qihai.network.AdminPanelAuditSyncS2CPayload;
import io.qihai.network.AdminPanelAuthSyncS2CPayload;
import io.qihai.network.AdminPanelDarkRoomSyncS2CPayload;
import io.qihai.network.AdminPanelDummyInfoSyncS2CPayload;
import io.qihai.network.AdminPanelDummySyncS2CPayload;
import io.qihai.network.AdminPanelHistorySyncS2CPayload;
import io.qihai.network.AdminPanelInfoSyncS2CPayload;
import io.qihai.network.AdminPanelPrebookSyncS2CPayload;
import io.qihai.network.AdminPanelRoleSyncS2CPayload;
import io.qihai.network.BlitzCameraS2CPayload;
import io.qihai.network.AndersonFactionFollowS2CPayload;
import io.qihai.network.AndersonLurkingDisguiseSyncS2CPayload;
import io.qihai.network.AndersonSheriffScanGlowS2CPayload;
import io.qihai.network.FalconAndersonScanS2CPayload;
import io.qihai.network.FalconHackVisionS2CPayload;
import io.qihai.network.LastHopeArriveS2CPayload;
import io.qihai.network.LastHopeDiedS2CPayload;
import io.qihai.network.LastHopeCountdownS2CPayload;
import io.qihai.network.LastHopeRedemptionS2CPayload;
import io.qihai.network.TrainingGroundEditSyncS2CPayload;
import io.qihai.network.WeaponHealthSyncS2CPayload;
import io.qihai.client.renderer.OlderTrapEntityRenderer;
import io.qihai.register.QihaiEntities;
import io.qihai.register.QihaiItems;
import io.wifi.starrailexpress.api.ChargeableItemRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * QiHai 客户端入口：按键、HUD、客户端命令等在此注册。
 */
public class QihaiClient implements ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("qihai-client");
    @Nullable
    private static CameraType blitzSavedCamera;

    public static void registerRoleHooks() {
        OnRenderRoleName.suppressSpectatorRoleWhen(AndersonLurkingSpectatorHudClient::shouldSkipDefaultSpectatorRole);
        OnRenderRoleName.hideEntityWhen(entity -> {
            var self = Minecraft.getInstance().player;
            if (entity instanceof net.minecraft.world.entity.item.ItemEntity item) {
                return self == null ? io.qihai.content.item.EmployeeCardItem.isEmployeeOnlyDrop(item.getItem())
                        : WorldInteractionRules.hideDrop(entity, self);
            }
            if (AndersonActivationBeaconHandler.isBeaconMarker(entity)) {
                return self == null || !AndersonLurkingDisguiseClient.isLocalActivatable(self.getUUID());
            }
            if (!AndersonEmployeeCandleHandler.isCandleMarker(entity)) return false;
            var game = RoleClient.game();
            return self == null || game == null || !(game.isRole(self, QihaiRoles.ANDERSON_EMPLOYEE)
                    || game.isRole(self, QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT));
        });
        com.habitrain.core.api.client.input.ClientInputLockApi.registerInputLock(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("qihai", "older_trap"), player ->
                        !io.wifi.starrailexpress.api.role.RoleRuntime.inLobby() && !player.isCreative() && !player.isSpectator()
                        && player.hasEffect(org.agmas.noellesroles.init.ModEffects.MOVE_BANED)
                        && player.hasEffect(org.agmas.noellesroles.init.ModEffects.TURN_BANED)
                        && player.hasEffect(org.agmas.noellesroles.init.ModEffects.USED_BANED)
                        ? com.habitrain.core.api.client.input.ClientInputLockApi.LOCK_HOTBAR_SWITCH : 0);
        AndersonEmployeeHud.register();
        AndersonInstinctRegister.register();
        AndersonAllyRoleNameClient.register();
        AndersonLurkingSpectatorHudClient.register();
        ArFalconAssaultInstinctRegister.register();
        ArFalconReconInstinctRegister.register();
        LastHopeInstinctRegister.register();
        FalconAndersonScanClient.register();
        AndersonSheriffScanGlowClient.register();
        LastHopeCountdownHud.register();
        LastHopeArriveHud.register();
        LastHopeRedemptionClient.register();
        LastHopeAppearanceClient.register();
        LastHopeSkillImmunityClient.register();
        ClientPlayNetworking.registerGlobalReceiver(FalconHackVisionS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () ->
                        ArFalconReconClientVision.setHackEndGameTime(payload.endGameTime())));
        ClientPlayNetworking.registerGlobalReceiver(LastHopeCountdownS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> LastHopeCountdownHud.apply(payload.endGameTime())));
        ClientPlayNetworking.registerGlobalReceiver(LastHopeArriveS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> LastHopeArriveHud.show(payload.color())));
        ClientPlayNetworking.registerGlobalReceiver(LastHopeDiedS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> LastHopeArriveHud.showDied(payload.color())));
        ClientPlayNetworking.registerGlobalReceiver(LastHopeRedemptionS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () ->
                        LastHopeRedemptionClient.apply(payload.endGameTime(), payload.hopePlayerId())));
        ClientPlayNetworking.registerGlobalReceiver(FalconAndersonScanS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () ->
                        FalconAndersonScanClient.setHighlightEndGameTime(payload.highlightEndGameTime())));
        ClientPlayNetworking.registerGlobalReceiver(AndersonSheriffScanGlowS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () ->
                        AndersonSheriffScanGlowClient.apply(payload.highlightEndGameTime(), payload.playerIds())));
        ClientPlayNetworking.registerGlobalReceiver(AndersonLurkingDisguiseSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> {
                    ArrayList<AndersonLurkingDisguiseClient.State> states = new ArrayList<>();
                    for (AndersonLurkingDisguiseSyncS2CPayload.Entry entry : payload.entries()) {
                        states.add(new AndersonLurkingDisguiseClient.State(
                                entry.playerId(), entry.disguiseRoleId(), entry.activated()));
                    }
                    AndersonLurkingDisguiseClient.apply(states);
                }));
        ClientPlayNetworking.registerGlobalReceiver(AndersonFactionFollowS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, payload::applyClient));
        ClientPlayNetworking.registerGlobalReceiver(BlitzCameraS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> applyBlitzCamera(context.client(), payload.thirdPerson())));
        FalconRemoteLinkKeybinds.register();
    }

    @Override
    public void onInitializeClient() {
        OnGettingPlayerSkin.PROFILE_SKINS.add(profile -> TrainingDummyClientSkin.isDummy(profile)
                ? TrainingDummyClientSkin.skin() : null);
        SREGameWorldComponent.registerLocalSimulation(level -> {
            var player = Minecraft.getInstance().player;
            return player != null && player.level() == level && TrainingGroundZone.isInsideSimulatedGame(player);
        });
        PlayerPoseRenderRegistry.AFTER_SETUP.register((model, entity, walk, speed, age, yaw, pitch) -> {
            if (entity instanceof net.minecraft.world.entity.player.Player player && player.isSprinting()
                    && MechanicalRifleItem.isMechanicalRifle(player.getMainHandItem())) {
                AnimationUtils.animateCrossbowCharge(model.rightArm, model.leftArm, player, player.getMainArm() == HumanoidArm.RIGHT);
            }
        });
        QihaiClientNetGuard.register();
        io.qihai.content.item.QihaiClientHooks.register(
                ClientPlayNetworking::send,
                AdminPanelAuthClient::isSelfAuthorized,
                MechanicalRifleKeybinds::forceStopSprint);
        ChargeableItemRegistry.exclude(QihaiItems.HOPE_BLADE);
        EntityRendererRegistry.register(QihaiEntities.OLDER_TRAP, OlderTrapEntityRenderer::new);
        WeaponHealthBarRenderer.register();
        ClientPlayNetworking.registerGlobalReceiver(WeaponHealthSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () ->
                        WeaponHealthClient.apply(
                                payload.playerId(), payload.baseHealth(), payload.lastHurtGameTime())));
        ClientPlayNetworking.registerGlobalReceiver(TrainingGroundEditSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, payload::applyClient));
        ClientPlayNetworking.registerGlobalReceiver(AdminPanelAuthSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> {
                    AdminPanelAuthClient.applySync(
                            payload.selfAuthorized(),
                            payload.selfSuperAdmin(),
                            payload.fullList(),
                            payload.authorizedNames(),
                            payload.superAdminNames());
                    if (payload.openScreen()) {
                        context.client().setScreen(new AdminPanelScreen());
                    } else if (context.client().screen instanceof AdminPanelScreen screen) {
                        screen.onAuthSynced();
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(AdminPanelRoleSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> {
                    AdminPanelRoleClient.applySync(payload.gameRunning(), payload.toRoleMap());
                    if (context.client().screen instanceof AdminPanelScreen screen) {
                        screen.onRoleSynced();
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(AdminPanelPrebookSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> {
                    AdminPanelPrebookClient.applySync(
                            payload.gameRunning(), payload.toBookingMap(), payload.toModifierMap());
                    if (context.client().screen instanceof AdminPanelScreen screen) {
                        screen.onPrebookSynced();
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(AdminPanelHistorySyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () ->
                        AdminPanelHistoryClient.applySync(payload.canUndo(), payload.canReapply())));
        ClientPlayNetworking.registerGlobalReceiver(AdminPanelInfoSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> {
                    AdminPanelInfoClient.applySync(payload);
                    if (context.client().level != null) {
                        AdminPanelInfoClient.markSynced(context.client().level.getGameTime());
                    }
                    if (context.client().screen instanceof AdminPanelScreen screen) {
                        screen.onInfoSynced();
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(AdminPanelAuditSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> {
                    AdminPanelAuditClient.applySync(payload.entries());
                    if (context.client().screen instanceof AdminPanelScreen screen) {
                        screen.onAuditSynced();
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(AdminPanelDarkRoomSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> {
                    AdminPanelDarkRoomClient.applySync(payload.memberNames());
                    if (context.client().screen instanceof AdminPanelScreen screen) {
                        screen.onDarkRoomSynced();
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(AdminPanelDummySyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> {
                    AdminPanelDummyClient.applySync(payload.entries());
                    if (context.client().screen instanceof AdminPanelScreen screen) {
                        screen.onDummySynced();
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(AdminPanelDummyInfoSyncS2CPayload.ID, (payload, context) ->
                QihaiClientNetGuard.execute(context, () -> AdminPanelDummyClient.applyInfo(payload)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            restoreBlitzCameraOnDisconnect(client);
            AdminPanelAuthClient.clear();
            AdminPanelRoleClient.clear();
            AdminPanelPrebookClient.clear();
            AdminPanelHistoryClient.clear();
            AdminPanelInfoClient.clear();
            AdminPanelAuditClient.clear();
            AdminPanelDarkRoomClient.clear();
            AdminPanelDummyClient.clear();
            WeaponHealthClient.clear();
            ArFalconReconClientVision.clear();
            FalconAndersonScanClient.clear();
            AndersonSheriffScanGlowClient.clear();
            AndersonLurkingDisguiseClient.clear();
            TrainingGroundEditSelection.clearClient();
            TrainingGroundZone.clearClient();
        });
        QihaiReloadKeybind.register();
        SemiAutoPistolKeybinds.register();
        MechanicalRifleSprint.setClientFiringCheck(MechanicalRifleKeybinds::isFiring);
        MechanicalRifleKeybinds.register();
        SemiAutoRifleClientHandler.register();
        InvisibleHeldItemHider.register();
        TrainingGroundEditRenderer.register();
        QihaiClientCommands.register();
        registerEmployeeCardModels();
        LOGGER.info("QiHai client initialized.");
    }

    /** 员工卡 1–5 级外观：均为下界合金升级锻造模板。 */
    private static void registerEmployeeCardModels() {
        ItemProperties.register(
                QihaiItems.EMPLOYEE_CARD,
                ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "level"),
                (stack, world, entity, seed) -> (float) EmployeeCardItem.getLevel(stack));
    }

    private static void applyBlitzCamera(Minecraft client, boolean thirdPerson) {
        if (client == null || client.options == null) {
            return;
        }
        if (thirdPerson) {
            if (blitzSavedCamera == null) {
                blitzSavedCamera = client.options.getCameraType();
            }
            client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else {
            CameraType restore = blitzSavedCamera != null ? blitzSavedCamera : CameraType.FIRST_PERSON;
            blitzSavedCamera = null;
            client.options.setCameraType(restore);
        }
    }

    private static void restoreBlitzCameraOnDisconnect(Minecraft client) {
        CameraType restore = blitzSavedCamera;
        blitzSavedCamera = null;
        if (restore != null && client != null && client.options != null) {
            client.execute(() -> client.options.setCameraType(restore));
        }
    }
}
