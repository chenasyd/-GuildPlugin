package com.guild.core.geyser;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/** 检测 Geyser {@code java.auth-type} 是否为 FLOODGATE（仅此时 {@code floodgate:form} 信道有效）。 */
final class GeyserFloodgateAuth {

    private static volatile Boolean floodgateAuthCached;

    private GeyserFloodgateAuth() {}

    static boolean isFloodgateAuthEnabled() {
        if (floodgateAuthCached != null) {
            return floodgateAuthCached;
        }
        synchronized (GeyserFloodgateAuth.class) {
            if (floodgateAuthCached != null) {
                return floodgateAuthCached;
            }
            floodgateAuthCached = detect();
            return floodgateAuthCached;
        }
    }

    private static boolean detect() {
        try {
            Plugin geyser = Bukkit.getPluginManager().getPlugin("Geyser-Spigot");
            if (geyser == null) {
                return false;
            }
            ClassLoader loader = geyser.getClass().getClassLoader();
            Class<?> geyserClass = Class.forName("org.geysermc.api.Geyser", true, loader);
            Object api = geyserClass.getMethod("api").invoke(null);
            if (api == null) {
                return false;
            }
            Object config = api.getClass().getMethod("config").invoke(api);
            Object javaSection = config.getClass().getMethod("java").invoke(config);
            Object authType = javaSection.getClass().getMethod("authType").invoke(javaSection);
            return authType != null && "FLOODGATE".equals(authType.toString());
        } catch (Exception e) {
            return false;
        }
    }
}