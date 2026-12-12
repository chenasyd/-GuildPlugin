package com.guild.core.module;

import com.guild.sdk.GuildApiVersions;

/**
 * 加载模块前协商 Guild API 版本：主插件提供 {@link GuildApiVersions#CURRENT}，模块声明 min/max。
 */
public final class ModuleApiNegotiator {

    public enum Status {
        /** 使用 {@link #effectiveApiVersion()} 加载 */
        COMPATIBLE,
        /** 主插件过旧，无法满足模块 {@code guild-api.min} */
        PLUGIN_TOO_OLD,
        /** 主插件过新，超出模块声明的 {@code guild-api.max} */
        PLUGIN_TOO_NEW_FOR_MODULE,
        /** 无法解析版本字符串 */
        INVALID_REQUIREMENT
    }

    public record Result(Status status, String effectiveApiVersion, String messageKey) {
    }

    private ModuleApiNegotiator() {
    }

    public static Result negotiate(ModuleApiRequirement requirement) {
        ModuleApiVersion core = ModuleApiVersion.parse(GuildApiVersions.CURRENT);
        if (core == null) {
            return new Result(Status.INVALID_REQUIREMENT, GuildApiVersions.CURRENT, "module.error.api-invalid-core");
        }
        if (requirement == null || requirement.minimum() == null) {
            return new Result(Status.INVALID_REQUIREMENT, GuildApiVersions.CURRENT, "module.error.api-invalid-module");
        }

        if (core.compareTo(requirement.minimum()) < 0) {
            return new Result(Status.PLUGIN_TOO_OLD, core.raw(), "module.error.api-plugin-too-old");
        }

        ModuleApiVersion maxEx = requirement.maximumExclusive();
        if (maxEx != null && core.compareTo(maxEx) >= 0) {
            return new Result(Status.PLUGIN_TOO_NEW_FOR_MODULE, core.raw(), "module.error.api-module-max-exceeded");
        }

        return new Result(Status.COMPATIBLE, selectEffectiveApi(core, requirement), "module.info.api-negotiated");
    }

    /**
     * 模块运行时使用的 API 级别：在核心与模块编译目标之间取可兼容的较高者，且不超过核心。
     */
    private static String selectEffectiveApi(ModuleApiVersion core, ModuleApiRequirement requirement) {
        ModuleApiVersion compile = requirement.compileTarget();
        if (compile == null) {
            return core.raw();
        }
        if (compile.compareTo(core) > 0) {
            return core.raw();
        }
        if (compile.compareTo(requirement.minimum()) < 0) {
            return requirement.minimum().raw();
        }
        return compile.raw();
    }
}