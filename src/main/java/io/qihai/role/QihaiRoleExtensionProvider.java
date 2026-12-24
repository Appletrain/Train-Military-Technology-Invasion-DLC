package io.qihai.role;

import io.wifi.starrailexpress.game.modes.SREMurderGameMode;
import io.wifi.starrailexpress.contract.role.RoleBehaviorEvents;
import io.qihai.role.lasthope.LastHopeEffectSuppressHandler;
import io.qihai.content.item.EmployeeCardItem;
import io.wifi.starrailexpress.api.WorldInteractionRules;
import io.wifi.starrailexpress.contract.match.PlayerRuleEvents;
import com.habitrain.core.api.role.v3.RoleBehaviorBootstrap;
import com.habitrain.core.api.role.v3.RoleBindings;
import com.habitrain.core.api.role.v3.RoleKey;
import com.habitrain.core.api.role.v3.behavior.RoleHooks;
import com.habitrain.core.api.role.v3.behavior.RoleScope;
import com.habitrain.core.api.role.v3.behavior.RoleShopHooks;
import com.habitrain.core.api.role.v3.definition.RoleCompatibilityProfile;
import com.habitrain.core.api.role.v3.definition.RoleDefinition;
import com.habitrain.core.api.role.v3.definition.RoleFactionProfile;
import com.habitrain.core.api.role.v3.definition.RolePresentation;
import com.habitrain.core.api.role.v3.definition.RoleSpawnProfile;
import com.habitrain.core.api.role.v3.definition.RoleVisibilityProfile;
import io.qihai.QihaiFeatureFlags;
import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.qihai.role.falcon.ArFalconAssaultRole;
import io.qihai.role.falcon.ArFalconBlitzRole;
import io.qihai.role.falcon.ArFalconDeadshotRole;
import io.qihai.role.falcon.ArFalconReconRole;
import io.qihai.role.falcon.ArFalconRole;
import io.qihai.role.falcon.ArFalconThunderRole;
import io.qihai.register.QihaiModifiers;
import io.qihai.role.goc.GocAgentRole;
import io.qihai.role.lasthope.LastHopeRole;
import io.qihai.role.lasthope.LastHopeShopPurchaseTracker;
import io.qihai.role.merchant.ElevenMerchantRole;
import io.qihai.role.oldertrapper.OlderTrapperRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 绑定角色行为，并在提交成功后安装技能与回调。
 */
public final class QihaiRoleExtensionProvider implements RoleBehaviorBootstrap {

    public static final RoleKey ANDERSON_EMPLOYEE =
            RoleKey.of(QihaiMod.MOD_ID, "anderson_employee");
    public static final RoleKey ANDERSON_LURKING_DISGUISE_ROBOT =
            RoleKey.of(QihaiMod.MOD_ID, "anderson_lurking_disguise_robot");
    public static final RoleKey AR_FALCON_ASSAULT =
            RoleKey.of(QihaiMod.MOD_ID, "ar_falcon_assault");
    public static final RoleKey AR_FALCON_DEADSHOT =
            RoleKey.of(QihaiMod.MOD_ID, "ar_falcon_deadshot");
    public static final RoleKey AR_FALCON_THUNDER =
            RoleKey.of(QihaiMod.MOD_ID, "ar_falcon_thunder");
    public static final RoleKey AR_FALCON_BLITZ =
            RoleKey.of(QihaiMod.MOD_ID, "ar_falcon_blitz");
    public static final RoleKey AR_FALCON_RECON =
            RoleKey.of(QihaiMod.MOD_ID, "ar_falcon_recon");
    public static final RoleKey GOC_AGENT =
            RoleKey.of(QihaiMod.MOD_ID, "goc_agent");
    public static final RoleKey ELEVEN_MERCHANT =
            RoleKey.of(QihaiMod.MOD_ID, "eleven_merchant");
    public static final RoleKey LAST_HOPE =
            RoleKey.of(QihaiMod.MOD_ID, "last_hope");
    public static final RoleKey OLDER_TRAPPER =
            RoleKey.of(QihaiMod.MOD_ID, "older_trapper");

    @Override
    public void register(RoleBindings registrar) {
        // Habitrain entrypoint 可能早于 ModInitializer；先确保修饰符已注册以便双向关联
        QihaiModifiers.register();

        QihaiRoles.ANDERSON_EMPLOYEE = registrar.bind(RoleDefinition.builder(ANDERSON_EMPLOYEE)
                .presentation(RolePresentation.builder()
                        .color(0xFF4A6FA5)
                        .moodType(SRERole.MoodType.FAKE)
                        .nameKey("announcement.star.role.anderson_employee")
                        .descriptionKey("announcement.star.goals.anderson_employee")
                        .objectivesKey("announcement.star.goals.anderson_employee")
                        .build())
                .faction(RoleFactionProfile.builder().neutral().build())
                // 自然刷新：EggRole 彩蛋池 + enableChance 10000；人数门槛 30（可经 xiaoyu 概率终端覆盖）。
                // 通过 Habitrain Core 2.1+ 原生 canBeSelfSelected(false) 禁止自选卡选择。
                .spawn(RoleSpawnProfile.builder()
                        .defaultMax(1)
                        .enableChance(10000)
                        .needPlayerCount(30)
                        .maxPlayerCount(-1)
                        .build())
                .compatibility(RoleCompatibilityProfile.builder()
                        .canSeeCoin()
                        .canBeRandomed(false)
                        .canBeSelfSelected(false)
                        .build())
                .visibility(RoleVisibilityProfile.builder()
                        .canSeeTeammateKiller(false)
                        .build())
                .maxSprintTime(TMMRoles.CIVILIAN_MAX_SPRINT_TICKS)
                .canSeeTime(true)
                .roleFactory(d -> new AndersonEmployeeRole(d.key().location()))
                .build());

        QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT = registrar.bind(RoleDefinition.builder(ANDERSON_LURKING_DISGUISE_ROBOT)
                .presentation(RolePresentation.builder()
                        .color(0xFF5A6B7A)
                        .moodType(SRERole.MoodType.FAKE)
                        .nameKey("announcement.star.role.anderson_lurking_disguise_robot")
                        .descriptionKey("announcement.star.goals.anderson_lurking_disguise_robot")
                        .objectivesKey("announcement.star.goals.anderson_lurking_disguise_robot")
                        .build())
                .faction(RoleFactionProfile.builder().build())
                .spawn(RoleSpawnProfile.builder()
                        .defaultMax(0)
                        .enableChance(100)
                        .build())
                .compatibility(RoleCompatibilityProfile.builder()
                        .canSeeCoin()
                        .canBeRandomed(false)
                        .canBeSelfSelected(false)
                        .build())
                .visibility(RoleVisibilityProfile.builder()
                        .canSeeTeammateKiller(false)
                        .build())
                .maxSprintTime(TMMRoles.CIVILIAN_MAX_SPRINT_TICKS * ArFalconRole.STAMINA_MULTIPLIER)
                .canSeeTime(true)
                .roleFactory(d -> new AndersonLurkingDisguiseRobotRole(d.key().location()))
                .build());

        QihaiRoles.AR_FALCON_ASSAULT = addFalcon(registrar, AR_FALCON_ASSAULT,
                d -> new ArFalconAssaultRole(d.key().location()));
        QihaiRoles.AR_FALCON_DEADSHOT = addFalcon(registrar, AR_FALCON_DEADSHOT,
                d -> new ArFalconDeadshotRole(d.key().location()));
        QihaiRoles.AR_FALCON_THUNDER = addFalcon(registrar, AR_FALCON_THUNDER,
                d -> new ArFalconThunderRole(d.key().location()));
        QihaiRoles.AR_FALCON_BLITZ = addFalcon(registrar, AR_FALCON_BLITZ,
                d -> new ArFalconBlitzRole(d.key().location()));
        QihaiRoles.AR_FALCON_RECON = addFalcon(registrar, AR_FALCON_RECON,
                d -> new ArFalconReconRole(d.key().location()));

        // ?????? / 11??????????????? experimental ??
        boolean gocVisible = !QihaiFeatureFlags.shouldHideUnfinishedRoleFromPlayers(GOC_AGENT.location());
        boolean merchantVisible = !QihaiFeatureFlags.shouldHideUnfinishedRoleFromPlayers(ELEVEN_MERCHANT.location());
        QihaiRoles.GOC_AGENT = registrar.bind(RoleDefinition.builder(GOC_AGENT)
                .presentation(RolePresentation.builder()
                        .color(GocAgentRole.COLOR)
                        .moodType(SRERole.MoodType.FAKE)
                        .nameKey("announcement.star.role.goc_agent")
                        .descriptionKey("announcement.star.goals.goc_agent")
                        .objectivesKey("announcement.star.goals.goc_agent")
                        .build())
                .faction(RoleFactionProfile.builder().neutral().build())
                .spawn(RoleSpawnProfile.builder()
                        .defaultMax(0)
                        .enableChance(0)
                        .needPlayerCount(-1)
                        .maxPlayerCount(-1)
                        .build())
                .compatibility(RoleCompatibilityProfile.builder()
                        .canSeeCoin()
                        .canBeRandomed(false)
                        .hiddenForRotation(true)
                        .canBeSelfSelected(gocVisible)
                        .build())
                .visibility(RoleVisibilityProfile.builder()
                        .canSeeTeammateKiller(false)
                        .build())
                .maxSprintTime(TMMRoles.CIVILIAN_MAX_SPRINT_TICKS)
                .canSeeTime(true)
                .roleFactory(d -> new GocAgentRole(d.key().location()))
                .build());

        QihaiRoles.ELEVEN_MERCHANT = registrar.bind(RoleDefinition.builder(ELEVEN_MERCHANT)
                .presentation(RolePresentation.builder()
                        .color(ElevenMerchantRole.COLOR)
                        .moodType(SRERole.MoodType.FAKE)
                        .nameKey("announcement.star.role.eleven_merchant")
                        .descriptionKey("announcement.star.goals.eleven_merchant")
                        .objectivesKey("announcement.star.goals.eleven_merchant")
                        .build())
                .faction(RoleFactionProfile.builder().neutral().build())
                .spawn(RoleSpawnProfile.builder()
                        .defaultMax(0)
                        .enableChance(0)
                        .needPlayerCount(-1)
                        .maxPlayerCount(-1)
                        .build())
                .compatibility(RoleCompatibilityProfile.builder()
                        .canSeeCoin()
                        .canBeRandomed(false)
                        .hiddenForRotation(true)
                        .canBeSelfSelected(merchantVisible)
                        .build())
                .visibility(RoleVisibilityProfile.builder()
                        .canSeeTeammateKiller(false)
                        .build())
                .maxSprintTime(TMMRoles.CIVILIAN_MAX_SPRINT_TICKS)
                .canSeeTime(true)
                .roleFactory(d -> new ElevenMerchantRole(d.key().location()))
                .build());

        QihaiRoles.LAST_HOPE = registrar.bind(RoleDefinition.builder(LAST_HOPE)
                .presentation(RolePresentation.builder()
                        .color(0xFFF600E6)
                        .moodType(SRERole.MoodType.FAKE)
                        .nameKey("announcement.star.role.last_hope")
                        .descriptionKey("announcement.star.goals.last_hope")
                        .objectivesKey("announcement.star.goals.last_hope")
                        .build())
                .faction(RoleFactionProfile.builder().neutral().build())
                .spawn(RoleSpawnProfile.builder()
                        // 自然刷新关闭：maxSpawn=0、概率 0（不可写 -1，否则上游跳过清零并按默认 1 泄漏进中立池）；登场以修饰符复活为主
                        .defaultMax(0)
                        .enableChance(0)
                        .needPlayerCount(-1)
                        .maxPlayerCount(-1)
                        .build())
                .compatibility(RoleCompatibilityProfile.builder()
                        .canSeeCoin()
                        .canBeRandomed(false)
                        .hiddenForRotation(true)
                        .canBeSelfSelected(false)
                        .build())
                .visibility(RoleVisibilityProfile.builder()
                        .canSeeTeammateKiller(false)
                        .build())
                .maxSprintTime(TMMRoles.CIVILIAN_MAX_SPRINT_TICKS)
                .canSeeTime(true)
                .roleFactory(d -> new LastHopeRole(d.key().location()))
                .build());
        // ??????????????????????????????
        registrar.hooks(LAST_HOPE, RoleScope.ANY_ACTIVE_HOLDER, RoleHooks.builder()
                .shop(new RoleShopHooks() {
                    @Override
                    public void onAnyBuy(ServerPlayer buyer, @Nullable ShopEntry entry,
                            int index, int price,
                            com.habitrain.core.api.role.v3.behavior.RoleHookContext ctx) {
                        LastHopeShopPurchaseTracker.record(buyer, entry, price);
                    }
                })
                .build());
        QihaiModifiers.linkLastHope(QihaiRoles.LAST_HOPE);

        QihaiRoles.OLDER_TRAPPER = registrar.bind(RoleDefinition.builder(OLDER_TRAPPER)
                .presentation(RolePresentation.builder()
                        .color(0xFF8C140A)
                        .moodType(SRERole.MoodType.FAKE)
                        .nameKey("announcement.star.role.older_trapper")
                        .descriptionKey("announcement.star.goals.older_trapper")
                        .objectivesKey("announcement.star.goals.older_trapper")
                        .build())
                .faction(RoleFactionProfile.builder().killer().build())
                .spawn(RoleSpawnProfile.builder()
                        .defaultMax(1)
                        .enableChance(10000)
                        .needPlayerCount(-1)
                        .maxPlayerCount(-1)
                        .build())
                .compatibility(RoleCompatibilityProfile.builder()
                        .canSeeCoin()
                        .canBeRandomed(false)
                        .build())
                .visibility(RoleVisibilityProfile.builder()
                        .canUseInstinct()
                        .instinctNightVision()
                        .canSeeTeammateKiller(true)
                        .build())
                .maxSprintTime(Integer.MAX_VALUE)
                .canSeeTime(true)
                .roleFactory(d -> new OlderTrapperRole(d.key().location()))
                .build());
    }

    @Override public void onCommitted() {
        io.wifi.starrailexpress.event.RoleChangeGuard.registerVeto(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("qihai", "last_hope_active_guard"),
                io.qihai.role.lasthope.LastHopeRoleChangeGuard::denial);
        SREMurderGameMode.registerBeforeAssignment(AdminPanelPrebookHandler::injectForcedPrebooks);
        WorldInteractionRules.registerHiddenMarker((entity, viewer) ->
                AndersonEmployeeCandleHandler.shouldHideFrom(entity, viewer)
                        || AndersonActivationBeaconHandler.shouldHideFrom(entity, viewer));
        WorldInteractionRules.registerDropVisibility((entity, viewer) ->
                entity instanceof net.minecraft.world.entity.item.ItemEntity item
                        && EmployeeCardItem.isEmployeeOnlyDrop(item.getItem())
                        && !EmployeeCardItem.canPerceiveEmployeeOnlyDrop(viewer));
        RoleBehaviorEvents.BLOCK_EFFECT.register(LastHopeEffectSuppressHandler::shouldBlockAdd);
        PlayerRuleEvents.HANDLE_PICKUP.register((player, drop) -> {
            if (!EmployeeCardItem.isEmployeeOnlyDrop(drop.getItem())) return false;
            if (player instanceof ServerPlayer server && EmployeeCardItem.canPerceiveEmployeeOnlyDrop(server)
                    && !drop.hasPickUpDelay() && !drop.isRemoved()) {
                EmployeeCardItem.grantOrUpgrade(server);
                drop.discard();
            }
            return true;
        });
        QihaiRoles.register();
        // 须在安德森等 OnGamePlayerRolesConfirm 监听之后注册，使预定覆盖随机分配
        AdminPanelPrebookHandler.register();
        EmployeeCardItem.registerEvents();
        // 补写 spawninfo，接入 xiaoyu「角色概率生成修改终端」
        io.qihai.role.config.QihaiSpawnInfoConfig.ensureEntry();
        QihaiMod.LOGGER.info("Installed QiHai role hooks via sre:role_bootstrap");
    }

    private static SRERole addFalcon(RoleBindings registrar, RoleKey key,
                                     RoleDefinition.RoleFactory factory) {
        int catalogColor = switch (key.path()) {
            case "ar_falcon_assault" -> ArFalconAssaultRole.COLOR;
            case "ar_falcon_deadshot" -> ArFalconDeadshotRole.COLOR;
            case "ar_falcon_thunder" -> ArFalconThunderRole.COLOR;
            case "ar_falcon_blitz" -> ArFalconBlitzRole.COLOR;
            case "ar_falcon_recon" -> ArFalconReconRole.COLOR;
            default -> 0xFF888888;
        };
        String path = key.path();
        return registrar.bind(RoleDefinition.builder(key)
                .presentation(RolePresentation.builder()
                        .color(catalogColor)
                        .moodType(SRERole.MoodType.FAKE)
                        .nameKey("announcement.star.role." + path)
                        .descriptionKey("announcement.star.goals." + path)
                        .objectivesKey("announcement.star.goals." + path)
                        .build())
                .faction(RoleFactionProfile.builder().build())
                .spawn(RoleSpawnProfile.builder()
                        .defaultMax(0)
                        .enableChance(100)
                        .build())
                .compatibility(RoleCompatibilityProfile.builder()
                        .canSeeCoin()
                        .canBeRandomed(false)
                        .hiddenForRotation(true)
                        .canBeSelfSelected(false)
                        .build())
                .visibility(RoleVisibilityProfile.builder()
                        .canSeeTeammateKiller(false)
                        .build())
                .maxSprintTime(TMMRoles.CIVILIAN_MAX_SPRINT_TICKS * ArFalconRole.STAMINA_MULTIPLIER)
                .canSeeTime(true)
                .roleFactory(factory)
                .build());
    }

    @Override
    public boolean requiresClient() {
        // 角色必须在服务端注册；直觉/名牌由 sre:role_client_bootstrap 提供
        return false;
    }
}
