package com.habitrain.core.api.role.v2.definition;

import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.api.SRERole;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.cca.api.v3.component.ComponentKey;

import java.util.Objects;

/** 兼容性配置（编译桩）。 */
public record RoleCompatibilityProfile(
        @Nullable ComponentKey<? extends RoleComponent> componentKey,
        boolean canSeeCoin,
        boolean canPickUpRevolver,
        boolean canBeRandomed,
        boolean otherModeRole,
        SRERole.SpecialMapRoleMap specialMapRole,
        boolean hiddenForRotation,
        int occupiedRoleCount) {

    public RoleCompatibilityProfile {
        specialMapRole = specialMapRole == null ? SRERole.SpecialMapRoleMap.ALL : specialMapRole;
        if (occupiedRoleCount < 1) {
            occupiedRoleCount = 1;
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private @Nullable ComponentKey<? extends RoleComponent> componentKey;
        private boolean canSeeCoin;
        private boolean canPickUpRevolver;
        private boolean canBeRandomed;
        private boolean otherModeRole;
        private SRERole.SpecialMapRoleMap specialMapRole = SRERole.SpecialMapRoleMap.ALL;
        private boolean hiddenForRotation;
        private int occupiedRoleCount = 1;

        public Builder componentKey(ComponentKey<? extends RoleComponent> key) {
            this.componentKey = Objects.requireNonNull(key, "componentKey");
            return this;
        }

        public Builder canSeeCoin() {
            this.canSeeCoin = true;
            return this;
        }

        public Builder canBeRandomed() {
            this.canBeRandomed = true;
            return this;
        }

        public Builder occupiedRoleCount(int count) {
            this.occupiedRoleCount = count;
            return this;
        }

        public RoleCompatibilityProfile build() {
            return new RoleCompatibilityProfile(componentKey, canSeeCoin, canPickUpRevolver,
                    canBeRandomed, otherModeRole, specialMapRole, hiddenForRotation, occupiedRoleCount);
        }
    }
}
