package com.guild.core.geyser;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.lang.reflect.Method;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 加载 {@code GeyserFormBridge}：以 Geyser 插件 ClassLoader 为父类、临时 JAR 为 URL 的子 ClassLoader。
 */
final class GeyserFormBridgeInstaller {

    private static final String BRIDGE_BINARY_NAME = "com.guild.geyser.bridge.GeyserFormBridge";
    private static final String BRIDGE_CLASS_ENTRY = "com/guild/geyser/bridge/GeyserFormBridge.class";
    /** 与本类同包，避免部分服务端对根路径资源的 ClassLoader 限制 */
    private static final String BRIDGE_BIN_RESOURCE = "geyser-form-bridge.bin";
    private static final String BRIDGE_LEGACY_RESOURCE = "geyser-bridge/com/guild/geyser/bridge/GeyserFormBridge.class";

    private static volatile URLClassLoader bridgeClassLoader;
    private static volatile Method bridgeSendMethod;
    private static volatile Path bridgeJarPath;

    private GeyserFormBridgeInstaller() {}

    static boolean isReady() {
        return bridgeSendMethod != null;
    }

    static Method sendMethod() {
        return bridgeSendMethod;
    }

    static synchronized boolean install(Plugin geyserPlugin, Logger logger) {
        if (bridgeSendMethod != null) {
            return true;
        }
        try {
            ClassLoader geyserLoader = geyserPlugin.getClass().getClassLoader();
            byte[] bytes = loadBridgeBytes();
            URLClassLoader child = createBridgeClassLoader(geyserLoader, bytes);
            Class<?> bridge = Class.forName(BRIDGE_BINARY_NAME, true, child);
            Method send = bridge.getMethod("send", Object.class, String.class, int.class,
                    java.util.function.Consumer.class);
            bridgeClassLoader = child;
            bridgeSendMethod = send;
            if (logger != null) {
                logger.info("[BedrockForm] GeyserFormBridge loaded (child ClassLoader, parent=Geyser).");
            }
            return true;
        } catch (Exception e) {
            closeBridgeLoaderQuietly();
            if (logger != null) {
                logger.log(Level.WARNING, "[BedrockForm] GeyserFormBridge install failed: " + e.getMessage(), e);
            }
            return false;
        }
    }

    private static URLClassLoader createBridgeClassLoader(ClassLoader geyserLoader, byte[] classBytes)
            throws Exception {
        Path jar = bridgeJarPath;
        if (jar == null || !Files.isRegularFile(jar)) {
            jar = writeBridgeJar(classBytes);
            bridgeJarPath = jar;
        }
        URL jarUrl = jar.toUri().toURL();
        return new URLClassLoader("guild-geyser-form-bridge", new URL[] {jarUrl}, geyserLoader);
    }

    private static void closeBridgeLoaderQuietly() {
        bridgeSendMethod = null;
        URLClassLoader loader = bridgeClassLoader;
        bridgeClassLoader = null;
        if (loader != null) {
            try {
                loader.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static Path writeBridgeJar(byte[] classBytes) throws Exception {
        Path jar = Files.createTempFile("guild-geyser-form-bridge-", ".jar");
        jar.toFile().deleteOnExit();
        try (OutputStream fos = Files.newOutputStream(jar);
             JarOutputStream jos = new JarOutputStream(fos)) {
            JarEntry entry = new JarEntry(BRIDGE_CLASS_ENTRY);
            jos.putNextEntry(entry);
            jos.write(classBytes);
            jos.closeEntry();
        }
        return jar;
    }

    private static byte[] loadBridgeBytes() throws Exception {
        List<String> tried = new ArrayList<>();
        byte[] bytes = readFirstAvailable(tried);
        if (bytes != null && bytes.length > 0) {
            return bytes;
        }
        throw new IllegalStateException("GeyserFormBridge bytes not found in plugin JAR (tried: "
                + String.join(", ", tried) + "). Rebuild with: mvn -pl guild-plugin package");
    }

    private static byte[] readFirstAvailable(List<String> tried) {
        byte[] fromBin = tryStream(GeyserFormBridgeInstaller.class.getResourceAsStream(BRIDGE_BIN_RESOURCE), tried,
                "classpath:" + BRIDGE_BIN_RESOURCE);
        if (fromBin != null) {
            return fromBin;
        }
        fromBin = tryStream(GeyserFormBridgeInstaller.class.getResourceAsStream("/com/guild/core/geyser/"
                + BRIDGE_BIN_RESOURCE), tried, "classpath:/com/guild/core/geyser/" + BRIDGE_BIN_RESOURCE);
        if (fromBin != null) {
            return fromBin;
        }

        for (String path : List.of(BRIDGE_LEGACY_RESOURCE, "/" + BRIDGE_LEGACY_RESOURCE)) {
            byte[] legacy = tryStream(GeyserFormBridgeInstaller.class.getClassLoader().getResourceAsStream(
                    path.startsWith("/") ? path.substring(1) : path), tried, "classpath:" + path);
            if (legacy != null) {
                return legacy;
            }
        }

        Plugin guild = Bukkit.getPluginManager().getPlugin("GuildPlugin");
        if (guild instanceof JavaPlugin javaPlugin) {
            byte[] viaPlugin = tryStream(javaPlugin.getResource("com/guild/core/geyser/" + BRIDGE_BIN_RESOURCE),
                    tried, "GuildPlugin.getResource(bin)");
            if (viaPlugin != null) {
                return viaPlugin;
            }
            viaPlugin = tryStream(javaPlugin.getResource(BRIDGE_LEGACY_RESOURCE), tried,
                    "GuildPlugin.getResource(legacy)");
            if (viaPlugin != null) {
                return viaPlugin;
            }
            byte[] fromJar = readFromGuildPluginJar(javaPlugin, tried);
            if (fromJar != null) {
                return fromJar;
            }
        }
        return null;
    }

    private static byte[] readFromGuildPluginJar(JavaPlugin plugin, List<String> tried) {
        File jarFile = pluginJarFile(plugin);
        if (jarFile == null || !jarFile.isFile()) {
            return null;
        }
        Path file = jarFile.toPath();
        tried.add("jar:" + file);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        for (String entry : List.of(
                "com/guild/core/geyser/" + BRIDGE_BIN_RESOURCE,
                BRIDGE_LEGACY_RESOURCE,
                BRIDGE_CLASS_ENTRY)) {
            try (JarFile jar = new JarFile(file.toFile())) {
                JarEntry je = jar.getJarEntry(entry);
                if (je == null) {
                    continue;
                }
                try (InputStream in = jar.getInputStream(je)) {
                    tried.add("jar-entry:" + entry);
                    return in.readAllBytes();
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static File pluginJarFile(JavaPlugin plugin) {
        try {
            Method getFile = JavaPlugin.class.getDeclaredMethod("getFile");
            getFile.setAccessible(true);
            return (File) getFile.invoke(plugin);
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] tryStream(InputStream in, List<String> tried, String label) {
        tried.add(label);
        if (in == null) {
            return null;
        }
        try (InputStream stream = in) {
            return stream.readAllBytes();
        } catch (Exception e) {
            return null;
        }
    }
}