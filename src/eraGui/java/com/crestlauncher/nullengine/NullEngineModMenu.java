package com.crestlauncher.nullengine;

import com.crestlauncher.nullengine.config.NullEngineConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * ModMenu integration: adds a "Config" button on the NULL Engine entry that
 * opens {@link NullEngineConfigScreen}. This class is only touched when
 * ModMenu is installed, so ModMenu stays an optional dependency.
 */
public class NullEngineModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return NullEngineConfigScreen::new;
    }
}