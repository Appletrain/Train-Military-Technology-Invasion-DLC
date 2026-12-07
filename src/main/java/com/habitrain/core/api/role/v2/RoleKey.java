package com.habitrain.core.api.role.v2;

import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Objects;

/** 角色 canonical key（编译桩）。 */
public record RoleKey(ResourceLocation location) {

    public RoleKey {
        Objects.requireNonNull(location, "location");
    }

    public static RoleKey of(String namespace, String path) {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        return new RoleKey(ResourceLocation.fromNamespaceAndPath(
                namespace.trim().toLowerCase(Locale.ROOT),
                path.trim().toLowerCase(Locale.ROOT)));
    }

    public static RoleKey of(ResourceLocation location) {
        return new RoleKey(location);
    }

    public String namespace() {
        return location.getNamespace();
    }

    public String path() {
        return location.getPath();
    }

    @Override
    public String toString() {
        return location.toString();
    }
}
