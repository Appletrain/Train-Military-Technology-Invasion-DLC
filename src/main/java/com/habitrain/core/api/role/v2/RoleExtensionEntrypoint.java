package com.habitrain.core.api.role.v2;

/**
 * Habitrain 角色扩展 entrypoint（编译桩；运行时由 habitrain_core 提供）。
 */
public interface RoleExtensionEntrypoint {
    void register(RoleExtensionRegistrar registrar);

    default boolean requiresClient() {
        return false;
    }
}
