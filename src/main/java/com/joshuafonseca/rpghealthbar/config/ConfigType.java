package com.joshuafonseca.rpghealthbar.config;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Which screen the mod's Config button opens. */
public enum ConfigType {
    /** The HUD Editor, with the options in a window over it. */
    NEW,
    /** A screen of options, with the HUD Editor and Item Name as pages of their own. */
    LEGACY;

    public Component displayName() {
        return Component.translatable("rpghealthbar.config.configType." + name().toLowerCase(Locale.ROOT));
    }
}
