package io.qihai.role;

import com.habitrain.core.api.role.v3.RoleKey;
import com.habitrain.core.api.role.v3.client.InstinctPhase;
import com.habitrain.core.api.role.v3.RoleClientBehaviorBootstrap;
import com.habitrain.core.api.role.v3.client.RoleClientBindings;
import com.habitrain.core.api.role.v3.client.RoleInstinctRule;
import com.habitrain.core.api.role.v3.client.RoleNameRenderRule;
import com.habitrain.core.api.role.v3.client.RoleRenderPhase;
import io.qihai.QihaiMod;
import io.qihai.role.falcon.ArFalconAssaultRole;
import io.qihai.role.falcon.ArFalconBlitzRole;
import io.qihai.role.falcon.ArFalconDeadshotRole;
import io.qihai.role.falcon.ArFalconReconRole;
import io.qihai.role.falcon.ArFalconThunderRole;
import io.qihai.role.goc.GocAgentRole;
import io.qihai.role.lasthope.LastHopeRole;
import io.qihai.role.merchant.ElevenMerchantRole;
import io.qihai.role.oldertrapper.OlderTrapperRole;

/**
 * 角色注册 API v3 客户端入口，绑定直觉、名牌和角色界面。
 * <p>
 * 蜡烛透视、尸体高亮等自定义逻辑仍由 {@code AndersonInstinctRegister} 等 SRE 事件处理。
 */
@net.fabricmc.api.Environment(net.fabricmc.api.EnvType.CLIENT)
public final class QihaiRoleClientExtensionProvider implements RoleClientBehaviorBootstrap {

    @Override
    public void register(RoleClientBindings registrar) {
        RoleKey employee = QihaiRoleExtensionProvider.ANDERSON_EMPLOYEE;
        RoleKey lurking = QihaiRoleExtensionProvider.ANDERSON_LURKING_DISGUISE_ROBOT;

        // 员工 ↔ 潜伏机器人 存活互透（声明式；复杂目标仍走 SRE 自定义回调）
        registrar.instinct(RoleInstinctRule.of(QihaiMod.MOD_ID, "employee_see_lurking")
                .entryKey("employee_see_lurking")
                .viewerRole(employee)
                .targetRole(lurking)
                .phase(InstinctPhase.ALIVE_MIDDLE)
                .color(0xFF5A6B7A)
                .build());
        registrar.instinct(RoleInstinctRule.of(QihaiMod.MOD_ID, "lurking_see_employee")
                .entryKey("lurking_see_employee")
                .viewerRole(lurking)
                .targetRole(employee)
                .phase(InstinctPhase.ALIVE_MIDDLE)
                .color(0xFF4A6FA5)
                .build());

        namePlate(registrar, employee, AndersonEmployeeRole.COLOR);
        namePlate(registrar, lurking, AndersonLurkingDisguiseRobotRole.COLOR);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_ASSAULT, ArFalconAssaultRole.COLOR);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_DEADSHOT, ArFalconDeadshotRole.COLOR);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_THUNDER, ArFalconThunderRole.COLOR);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_BLITZ, ArFalconBlitzRole.COLOR);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_RECON, ArFalconReconRole.COLOR);
        namePlate(registrar, QihaiRoleExtensionProvider.GOC_AGENT, GocAgentRole.COLOR);
        namePlate(registrar, QihaiRoleExtensionProvider.ELEVEN_MERCHANT, ElevenMerchantRole.COLOR);
        namePlate(registrar, QihaiRoleExtensionProvider.LAST_HOPE, LastHopeRole.COLOR);
        namePlate(registrar, QihaiRoleExtensionProvider.OLDER_TRAPPER, OlderTrapperRole.COLOR);

        io.qihai.client.QihaiClient.registerRoleHooks();
        QihaiMod.LOGGER.info("Installed QiHai client role hooks via sre:role_client_bootstrap");
    }

    private static void namePlate(RoleClientBindings registrar, RoleKey role, int color) {
        String path = role.path() + "_name";
        registrar.nameRender(RoleNameRenderRule.of(QihaiMod.MOD_ID, path)
                .entryKey(path)
                .role(role)
                .phase(RoleRenderPhase.NAMEPLATE)
                .color(color)
                .build());
    }
}
