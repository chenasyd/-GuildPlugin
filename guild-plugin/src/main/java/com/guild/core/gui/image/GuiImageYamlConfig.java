package com.guild.core.gui.image;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Loads {@code plugins/GuildPlugin/gui-image.yml} (provider + ItemsAdder bindings).
 */
public final class GuiImageYamlConfig {

    public record ItemsAdderBinding(String fontImageId, int offsetPixels) {
    }

    private final File configFile;
    private final Logger logger;

    private GuiImageProvider provider = GuiImageProvider.AUTO;
    private boolean itemsAdderEnabled = true;
    private final Map<String, ItemsAdderBinding> itemsAdderBindings = new LinkedHashMap<>();

    public GuiImageYamlConfig(File dataFolder, Logger logger) {
        this.configFile = new File(dataFolder, "gui-image.yml");
        this.logger = logger;
    }

    public void load() {
        ensureDefaultFile();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(configFile);

        provider = GuiImageProvider.parse(yaml.getString("provider", "auto"));
        itemsAdderEnabled = yaml.getBoolean("itemsadder.enabled", true);

        itemsAdderBindings.clear();
        ConfigurationSection bindings = yaml.getConfigurationSection("itemsadder.bindings");
        if (bindings != null) {
            for (String guiType : bindings.getKeys(false)) {
                String fontImage = bindings.getString(guiType + ".font-image");
                if (fontImage == null || fontImage.isBlank()) {
                    fontImage = bindings.getString(guiType);
                }
                if (fontImage == null || fontImage.isBlank()) {
                    continue;
                }
                int offset = bindings.getInt(guiType + ".offset-pixels", -16);
                itemsAdderBindings.put(guiType, new ItemsAdderBinding(fontImage.trim(), offset));
            }
        }

        logger.info("[GuiImage] provider=" + provider + ", itemsadder.enabled=" + itemsAdderEnabled
                + ", ia bindings=" + itemsAdderBindings.size());
    }

    public GuiImageProvider getProvider() {
        return provider;
    }

    public boolean isItemsAdderEnabled() {
        return itemsAdderEnabled;
    }

    public Map<String, ItemsAdderBinding> getItemsAdderBindings() {
        return Collections.unmodifiableMap(itemsAdderBindings);
    }

    public ItemsAdderBinding getItemsAdderBinding(String guiType) {
        return itemsAdderBindings.get(guiType);
    }

    private void ensureDefaultFile() {
        if (configFile.exists()) {
            return;
        }
        configFile.getParentFile().mkdirs();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("gui-image.yml")) {
            if (in != null) {
                String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                java.nio.file.Files.writeString(configFile.toPath(), content);
                logger.info("[GuiImage] Created default gui-image.yml");
                return;
            }
        } catch (IOException e) {
            logger.warning("[GuiImage] Could not extract default gui-image.yml: " + e.getMessage());
        }
        writeMinimalDefault();
    }

    private void writeMinimalDefault() {
        try {
            java.nio.file.Files.writeString(configFile.toPath(), """
                    provider: auto
                    itemsadder:
                      enabled: true
                      bindings:
                        MainGuildGUI:
                          font-image: "guildplugin:mainguildgui"
                          offset-pixels: -16
                    """);
        } catch (IOException e) {
            logger.warning("[GuiImage] Could not write minimal gui-image.yml: " + e.getMessage());
        }
    }
}