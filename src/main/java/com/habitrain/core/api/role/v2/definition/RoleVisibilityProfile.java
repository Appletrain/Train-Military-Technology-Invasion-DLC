package com.habitrain.core.api.role.v2.definition;

/** 可见性 / 本能配置（编译桩）。 */
public record RoleVisibilityProfile(
        boolean canUseInstinct,
        boolean instinctNightVision,
        boolean canSeeTeammateKiller) {

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private boolean canUseInstinct;
        private boolean instinctNightVision;
        private boolean canSeeTeammateKiller;

        public Builder canUseInstinct() {
            this.canUseInstinct = true;
            return this;
        }

        public Builder instinctNightVision() {
            this.instinctNightVision = true;
            return this;
        }

        public Builder canSeeTeammateKiller() {
            this.canSeeTeammateKiller = true;
            return this;
        }

        public Builder canSeeTeammateKiller(boolean value) {
            this.canSeeTeammateKiller = value;
            return this;
        }

        public RoleVisibilityProfile build() {
            return new RoleVisibilityProfile(canUseInstinct, instinctNightVision, canSeeTeammateKiller);
        }
    }
}
