package com.guild.core.gui.image;

/**
 * GUI background image backend selection ({@code gui-image.yml} → {@code provider}).
 */
public enum GuiImageProvider {
    AUTO,
    IMAGO,
    ITEMSADDER,
    OFF;

    public static GuiImageProvider parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return AUTO;
        }
        return switch (raw.trim().toLowerCase()) {
            case "imago", "imagocore" -> IMAGO;
            case "itemsadder", "ia" -> ITEMSADDER;
            case "off", "false", "vanilla", "none" -> OFF;
            default -> AUTO;
        };
    }
}