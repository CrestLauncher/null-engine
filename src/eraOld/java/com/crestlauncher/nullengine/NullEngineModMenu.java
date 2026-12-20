package com.crestlauncher.nullengine;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Old-era stub (&lt;= 1.19.x): the in-game config screen needs the
 * pre-GuiGraphics UI API, so on these versions config is edited via
 * {@code config/nullengine.json} only (no ModMenu config button).
 * shortcut: upgrade path is porting NullEngineConfigScreen to the
 * PoseStack-based Screen API for 1.16-1.19.
 */
public class NullEngineModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return screen -> null;
    }
}
