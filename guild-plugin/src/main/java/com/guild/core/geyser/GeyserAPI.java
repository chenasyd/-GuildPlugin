package com.guild.core.geyser;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Geyser API 静态工具类 —— 基于反射检测基岩版玩家，零编译依赖。
 * <p>
 * 必须通过 {@code Geyser-Spigot} 插件的 ClassLoader 加载 API 类（与
 * {@link BedrockFormSender}、Bungee {@code PlayerTypeDetector} 一致）。
 * 使用应用 ClassLoader 直接 {@code Class.forName} 会在 Paper/Spigot 隔离下失败。
 */
public final class GeyserAPI {

    private static final String GEYSER_PLUGIN_NAME = "Geyser-Spigot";

    private static boolean available = false;
    private static Logger logger;
    private static final Map<UUID, Boolean> bedrockCache = new ConcurrentHashMap<>();

    private static Object geyserApiInstance;
    private static Method isBedrockPlayerMethod;
    private static volatile boolean initAttempted;

    private GeyserAPI() {}

    /**
     * 初始化 — 检测 Geyser-Spigot 是否在线并缓存反射句柄。
     */
    public static void initialize(Logger pluginLogger) {
        logger = pluginLogger;
        tryInit();
    }

    /**
     * 关闭 — 清空缓存与反射句柄。
     */
    public static void shutdown() {
        bedrockCache.clear();
        geyserApiInstance = null;
        isBedrockPlayerMethod = null;
        available = false;
        initAttempted = false;
    }

    public static boolean isAvailable() {
        ensureReady();
        return available;
    }

    public static boolean isBedrockPlayer(Player player) {
        return isBedrockPlayer(player.getUniqueId());
    }

    public static boolean isBedrockPlayer(UUID uuid) {
        if (!ensureReady() || isBedrockPlayerMethod == null) {
            return false;
        }

        return bedrockCache.computeIfAbsent(uuid, id -> {
            try {
                return (boolean) isBedrockPlayerMethod.invoke(geyserApiInstance, id);
            } catch (Exception e) {
                return false;
            }
        });
    }

    /**
     * 玩家退出时清理缓存。
     */
    public static void onPlayerQuit(UUID uuid) {
        bedrockCache.remove(uuid);
    }

  private static boolean ensureReady() {
        if (available) {
            return true;
        }
        if (!initAttempted) {
            tryInit();
        }
        return available;
    }

    private static void tryInit() {
        initAttempted = true;
        available = false;
        geyserApiInstance = null;
        isBedrockPlayerMethod = null;

        try {
            Plugin geyserPlugin = Bukkit.getPluginManager().getPlugin(GEYSER_PLUGIN_NAME);
            if (geyserPlugin == null) {
                if (logger != null) {
                    logger.info("[GeyserAPI] " + GEYSER_PLUGIN_NAME + " not found — Bedrock detection disabled.");
                }
                return;
            }

            ClassLoader loader = geyserPlugin.getClass().getClassLoader();

            Class<?> geyserBootstrap = Class.forName("org.geysermc.api.Geyser", true, loader);
            boolean registered = (boolean) geyserBootstrap.getMethod("isRegistered").invoke(null);
            if (!registered) {
                if (logger != null) {
                    logger.info("[GeyserAPI] Geyser API not registered yet — will retry on next detection.");
                }
                initAttempted = false;
                return;
            }

            geyserApiInstance = geyserBootstrap.getMethod("api").invoke(null);
            if (geyserApiInstance == null) {
                if (logger != null) {
                    logger.info("[GeyserAPI] Geyser.api() returned null.");
                }
                return;
            }

            Class<?> apiBaseClass = Class.forName("org.geysermc.api.GeyserApiBase", true, loader);
            isBedrockPlayerMethod = apiBaseClass.getMethod("isBedrockPlayer", UUID.class);

            available = true;
            if (logger != null) {
                logger.info("[GeyserAPI] Geyser detected via plugin ClassLoader — Bedrock support enabled.");
            }
        } catch (ClassNotFoundException e) {
            if (logger != null) {
                logger.info("[GeyserAPI] Geyser API classes not found — Bedrock detection disabled.");
            }
        } catch (Exception e) {
            if (logger != null) {
                logger.info("[GeyserAPI] Geyser not available ("
                        + e.getClass().getSimpleName() + ": " + e.getMessage() + ").");
            }
        }
    }
}