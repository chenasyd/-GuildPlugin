package com.guild.core.gui.image;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuiImageProviderTest {

    @Test
    void parseProviderAliases() {
        assertEquals(GuiImageProvider.AUTO, GuiImageProvider.parse(null));
        assertEquals(GuiImageProvider.AUTO, GuiImageProvider.parse("auto"));
        assertEquals(GuiImageProvider.IMAGO, GuiImageProvider.parse("imagocore"));
        assertEquals(GuiImageProvider.ITEMSADDER, GuiImageProvider.parse("ia"));
        assertEquals(GuiImageProvider.OFF, GuiImageProvider.parse("vanilla"));
    }
}