package com.habitrain.core.api.role.v2.definition;

/** 阵营配置（编译桩）。 */
public record RoleFactionProfile(
        boolean innocent,
        boolean canUseKiller,
        boolean neutral,
        boolean vigilanteTeam,
        boolean neutralExplicit,
        boolean vigilanteTeamExplicit,
        boolean neutralForKiller,
        boolean neutralForInnocent,
        boolean mafiaTeam,
        boolean neutralForKillerExplicit,
        boolean neutralForInnocentExplicit,
        boolean mafiaTeamExplicit) {

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private boolean innocent;
        private boolean canUseKiller;
        private boolean neutral;
        private boolean vigilanteTeam;
        private boolean neutralExplicit;
        private boolean vigilanteTeamExplicit;
        private boolean neutralForKiller;
        private boolean neutralForInnocent;
        private boolean mafiaTeam;
        private boolean neutralForKillerExplicit;
        private boolean neutralForInnocentExplicit;
        private boolean mafiaTeamExplicit;

        public Builder innocent() {
            this.innocent = true;
            return this;
        }

        public Builder killer() {
            this.canUseKiller = true;
            return this;
        }

        public Builder neutral() {
            this.neutral = true;
            this.neutralExplicit = true;
            return this;
        }

        public Builder vigilanteTeam() {
            this.vigilanteTeam = true;
            this.vigilanteTeamExplicit = true;
            return this;
        }

        public Builder neutralForKiller() {
            this.neutralForKiller = true;
            this.neutralForKillerExplicit = true;
            return this;
        }

        public RoleFactionProfile build() {
            return new RoleFactionProfile(innocent, canUseKiller, neutral, vigilanteTeam,
                    neutralExplicit, vigilanteTeamExplicit, neutralForKiller, neutralForInnocent,
                    mafiaTeam, neutralForKillerExplicit, neutralForInnocentExplicit, mafiaTeamExplicit);
        }
    }
}
