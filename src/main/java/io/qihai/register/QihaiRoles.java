package io.qihai.register;

import io.qihai.QihaiMod;
import io.qihai.role.AndersonAllyGlowHandler;
import io.qihai.role.AndersonEmployeeCorpseLoot;
import io.qihai.role.AndersonEmployeeSpawnHandler;
import io.qihai.role.AndersonEmployeeSummonHandler;
import io.qihai.role.AndersonEmployeeWinHandler;
import io.qihai.role.AndersonEntranceAnnounce;
import io.qihai.role.AndersonFactionStatusCleanup;
import io.qihai.role.AndersonSheriffCardDropHandler;
import io.qihai.role.AndersonGroupOverloadBuff;
import io.qihai.role.AndersonLurkingActivationFeedback;
import io.qihai.role.AndersonLurkingDisguiseHandler;
import io.qihai.role.AndersonSpectatorIdentityRestrict;
import io.qihai.role.falcon.ArFalconAssaultSkillHandler;
import io.qihai.role.falcon.ArFalconBlitzSkillHandler;
import io.qihai.role.falcon.ArFalconDeadshotSkillHandler;
import io.qihai.role.falcon.ArFalconReconSkillHandler;
import io.qihai.role.falcon.ArFalconThunderSkillHandler;
import io.qihai.role.lasthope.LastHopeEffectSuppressHandler;
import io.qihai.role.lasthope.LastHopeAirGearHandler;
import io.qihai.role.lasthope.LastHopeSkillImmunityHandler;
import io.qihai.role.lasthope.LastHopeWinBlockHandler;
import io.qihai.role.oldertrapper.OlderTrapTriggerTracker;
import io.qihai.role.oldertrapper.OlderTrapperSkillHandler;
import io.qihai.role.falcon.FalconAllyStatusImmunityHandler;
import io.qihai.role.falcon.FalconAndersonScan;
import io.qihai.role.falcon.FalconRemoteLinkTracker;
import io.qihai.role.falcon.FalconSquadLinkHandler;
import io.qihai.role.falcon.FalconSummonProgress;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;

/**
 * QiHai 角色 ID 与运行时引用。
 * <p>
 * 角色实例由 Habitrain {@code habitrain:role_extensions} entrypoint
 * （{@link io.qihai.role.QihaiRoleExtensionProvider}）注册并赋值；
 * 本类仅注册事件/技能处理器。
 */
public final class QihaiRoles {

    public static final ResourceLocation ANDERSON_EMPLOYEE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "anderson_employee");
    public static final ResourceLocation ANDERSON_LURKING_DISGUISE_ROBOT_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "anderson_lurking_disguise_robot");

    public static final ResourceLocation AR_FALCON_ASSAULT_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "ar_falcon_assault");
    public static final ResourceLocation AR_FALCON_DEADSHOT_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "ar_falcon_deadshot");
    public static final ResourceLocation AR_FALCON_THUNDER_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "ar_falcon_thunder");
    public static final ResourceLocation AR_FALCON_BLITZ_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "ar_falcon_blitz");
    public static final ResourceLocation AR_FALCON_RECON_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "ar_falcon_recon");
    public static final ResourceLocation GOC_AGENT_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "goc_agent");
    public static final ResourceLocation ELEVEN_MERCHANT_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "eleven_merchant");
    public static final ResourceLocation LAST_HOPE_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "last_hope");
    public static final ResourceLocation OLDER_TRAPPER_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "older_trapper");

    /** 安德森员工：中立独立胜利，仅 30 人及以上对局刷新。 */
    public static SRERole ANDERSON_EMPLOYEE;
    /** 安德森潜伏伪装机器人：90% 伪装为平民，10% 伪装为警卫。 */
    public static SRERole ANDERSON_LURKING_DISGUISE_ROBOT;

    /** AR猎鹰「突击」— 猎鹰协议技能。 */
    public static SRERole AR_FALCON_ASSAULT;
    /** AR猎鹰「死射」— 死射专注技能。 */
    public static SRERole AR_FALCON_DEADSHOT;
    /** AR猎鹰「雷暴」— 蓄力定身技能。 */
    public static SRERole AR_FALCON_THUNDER;
    /** AR猎鹰「急袭」— 剑载核心技能。 */
    public static SRERole AR_FALCON_BLITZ;
    /** AR猎鹰「侦查」— 互透被动 + 高效骇入。 */
    public static SRERole AR_FALCON_RECON;
    /** 全球超自然联盟：特工。 */
    public static SRERole GOC_AGENT;
    /** 11商人：中立阵营。 */
    public static SRERole ELEVEN_MERCHANT;
    /** 最后的希望：中立特殊获胜；由「最后的希望？」修饰符死亡倒计时后复活获得。 */
    public static SRERole LAST_HOPE;
    /** 更老的设陷者：杀手阵营骨架，机制待补充。 */
    public static SRERole OLDER_TRAPPER;

    private QihaiRoles() {
    }

    /** 注册角色相关事件与技能处理器（角色本体由 v2 Provider 注册）。 */
    public static void register() {
        // 尽早注册：存活时拦截其他阵营/角色胜利
        LastHopeWinBlockHandler.register();
        LastHopeSkillImmunityHandler.register();
        AndersonEmployeeSpawnHandler.register();
        AndersonEmployeeWinHandler.register();
        AndersonSheriffCardDropHandler.register();
        AndersonAllyGlowHandler.register();
        AndersonFactionStatusCleanup.register();
        AndersonEntranceAnnounce.register();
        FalconSquadLinkHandler.register();
        FalconRemoteLinkTracker.register();
        FalconSummonProgress.register();
        FalconAllyStatusImmunityHandler.register();
        FalconAndersonScan.register();

        AndersonLurkingDisguiseHandler.register();
        AndersonLurkingActivationFeedback.register();
        AndersonSpectatorIdentityRestrict.register();
        AndersonEmployeeCorpseLoot.register();
        AndersonEmployeeSummonHandler.register();
        AndersonGroupOverloadBuff.register();

        ArFalconAssaultSkillHandler.register();
        ArFalconDeadshotSkillHandler.register();
        ArFalconThunderSkillHandler.register();
        ArFalconBlitzSkillHandler.register();
        ArFalconReconSkillHandler.register();
        LastHopeAirGearHandler.register();
        LastHopeEffectSuppressHandler.register();
        OlderTrapTriggerTracker.register();
        OlderTrapperSkillHandler.register();
        QihaiMod.LOGGER.info("Registered QiHai role handlers (roles via Habitrain v2 entrypoint)");
    }
}
