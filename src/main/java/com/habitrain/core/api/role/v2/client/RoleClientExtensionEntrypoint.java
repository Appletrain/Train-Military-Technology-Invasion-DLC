package com.habitrain.core.api.role.v2.client;

/**
 * Habitrain 角色客户端扩展 entrypoint（编译桩；运行时由 habitrain_core 提供）。
 */
public interface RoleClientExtensionEntrypoint {
    void register(RoleClientExtensionRegistrar registrar);
}
