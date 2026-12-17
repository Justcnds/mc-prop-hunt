package com.prophunt.shell;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public class PropHuntModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            HotEngine eng = PropHuntBridge.getEngine();
            return eng != null ? eng.createConfigScreen(parent) : null;
        };
    }
}
