package com.habitrain.core.api.role.v2;

import com.habitrain.core.api.role.v2.definition.RoleDefinition;
import io.wifi.starrailexpress.api.SRERole;

/**
 * Habitrain 角色扩展注册器（编译桩；运行时由 habitrain_core 提供）。
 */
public interface RoleExtensionRegistrar {
    SRERole add(RoleDefinition definition);
}
