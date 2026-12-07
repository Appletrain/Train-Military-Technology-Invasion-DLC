package io.qihai.role;

import com.habitrain.core.api.role.v2.RoleKey;
import com.habitrain.core.api.role.v2.client.InstinctPhase;
import com.habitrain.core.api.role.v2.client.RoleClientExtensionEntrypoint;
import com.habitrain.core.api.role.v2.client.RoleClientExtensionRegistrar;
import com.habitrain.core.api.role.v2.client.RoleInstinctRule;
import com.habitrain.core.api.role.v2.client.RoleNameRenderRule;
import com.habitrain.core.api.role.v2.client.RoleRenderPhase;
import io.qihai.QihaiMod;

/**
 * Habitrain 角色扩展 API v2 客户端入口：直觉 / 名牌颜色。
 * <p>
 * 蜡烛透视、尸体高亮等自定义逻辑仍由 {@code AndersonInstinctRegister} 等 SRE 事件处理。
 */
public final class QihaiRoleClientExtensionProvider implements RoleClientExtensionEntrypoint {

    @Override
    public void register(RoleClientExtensionRegistrar registrar) {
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

        namePlate(registrar, employee, 0xFF4A6FA5);
        namePlate(registrar, lurking, 0xFF5A6B7A);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_ASSAULT, 0xFFC45C26);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_DEADSHOT, 0xFF8B3A3A);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_THUNDER, 0xFF3A6A8B);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_BLITZ, 0xFF6A3A8B);
        namePlate(registrar, QihaiRoleExtensionProvider.AR_FALCON_RECON, 0xFF3A8B6A);
        namePlate(registrar, QihaiRoleExtensionProvider.GOC_AGENT, 0xFFCC0000);
        namePlate(registrar, QihaiRoleExtensionProvider.ELEVEN_MERCHANT, 0xFFD4A017);
        namePlate(registrar, QihaiRoleExtensionProvider.LAST_HOPE, 0xFFF600E6);
        namePlate(registrar, QihaiRoleExtensionProvider.OLDER_TRAPPER, 0xFF8C140A);

        QihaiMod.LOGGER.info("Registered QiHai role client extensions via Habitrain v2");
    }

    private static void namePlate(RoleClientExtensionRegistrar registrar, RoleKey role, int color) {
        String path = role.path() + "_name";
        registrar.nameRender(RoleNameRenderRule.of(QihaiMod.MOD_ID, path)
                .entryKey(path)
                .role(role)
                .phase(RoleRenderPhase.NAMEPLATE)
                .color(color)
                .build());
    }
}
