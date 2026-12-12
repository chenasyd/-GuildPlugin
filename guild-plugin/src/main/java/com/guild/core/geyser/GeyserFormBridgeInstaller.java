package com.guild.core.geyser;

import com.guild.GuildPlugin;
import org.bukkit.plugin.Plugin;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 加载 {@code GeyserFormBridge}：以 Geyser 插件 ClassLoader 为父类、临时 JAR 为 URL 的子 ClassLoader。
 * <p>
 * Java 17+ 无法反射 {@code ClassLoader.defineClass}；子加载器内的桥接类解析 Cumulus / {@code GeyserSession} 时走父加载器，
 * 因此 {@code Form} 与 {@code sendForm} 参数类型一致。
 */
final class GeyserFormBridgeInstaller {

    private static final String BRIDGE_RESOURCE = "/geyser-bridge/com/guild/geyser/bridge/GeyserFormBridge.class";
    private static final String BRIDGE_BINARY_NAME = "com.guild.geyser.bridge.GeyserFormBridge";
    private static final String BRIDGE_CLASS_ENTRY = "com/guild/geyser/bridge/GeyserFormBridge.class";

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
        String relative = "geyser-bridge/com/guild/geyser/bridge/GeyserFormBridge.class";
        InputStream in = openResource(relative);
        if (in == null) {
            in = openResource(BRIDGE_RESOURCE.startsWith("/") ? BRIDGE_RESOURCE.substring(1) : BRIDGE_RESOURCE);
        }
        if (in != null) {
            try (InputStream stream = in) {
                return stream.readAllBytes();
            }
        }
        return GeyserFormBridgeBytecode.decode();
    }

    private static InputStream openResource(String path) {
        InputStream in = GeyserFormBridgeInstaller.class.getClassLoader().getResourceAsStream(path);
        if (in != null) {
            return in;
        }
        in = GeyserFormBridgeInstaller.class.getResourceAsStream("/" + path);
        if (in != null) {
            return in;
        }
        in = GuildPlugin.class.getResourceAsStream("/" + path);
        if (in != null) {
            return in;
        }
        return GuildPlugin.class.getClassLoader().getResourceAsStream(path);
    }
}