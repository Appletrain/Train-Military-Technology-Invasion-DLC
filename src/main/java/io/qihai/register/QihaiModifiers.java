package io.qihai.register;

import io.qihai.QihaiMod;
import io.qihai.modifier.LastHopeQuestionDeathHandler;
import io.qihai.modifier.LastHopeQuestionExclusiveHandler;
import io.qihai.role.lasthope.LastHopeRedemptionHandler;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;
import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;

/**
 * QiHai 修饰符注册。
 */
public final class QihaiModifiers {

    public static final int LAST_HOPE_COLOR = 0xFFF600E6;
    public static final ResourceLocation LAST_HOPE_QUESTION_ID =
            ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "last_hope_question");

    /**
     * 最后的希望？ — 默认同场最多 1 个、全场唯一、拥有时不显示。
     * 死亡后 90 秒倒计时，到期以「最后的希望」身份在出生点复活；后 30 秒居中显示提示。
     * 与中立角色 {@link QihaiRoles#LAST_HOPE} 在职业介绍中互相关联。
     * 刷新参数可由 xiaoyu 概率终端调参；全场唯一仍由 {@link io.qihai.modifier.LastHopeQuestionExclusiveHandler} 兜底。
     */
    public static SREModifier LAST_HOPE_QUESTION;

    private QihaiModifiers() {
    }

    public static void register() {
        if (LAST_HOPE_QUESTION != null) {
            return;
        }
        LAST_HOPE_QUESTION = HMLModifiers.registerModifier(new SREModifier(
                LAST_HOPE_QUESTION_ID,
                LAST_HOPE_COLOR,
                null,
                null,
                false,
                false))
                .setDefaultMax(1)
                // 接入 xiaoyu「角色概率生成修改终端」；全场唯一仍由 ExclusiveHandler 兜底
                .setCanSetSpawnInfoInConfig(true)
                // 拥有后不在开局通告等处显示（旁观名牌仍可见）；介绍页仍可查
                .setHidden(true)
                .setDefaultEnableChance(100);
        LastHopeQuestionDeathHandler.register();
        LastHopeQuestionExclusiveHandler.register();
        LastHopeRedemptionHandler.register();
        QihaiMod.LOGGER.info("Registered modifier: {}", LAST_HOPE_QUESTION_ID);
    }

    /** 角色经 Habitrain v3 创建后调用，建立介绍页双向关联。 */
    public static void linkLastHope(SRERole lastHopeRole) {
        if (LAST_HOPE_QUESTION == null || lastHopeRole == null) {
            return;
        }
        LAST_HOPE_QUESTION.addBothRelatedRole(lastHopeRole);
    }
}
