package com.guild.geyser.bridge;

import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * 在 Geyser 会话同一 ClassLoader 内反序列化 Cumulus 并调用 {@code GeyserSession.sendForm}。
 * <p>
 * Cumulus 类名运行时拼接，避免 maven-shade 重定位污染常量池；Paper 上对 Geyser 的
 * {@code PluginClassLoader} 使用 {@code checkGlobal=false}，防止拉到 Guild shade 的 Cumulus。
 */
public final class GeyserFormBridge {

    private GeyserFormBridge() {}

    public static boolean send(Object connection, String json, int formTypeOrdinal,
                               Consumer<String> onResponse) throws Exception {
        Class<?> sessionClass = connection.getClass();
        if (!sessionClass.getName().equals(geyserSessionBinaryName())) {
            return false;
        }
        ClassLoader geyserLoader = sessionClass.getClassLoader();

        Class<?> formTypeClass = loadGeyserLocal(geyserLoader, cumulusBinaryName("form.util.FormType"));
        Method fromOrdinal = formTypeClass.getMethod("fromOrdinal", int.class);
        Object formType = fromOrdinal.invoke(null, formTypeOrdinal);
        if (formType == null) {
            return false;
        }

        Class<?> biConsumerClass = Class.forName("java.util.function.BiConsumer");
        Object responseHandler = java.lang.reflect.Proxy.newProxyInstance(
                geyserLoader,
                new Class<?>[] {biConsumerClass},
                (proxy, method, args) -> {
                    if ("accept".equals(method.getName()) && args != null && args.length == 2) {
                        onResponse.accept(String.valueOf(args[1]));
                    }
                    return null;
                });

        Class<?> formsClass = loadGeyserLocal(geyserLoader, cumulusBinaryName("Forms"));
        Method fromJson = formsClass.getMethod("fromJson", String.class, formTypeClass, biConsumerClass);
        Object form = fromJson.invoke(null, json, formType, responseHandler);

        for (Method candidate : sessionClass.getMethods()) {
            if (!"sendForm".equals(candidate.getName()) || candidate.getParameterCount() != 1) {
                continue;
            }
            Class<?> param = candidate.getParameterTypes()[0];
            if (!param.isInstance(form)) {
                continue;
            }
            Object result = candidate.invoke(connection, form);
            return result instanceof Boolean b && b;
        }
        return false;
    }

    /** 拆散常量，避免 shade 把 org.geysermc.cumulus 替换成 com.guild.libs.cumulus */
    private static String cumulusBinaryName(String suffix) {
        StringBuilder sb = new StringBuilder(48);
        sb.append('o').append("rg.geysermc.");
        sb.append('c').append("umulus.");
        sb.append(suffix);
        return sb.toString();
    }

    private static String geyserSessionBinaryName() {
        StringBuilder sb = new StringBuilder(48);
        sb.append('o').append("rg.geysermc.geyser.session.GeyserSession");
        return sb.toString();
    }

    /**
     * 仅用于 {@code org.geysermc.cumulus.*}；JDK / Bukkit 类请用 {@link Class#forName(String)}。
     */
    private static Class<?> loadGeyserLocal(ClassLoader geyserLoader, String binaryName) throws Exception {
        if (!binaryName.startsWith(cumulusPrefix())) {
            return Class.forName(binaryName, true, geyserLoader);
        }
        try {
            Method load = geyserLoader.getClass().getMethod(
                    "loadClass", String.class, boolean.class, boolean.class, boolean.class);
            return (Class<?>) load.invoke(geyserLoader, binaryName, true, false, true);
        } catch (NoSuchMethodException | IllegalAccessException ignored) {
            return Class.forName(binaryName, true, geyserLoader);
        }
    }

    private static String cumulusPrefix() {
        StringBuilder sb = new StringBuilder(20);
        sb.append('o').append("rg.geysermc.");
        sb.append('c').append("umulus.");
        return sb.toString();
    }
}