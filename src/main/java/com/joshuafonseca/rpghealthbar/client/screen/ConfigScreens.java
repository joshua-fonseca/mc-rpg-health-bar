package com.joshuafonseca.rpghealthbar.client.screen;

import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.ConfigType;
import net.minecraft.client.gui.screens.Screen;

/** What the mod's Config button opens. */
public final class ConfigScreens {
    private ConfigScreens() {
    }

    /** The screen Config type asks for; {@code parent} is the one to go back to. */
    public static Screen create(Screen parent) {
        return ClientConfig.read(ClientConfig.CONFIG_TYPE) == ConfigType.LEGACY ? new RpgConfigScreen(parent) : new ConfigEditorScreen(parent);
    }
}
