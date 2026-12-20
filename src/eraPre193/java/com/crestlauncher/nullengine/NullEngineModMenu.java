package com.crestlauncher.nullengine;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Pre-1.20 ModMenu stub: config is edited via {@code config/nullengine.json}
 * on 1.17.x - 1.19.2.
 */
public class NullEngineModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return screen -> null;
    }
}
