package com.habitrain.core.api.role.v2.client;

import com.habitrain.core.api.role.v2.RoleKey;

import java.util.Objects;

/** 名字渲染规则（编译桩）。 */
public final class RoleNameRenderRule {

    private final String namespace;
    private final String path;
    private final String entryKey;
    private final RoleKey role;
    private final RoleRenderPhase phase;
    private final int color;

    private RoleNameRenderRule(Builder b) {
        this.namespace = Objects.requireNonNull(b.namespace, "namespace");
        this.path = Objects.requireNonNull(b.path, "path");
        this.entryKey = Objects.requireNonNull(b.entryKey, "entryKey");
        this.role = Objects.requireNonNull(b.role, "role");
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

    public RoleKey role() {
        return role;
    }

    public RoleRenderPhase phase() {
        return phase;
    }

    public int color() {
        return color;
    }

    public static final class Builder {
        private String namespace;
        private String path;
        private String entryKey;
        private RoleKey role;
        private RoleRenderPhase phase = RoleRenderPhase.NAMEPLATE;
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

        public Builder role(RoleKey role) {
            this.role = role;
            return this;
        }

        public Builder phase(RoleRenderPhase phase) {
            this.phase = phase;
            return this;
        }

        public Builder color(int color) {
            this.color = color;
            return this;
        }

        public RoleNameRenderRule build() {
            if (entryKey == null) {
                entryKey = path;
            }
            return new RoleNameRenderRule(this);
        }
    }
}
