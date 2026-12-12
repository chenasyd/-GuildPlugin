package com.guild.core.module;

import org.bukkit.configuration.file.YamlConfiguration;

/**
 * 从 {@code module.yml} 解析的 Guild API 需求。
 */
public final class ModuleApiRequirement {

    private final ModuleApiVersion minimum;
    private final ModuleApiVersion maximumExclusive;
    private final ModuleApiVersion compileTarget;
    private final String rawMin;
    private final String rawMax;

    private ModuleApiRequirement(ModuleApiVersion minimum, ModuleApiVersion maximumExclusive,
                                 ModuleApiVersion compileTarget, String rawMin, String rawMax) {
        this.minimum = minimum;
        this.maximumExclusive = maximumExclusive;
        this.compileTarget = compileTarget;
        this.rawMin = rawMin;
        this.rawMax = rawMax;
    }

    public static ModuleApiRequirement fromDescriptor(ModuleDescriptor descriptor) {
        return fromConfigValues(
                descriptor.getGuildApiMin(),
                descriptor.getGuildApiMaxExclusive(),
                descriptor.getApiVersion());
    }

    static ModuleApiRequirement fromConfigValues(String guildApiMin, String guildApiMax, String apiVersionLegacy) {
        String compileRaw = apiVersionLegacy != null ? apiVersionLegacy : "1.0.0";
        ModuleApiVersion compileTarget = ModuleApiVersion.parse(compileRaw);

        String minRaw = guildApiMin;
        ModuleApiVersion minimum;
        if (minRaw != null && !minRaw.isBlank()) {
            minimum = ModuleApiVersion.parse(minRaw);
        } else {
            minimum = ModuleApiVersion.parse(com.guild.sdk.GuildApiVersions.MIN_SUPPORTED);
            minRaw = com.guild.sdk.GuildApiVersions.MIN_SUPPORTED;
        }

        ModuleApiVersion maxEx = null;
        if (guildApiMax != null && !guildApiMax.isBlank()) {
            maxEx = ModuleApiVersion.parse(guildApiMax);
        }

        return new ModuleApiRequirement(minimum, maxEx, compileTarget, minRaw, guildApiMax);
    }

    public ModuleApiVersion minimum() {
        return minimum;
    }

    public ModuleApiVersion maximumExclusive() {
        return maximumExclusive;
    }

    public ModuleApiVersion compileTarget() {
        return compileTarget;
    }

    public String rawMinimum() {
        return rawMin;
    }

    public String rawMaximumExclusive() {
        return rawMax;
    }
}