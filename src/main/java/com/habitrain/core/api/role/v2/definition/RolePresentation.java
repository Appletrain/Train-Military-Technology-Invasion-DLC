package com.habitrain.core.api.role.v2.definition;

import io.wifi.starrailexpress.api.SRERole.MoodType;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/** 角色展示配置（编译桩）。 */
public record RolePresentation(
        int color,
        MoodType moodType,
        @Nullable String nameKey,
        @Nullable String descriptionKey,
        @Nullable String simpleDescriptionKey,
        @Nullable String objectivesKey,
        @Nullable String icon) {

    public RolePresentation {
        Objects.requireNonNull(moodType, "moodType");
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private int color;
        private MoodType moodType = MoodType.REAL;
        private @Nullable String nameKey;
        private @Nullable String descriptionKey;
        private @Nullable String simpleDescriptionKey;
        private @Nullable String objectivesKey;
        private @Nullable String icon;

        public Builder color(int color) {
            this.color = color;
            return this;
        }

        public Builder moodType(MoodType moodType) {
            this.moodType = Objects.requireNonNull(moodType, "moodType");
            return this;
        }

        public Builder nameKey(String nameKey) {
            this.nameKey = nameKey;
            return this;
        }

        public Builder descriptionKey(String descriptionKey) {
            this.descriptionKey = descriptionKey;
            return this;
        }

        public Builder simpleDescriptionKey(String simpleDescriptionKey) {
            this.simpleDescriptionKey = simpleDescriptionKey;
            return this;
        }

        public Builder objectivesKey(String objectivesKey) {
            this.objectivesKey = objectivesKey;
            return this;
        }

        public Builder icon(String icon) {
            this.icon = icon;
            return this;
        }

        public RolePresentation build() {
            return new RolePresentation(color, moodType, nameKey, descriptionKey,
                    simpleDescriptionKey, objectivesKey, icon);
        }
    }
}
