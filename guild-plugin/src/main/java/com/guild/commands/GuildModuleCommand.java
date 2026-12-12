package com.guild.commands;

import com.guild.GuildPlugin;
import com.guild.core.module.GuildModule;
import com.guild.core.module.ModuleDescriptor;
import com.guild.core.module.ModuleManager;
import com.guild.core.module.ModuleRegistry;
import com.guild.core.module.ModuleState;
import com.guild.core.config.OperatorCapabilitiesGate;
import com.guild.core.utils.ColorUtils;
import com.guild.module.cloud.CloudModuleRepository;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 模块管理命令 - 提供运行时热加载/卸载/重载/列表查看功能
 */
public class GuildModuleCommand implements CommandExecutor, TabCompleter {

    private final GuildPlugin plugin;
    private final CloudModuleRepository cloudRepo;
    private static final String PERMISSION = "guild.admin.module";

    public GuildModuleCommand(GuildPlugin plugin) {
        this.plugin = plugin;
        this.cloudRepo = new CloudModuleRepository(plugin);
        plugin.setCloudModuleRepository(cloudRepo);
    }

    public CloudModuleRepository getCloudRepo() {
        return cloudRepo;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(ColorUtils.colorize(plugin.getLanguageManager()
                    .getCoreMessage("command.no-permission", "")));
            return true;
        }

        // 记录管理指令到文件日志
        if (plugin.getFileLogger() != null) {
            String sourceName = (sender instanceof Player) ? ((Player) sender).getName() : "Console";
            plugin.getFileLogger().logAdmin(sourceName, 
                "/" + command.getName() + " " + String.join(" ", args));
        }

        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "list" -> handleList(sender);
            case "load" -> handleLoad(sender, args);
            case "unload" -> handleUnload(sender, args);
            case "reload" -> handleReload(sender, args);
            case "info" -> handleInfo(sender, args);
            case "cloud" -> handleCloud(sender, args);
            default -> sendUsage(sender);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command,
                                      String alias, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }
        if (args.length == 1) {
            return Arrays.asList("list", "load", "unload", "reload", "info", "cloud")
                    .stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase();
            ModuleManager mm = plugin.getServiceContainer().get(ModuleManager.class);
            if ("unload".equals(sub) || "reload".equals(sub) || "info".equals(sub)) {
                return mm.getRegistry().getModuleIds().stream()
                        .filter(id -> id.startsWith(args[1]))
                        .collect(Collectors.toList());
            }
            if ("load".equals(sub)) {
                File dir = mm.getModulesDirectory();
                if (dir.exists()) {
                    File[] jars = dir.listFiles((d, name) ->
                            name.endsWith(".jar") && name.startsWith(args[1]));
                    if (jars != null) {
                        return Arrays.stream(jars).map(File::getName)
                                .collect(Collectors.toList());
                    }
                }
            }
        }
        return List.of();
    }

    // ==================== 子命令处理 ====================

    private void handleList(CommandSender sender) {
        ModuleManager mm = plugin.getServiceContainer().get(ModuleManager.class);
        ModuleRegistry registry = mm.getRegistry();
        var lang = plugin.getLanguageManager();

        sender.sendMessage(ColorUtils.colorize("\n&e&l=== " +
                lang.getCoreMessage("module.command.list.title", "") + " ==="));

        if (registry.size() == 0) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.list.empty", "")));
            return;
        }

        for (String moduleId : registry.getModuleIds()) {
            ModuleState state = registry.getState(moduleId);
            ModuleDescriptor desc = registry.getModule(moduleId).getDescriptor();

            String statusColor = switch (state) {
                case ACTIVE -> "\u00a7a";
                case LOADING, DISABLING -> "\u00a7e";
                case ERROR -> "\u00a7c";
                default -> "\u00a77";
            };

            sender.sendMessage(ColorUtils.colorize(
                    lang.getCoreIndexedMessage("module.command.list.entry", "",
                            statusColor, moduleId, desc.getName(),
                            desc.getVersion(), state.name())
            ));
        }

        sender.sendMessage(ColorUtils.colorize(
                lang.getCoreIndexedMessage("module.command.list.footer", "",
                        String.valueOf(registry.size()))
        ));
    }

    private void handleLoad(CommandSender sender, String[] args) {
        var lang = plugin.getLanguageManager();

        if (args.length < 2) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.load.usage", "")));
            return;
        }

        String fileName = args[1];
        if (!fileName.endsWith(".jar")) {
            fileName += ".jar";
        }

        ModuleManager mm = plugin.getServiceContainer().get(ModuleManager.class);
        File moduleFile = new File(mm.getModulesDirectory(), fileName);

        if (!moduleFile.exists()) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.error.file-not-found", "", fileName)));
            return;
        }

        try {
            mm.loadModule(moduleFile);
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.load.success", "", fileName)));
        } catch (Exception e) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.load.failed",
                    "", fileName, e.getMessage())));
        }
    }

    private void handleUnload(CommandSender sender, String[] args) {
        var lang = plugin.getLanguageManager();

        if (args.length < 2) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.unload.usage", "")));
            return;
        }

        String moduleId = args[1];
        ModuleManager mm = plugin.getServiceContainer().get(ModuleManager.class);

        if (!mm.getRegistry().isLoaded(moduleId)) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.error.not-loaded", "", moduleId)));
            return;
        }

        boolean success = mm.unloadModule(moduleId);
        if (success) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.unload.success", "", moduleId)));
        } else {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.unload.failed", "", moduleId)));
        }
    }

    private void handleReload(CommandSender sender, String[] args) {
        var lang = plugin.getLanguageManager();

        if (args.length < 2) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.reload.usage", "")));
            return;
        }

        String moduleId = args[1];
        ModuleManager mm = plugin.getServiceContainer().get(ModuleManager.class);

        if (!mm.getRegistry().isLoaded(moduleId)) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.error.not-loaded", "", moduleId)));
            return;
        }

        boolean success = mm.reloadModule(moduleId);
        if (success) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.reload.success", "", moduleId)));
        } else {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.reload.failed", "", moduleId)));
        }
    }

    private void handleInfo(CommandSender sender, String[] args) {
        var lang = plugin.getLanguageManager();

        if (args.length < 2) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.info.usage", "")));
            return;
        }

        String moduleId = args[1];
        ModuleManager mm = plugin.getServiceContainer().get(ModuleManager.class);

        GuildModule module = mm.getRegistry().getModule(moduleId);
        if (module == null) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.error.not-loaded", "", moduleId)));
            return;
        }

        ModuleDescriptor desc = module.getDescriptor();
        ModuleState state = mm.getRegistry().getState(moduleId);

        String h = lang.getCoreMessage("module.command.info.header", "");
        sender.sendMessage(ColorUtils.colorize("&e&l=== " + h + " ==="));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.info.id", "", desc.getId())));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.info.name", "", desc.getName())));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.info.version", "", desc.getVersion())));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.info.author", "", desc.getAuthor())));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.info.type", "", desc.getType())));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.info.state", "", state.name())));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.info.description", "", desc.getDescription())));

        if (!desc.getDepends().isEmpty()) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.info.depends",
                    "", String.join(", ", desc.getDepends()))));
        }
        if (!desc.getSoftDepends().isEmpty()) {
            sender.sendMessage(ColorUtils.colorize(lang.getCoreIndexedMessage("module.command.info.soft-depends",
                    "", String.join(", ", desc.getSoftDepends()))));
        }
        sender.sendMessage(ColorUtils.colorize("&e&l=========================="));
    }

    private void handleCloud(CommandSender sender, String[] args) {
        if (!OperatorCapabilitiesGate.allowCommand(plugin, plugin.getLanguageManager(), sender)) {
            return;
        }
        if (args.length >= 2 && "download".equalsIgnoreCase(args[1]) && args.length >= 3) {
            cloudRepo.showModuleDownloadLinks(sender, args[2]);
        } else {
            cloudRepo.listModules(sender);
        }
    }

    private void sendUsage(CommandSender sender) {
        var lang = plugin.getLanguageManager();
        sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.usage-header", "")));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.usage-list", "")));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.usage-load", "")));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.usage-unload", "")));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.usage-reload", "")));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.usage-info", "")));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.usage-cloud", "")));
        sender.sendMessage(ColorUtils.colorize(lang.getCoreMessage("module.command.usage-cloud-download", "")));
    }
}
