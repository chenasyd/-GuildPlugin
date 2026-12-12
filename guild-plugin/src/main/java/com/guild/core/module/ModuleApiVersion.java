package com.guild.core.module;

import com.guild.update.UpdateManager;

import java.util.Objects;

/** 解析 {@code x.y.z} Guild API 版本（不含插件发行后缀）。 */
public final class ModuleApiVersion implements Comparable<ModuleApiVersion> {

    private final int major;
    private final int minor;
    private final int patch;
    private final String raw;

    private ModuleApiVersion(int major, int minor, int patch, String raw) {
        this.major = major;
        this.minor = minor;
        this.patch = patch;
        this.raw = raw;
    }

    public static ModuleApiVersion parse(String version) {
        if (version == null || version.isBlank()) {
            return null;
        }
        String normalized = version.trim();
        if (normalized.startsWith("v") || normalized.startsWith("V")) {
            normalized = normalized.substring(1);
        }
        int dash = normalized.indexOf('-');
        if (dash > 0) {
            normalized = normalized.substring(0, dash);
        }
        String[] parts = normalized.split("\\.");
        if (parts.length < 2) {
            return null;
        }
        try {
            int major = Integer.parseInt(parts[0]);
            int minor = Integer.parseInt(parts[1]);
            int patch = parts.length > 2 ? Integer.parseInt(parts[2].replaceAll("[^0-9]", "")) : 0;
            return new ModuleApiVersion(major, minor, patch, major + "." + minor + "." + patch);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static ModuleApiVersion fromPluginDescription(String pluginVersion) {
        UpdateManager.PluginVersion parsed = UpdateManager.parseVersion(pluginVersion);
        if (parsed == null) {
            return parse(pluginVersion);
        }
        return new ModuleApiVersion(parsed.major, parsed.minor, parsed.patch,
                parsed.major + "." + parsed.minor + "." + parsed.patch);
    }

    public String raw() {
        return raw;
    }

    @Override
    public int compareTo(ModuleApiVersion other) {
        Objects.requireNonNull(other);
        int c = Integer.compare(major, other.major);
        if (c != 0) {
            return c;
        }
        c = Integer.compare(minor, other.minor);
        if (c != 0) {
            return c;
        }
        return Integer.compare(patch, other.patch);
    }

    @Override
    public String toString() {
        return raw;
    }
}