package com.guild.sdk;

/**
 * Guild 模块 SDK 与主插件之间的 API 版本契约（与插件发行号 {@code plugin.yml version} 解耦）。
 * <p>
 * 模块应在 {@code module.yml} 中声明 {@code guild-api.min}；{@code api-version} 表示模块编译目标版本。
 */
public final class GuildApiVersions {

    /** 当前主插件提供的 Guild API 版本。 */
    public static final String CURRENT = "1.6.7";

    /** 主插件仍保证向后兼容的最低 API 版本。 */
    public static final String MIN_SUPPORTED = "1.6.3";

    private GuildApiVersions() {
    }
}