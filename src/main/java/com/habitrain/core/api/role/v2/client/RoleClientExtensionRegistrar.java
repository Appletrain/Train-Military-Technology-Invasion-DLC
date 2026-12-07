package com.habitrain.core.api.role.v2.client;

/**
 * Habitrain 角色客户端扩展注册器（编译桩；运行时由 habitrain_core 提供）。
 * <p>
 * 仅声明本模组实际调用的方法。
 */
public interface RoleClientExtensionRegistrar {
    void instinct(RoleInstinctRule rule);

    void nameRender(RoleNameRenderRule rule);
}
