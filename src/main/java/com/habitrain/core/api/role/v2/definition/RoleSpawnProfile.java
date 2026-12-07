package com.habitrain.core.api.role.v2.definition;

/** 刷出配置（编译桩）。 */
public record RoleSpawnProfile(
        int defaultMaxCount,
        int defaultEnableChance,
        int defaultEnableNeedPlayerCount,
        int defaultEnableMaxPlayerCount) {

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private int defaultMaxCount = 1;
        private int defaultEnableChance = 100;
        private int defaultEnableNeedPlayerCount;
        private int defaultEnableMaxPlayerCount;

        public Builder defaultMax(int count) {
            this.defaultMaxCount = count;
            return this;
        }

        public Builder enableChance(int chance) {
            this.defaultEnableChance = chance;
            return this;
        }

        public Builder needPlayerCount(int count) {
            this.defaultEnableNeedPlayerCount = count;
            return this;
        }

        public Builder maxPlayerCount(int count) {
            this.defaultEnableMaxPlayerCount = count;
            return this;
        }

        public RoleSpawnProfile build() {
            return new RoleSpawnProfile(defaultMaxCount, defaultEnableChance,
                    defaultEnableNeedPlayerCount, defaultEnableMaxPlayerCount);
        }
    }
}
