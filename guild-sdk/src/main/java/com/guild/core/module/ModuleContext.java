package com.guild.core.module;

import com.guild.GuildPlugin;
import com.guild.core.ServiceContainer;
import com.guild.core.events.EventBus;
import com.guild.core.gui.GUI;
import com.guild.core.gui.GUIManager;
import com.guild.core.language.LanguageManager;
import com.guild.sdk.GuildApiVersions;
import com.guild.sdk.GuildPluginAPI;
import com.guild.sdk.api.GuildMemberAPI;
import com.guild.sdk.api.GuildQueryAPI;
import com.guild.sdk.api.ModuleEventAPI;
import com.guild.sdk.api.ModuleExtensionAPI;
import com.guild.sdk.api.ModuleHomeProtectAPI;
import com.guild.sdk.api.ModuleRuntimeAPI;
import com.guild.sdk.api.SdkCurrencyAPI;
import com.guild.sdk.config.ModuleConfigSection;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.logging.Logger;

public class ModuleContext {
    private final GuildPlugin plugin;
    private final ModuleDescriptor descriptor;
    private final GuildPluginAPI api;
    private final ModuleConfigSection config;
    private final Logger logger;
    private final String negotiatedGuildApiVersion;

    public ModuleContext(GuildPlugin plugin, ModuleDescriptor descriptor, GuildPluginAPI sharedApi) {
        this(plugin, descriptor, sharedApi, GuildApiVersions.CURRENT);
    }

    public ModuleContext(GuildPlugin plugin, ModuleDescriptor descriptor, GuildPluginAPI sharedApi,
                         String negotiatedGuildApiVersion) {
        this.plugin = plugin;
        this.descriptor = descriptor;
        this.api = sharedApi;
        this.negotiatedGuildApiVersion = negotiatedGuildApiVersion;
        this.config = new ModuleConfigSection(plugin, descriptor != null ? descriptor.getId() : "module");
        this.logger = Logger.getLogger("GuildModule");
    }

    public GuildPlugin getPlugin() { return plugin; }

    public GuildPluginAPI getApi() { return api; }

    /** 主插件当前提供的 Guild API 版本。 */
    public String getProvidedGuildApiVersion() {
        return api.getGuildApiVersion();
    }

    /** 本模块加载时协商使用的 Guild API 版本。 */
    public String getNegotiatedGuildApiVersion() {
        return negotiatedGuildApiVersion;
    }

    /** 公会只读查询域 API（与 {@link #getApi()} 同一实例）。 */
    public GuildQueryAPI getGuildQueryApi() { return api; }

    /** 成员写操作域 API。 */
    public GuildMemberAPI getGuildMemberApi() { return api; }

    /** GUI / 命令 / 占位符注册域 API。 */
    public ModuleExtensionAPI getModuleExtensionApi() { return api; }

    /** 事件订阅域 API。 */
    public ModuleEventAPI getModuleEventApi() { return api; }

    /** 模块货币域 API（字符串类型）。 */
    public SdkCurrencyAPI getSdkCurrencyApi() { return api; }

    /** HTTP / 时间 / 控制台 / 语言资源域 API。 */
    public ModuleRuntimeAPI getModuleRuntimeApi() { return api; }

    /** Home 保护协调域 API。 */
    public ModuleHomeProtectAPI getModuleHomeProtectApi() { return api; }

    public ServiceContainer getServiceContainer() { return null; }

    public EventBus getEventBus() { return null; }

    public GUIManager getGuiManager() { return null; }

    public LanguageManager getLanguageManager() { return null; }

    public ModuleDescriptor getDescriptor() { return descriptor; }

    public ModuleConfigSection getConfig() { return config; }

    public Logger getLogger() { return logger; }

    public void sendMessage(Player player, String key, Object... args) {
    }

    public String getMessage(String key, Object... args) {
        if (args != null && args.length > 0 && args[0] != null) {
            return args[0].toString();
        }
        return "";
    }

    public void registerEvents(Listener listener) {
    }

    public void trackListener(Listener listener) {
    }

    public void cleanupTrackedRegistrations() {
    }

    public void runSync(Runnable task) {
    }

    public void runAsync(Runnable task) {
    }

    public void runLater(long delayTicks, Runnable task) {
    }

    public void runTimer(long delayTicks, long periodTicks, Runnable task) {
    }

    public void openGUI(Player player, GUI gui) {
    }

    public boolean navigateBack(Player player) {
        return false;
    }
}
