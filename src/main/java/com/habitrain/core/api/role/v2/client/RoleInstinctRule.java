package com.habitrain.core.api.role.v2.client;

import com.habitrain.core.api.role.v2.RoleKey;

import java.util.Objects;

/** 声明式直觉规则（编译桩）。 */
public final class RoleInstinctRule {

    private final String namespace;
    private final String path;
    private final String entryKey;
    private final RoleKey viewerRole;
    private final RoleKey targetRole;
    private final InstinctPhase phase;
    private final int color;

    private RoleInstinctRule(Builder b) {
        this.namespace = Objects.requireNonNull(b.namespace, "namespace");
        this.path = Objects.requireNonNull(b.path, "path");
        this.entryKey = Objects.requireNonNull(b.entryKey, "entryKey");
        this.viewerRole = Objects.requireNonNull(b.viewerRole, "viewerRole");
        this.targetRole = Objects.requireNonNull(b.targetRole, "targetRole");
        this.phase = Objects.requireNonNull(b.phase, "phase");
        this.color = b.color;
    }

    public static Builder of(String namespace, String path) {
        return new Builder().namespace(namespace).path(path);
    }

    public String namespace() {
        return namespace;
    }

    public String path() {
        return path;
    }

    public String entryKey() {
        return entryKey;
    }

    public RoleKey viewerRole() {
        return viewerRole;
    }

    public RoleKey targetRole() {
        return targetRole;
    }

    public InstinctPhase phase() {
        return phase;
    }

    public int color() {
        return color;
    }

    public static final class Builder {
        private String namespace;
        private String path;
        private String entryKey;
        private RoleKey viewerRole;
        private RoleKey targetRole;
        private InstinctPhase phase = InstinctPhase.ALIVE_MIDDLE;
        private int color;

        private Builder namespace(String namespace) {
            this.namespace = namespace;
            return this;
        }

        private Builder path(String path) {
            this.path = path;
            return this;
        }

        public Builder entryKey(String entryKey) {
            this.entryKey = entryKey;
            return this;
        }

        public Builder viewerRole(RoleKey viewerRole) {
            this.viewerRole = viewerRole;
            return this;
        }

        public Builder targetRole(RoleKey targetRole) {
            this.targetRole = targetRole;
            return this;
        }

        public Builder phase(InstinctPhase phase) {
            this.phase = phase;
            return this;
        }

        public Builder color(int color) {
            this.color = color;
            return this;
        }

        public RoleInstinctRule build() {
            if (entryKey == null) {
                entryKey = path;
            }
            return new RoleInstinctRule(this);
        }
    }
}
