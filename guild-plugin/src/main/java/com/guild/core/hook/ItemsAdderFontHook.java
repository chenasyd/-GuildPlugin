package com.guild.core.hook;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.logging.Logger;

/**
 * Reflection bridge to ItemsAdder {@code FontImageWrapper} (soft dependency).
 */
public final class ItemsAdderFontHook {

    private final boolean available;
    private final Constructor<?> wrapperConstructor;
    private final Method exists;
    private final Method getString;
    private final Method applyPixelsOffset;
    private ItemsAdderFontHook(boolean available, Constructor<?> wrapperConstructor,
                               Method exists, Method getString, Method applyPixelsOffset) {
        this.available = available;
        this.wrapperConstructor = wrapperConstructor;
        this.exists = exists;
        this.getString = getString;
        this.applyPixelsOffset = applyPixelsOffset;
    }

    public static ItemsAdderFontHook detect(Logger logger) {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("ItemsAdder");
        if (plugin == null || !plugin.isEnabled()) {
            return new ItemsAdderFontHook(false, null, null, null, null);
        }
        try {
            Class<?> clazz = Class.forName("dev.lone.itemsadder.api.FontImages.FontImageWrapper");
            Constructor<?> ctor = clazz.getConstructor(String.class);
            Method existsMethod = clazz.getMethod("exists");
            Method getStringMethod = clazz.getMethod("getString");
            Method applyOffset = clazz.getMethod("applyPixelsOffset", int.class);
            logger.info("[ItemsAdder] Font image hook active (ItemsAdder v"
                    + plugin.getDescription().getVersion() + ")");
            return new ItemsAdderFontHook(true, ctor, existsMethod, getStringMethod, applyOffset);
        } catch (ReflectiveOperationException e) {
            logger.warning("[ItemsAdder] Plugin present but FontImageWrapper API unavailable: " + e.getMessage());
            return new ItemsAdderFontHook(false, null, null, null, null);
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * @return legacy section title string, or null if font image missing / error
     */
    public String buildTitle(Player player, String namespacedFontImageId, int offsetPixels) {
        if (!available) {
            return null;
        }
        try {
            Object wrapper = wrapperConstructor.newInstance(namespacedFontImageId);
            if (!(Boolean) exists.invoke(wrapper)) {
                return null;
            }
            String segment;
            if (offsetPixels != 0) {
                segment = (String) applyPixelsOffset.invoke(wrapper, offsetPixels);
            } else {
                segment = (String) getString.invoke(wrapper);
            }
            if (segment == null || segment.isEmpty()) {
                return null;
            }
            return segment;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    public boolean fontImageExists(String namespacedFontImageId) {
        if (!available) {
            return false;
        }
        try {
            Object wrapper = wrapperConstructor.newInstance(namespacedFontImageId);
            return (Boolean) exists.invoke(wrapper);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}