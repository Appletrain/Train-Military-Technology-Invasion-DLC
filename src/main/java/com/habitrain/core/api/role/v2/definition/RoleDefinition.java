package com.habitrain.core.api.role.v2.definition;

import com.habitrain.core.api.role.v2.RoleKey;
import io.wifi.starrailexpress.api.SRERole;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * ADD 角色定义（编译桩；仅覆盖本模组用到的 builder 方法）。
 */
public final class RoleDefinition {

    @FunctionalInterface
    public interface RoleFactory {
        SRERole create(RoleDefinition definition);
    }

    private final RoleKey key;
    private final RolePresentation presentation;
    private final RoleFactionProfile faction;
    private final RoleSpawnProfile spawn;
    private final RoleCompatibilityProfile compatibility;
    private final @Nullable RoleVisibilityProfile visibility;
    private final @Nullable RoleFactory roleFactory;
    private final int maxSprintTime;
    private final boolean canSeeTime;

    private RoleDefinition(Builder b) {
        this.key = Objects.requireNonNull(b.key, "key");
        this.presentation = Objects.requireNonNull(b.presentation, "presentation");
        this.faction = Objects.requireNonNull(b.faction, "faction");
        this.spawn = Objects.requireNonNull(b.spawn, "spawn");
        this.compatibility = Objects.requireNonNull(b.compatibility, "compatibility");
        this.visibility = b.visibility;
        this.roleFactory = b.roleFactory;
        this.maxSprintTime = b.maxSprintTime;
        this.canSeeTime = b.canSeeTime;
    }

    public static Builder builder(RoleKey key) {
        return new Builder().key(key);
    }

    public RoleKey key() {
        return key;
    }

    public RolePresentation presentation() {
        return presentation;
    }

    public RoleFactionProfile faction() {
        return faction;
    }

    public RoleSpawnProfile spawn() {
        return spawn;
    }

    public RoleCompatibilityProfile compatibility() {
        return compatibility;
    }

    public @Nullable RoleVisibilityProfile visibility() {
        return visibility;
    }

    public @Nullable RoleFactory roleFactory() {
        return roleFactory;
    }

    public int maxSprintTime() {
        return maxSprintTime;
    }

    public boolean canSeeTime() {
        return canSeeTime;
    }

    public static final class Builder {
        private RoleKey key;
        private RolePresentation presentation;
        private RoleFactionProfile faction;
        private RoleSpawnProfile spawn;
        private RoleCompatibilityProfile compatibility;
        private @Nullable RoleVisibilityProfile visibility;
        private @Nullable RoleFactory roleFactory;
        private int maxSprintTime = -1;
        private boolean canSeeTime;

        public Builder key(RoleKey key) {
            this.key = Objects.requireNonNull(key, "key");
            return this;
        }

        public Builder presentation(RolePresentation presentation) {
            this.presentation = Objects.requireNonNull(presentation, "presentation");
            return this;
        }

        public Builder faction(RoleFactionProfile faction) {
            this.faction = Objects.requireNonNull(faction, "faction");
            return this;
        }

        public Builder spawn(RoleSpawnProfile spawn) {
            this.spawn = Objects.requireNonNull(spawn, "spawn");
            return this;
        }

        public Builder compatibility(RoleCompatibilityProfile compatibility) {
            this.compatibility = Objects.requireNonNull(compatibility, "compatibility");
            return this;
        }

        public Builder visibility(@Nullable RoleVisibilityProfile visibility) {
            this.visibility = visibility;
            return this;
        }

        public Builder roleFactory(RoleFactory roleFactory) {
            this.roleFactory = Objects.requireNonNull(roleFactory, "roleFactory");
            return this;
        }

        public Builder maxSprintTime(int maxSprintTime) {
            this.maxSprintTime = maxSprintTime;
            return this;
        }

        public Builder canSeeTime(boolean canSeeTime) {
            this.canSeeTime = canSeeTime;
            return this;
        }

        public RoleDefinition build() {
            if (key == null) {
                throw new IllegalStateException("key required");
            }
            if (presentation == null) {
                throw new IllegalStateException("presentation required");
            }
            if (faction == null) {
                throw new IllegalStateException("faction required");
            }
            if (spawn == null) {
                throw new IllegalStateException("spawn required");
            }
            if (compatibility == null) {
                throw new IllegalStateException("compatibility required");
            }
            if (maxSprintTime < 0) {
                throw new IllegalStateException("maxSprintTime required (>= 0)");
            }
            return new RoleDefinition(this);
        }
    }
}
