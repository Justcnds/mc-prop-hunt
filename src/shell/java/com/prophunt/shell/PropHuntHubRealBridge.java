package com.prophunt.shell;

import com.cnhub.api.CnHubApi;
import net.minecraft.class_1799;
import net.minecraft.class_310;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Supplier;

final class PropHuntHubRealBridge {
    private PropHuntHubRealBridge() {}

    static boolean isEnabled(String modId) { return CnHubApi.isEnabled(modId); }

    static void setEnabled(String modId, boolean enabled, MinecraftServer server, boolean broadcast) {
        CnHubApi.setEnabled(modId, enabled, server, broadcast);
    }

    static void resetWorldCleanup(MinecraftServer server, boolean force) {
        CnHubApi.resetWorldCleanup(server, force);
    }

    static void registerMain(Supplier<List<class_1799>> items) {
        CnHubApi.registerCreativeItems(PropHuntBridge.MOD_ID, "互动躲猫猫", 20, items);
        CnHubApi.registerMod(new CnHubApi.ModDescriptor(
                PropHuntBridge.MOD_ID,
                "互动躲猫猫",
                "建筑/方块伪装 · 灵魂出窍视角 · 捉迷藏对局",
                CnHubApi.ModCategory.GAMEPLAY,
                20,
                true,
                (enabled, server) -> {
                    if (!enabled) {
                        HotEngine e = PropHuntBridge.getEngine();
                        if (e != null) e.forceCleanupOnDisable(server);
                        CnHubApi.resetWorldCleanup(server, true);
                    }
                }
        ));
    }

    static void registerClient() {
        CnHubApi.bindClientKey(PropHuntBridge.MOD_ID, "躲猫猫总菜单", GLFW.GLFW_KEY_M, null);
        CnHubApi.bindClientKey(PropHuntBridge.MOD_ID, "变身/确认伪装", GLFW.GLFW_KEY_G, () -> PropHuntBridge.KEY_CONFIRM_MORPH);
        CnHubApi.bindClientKey(PropHuntBridge.MOD_ID, "锁定位置", GLFW.GLFW_KEY_H, () -> PropHuntBridge.KEY_TOGGLE_LOCK);
        CnHubApi.bindClientKey(PropHuntBridge.MOD_ID, "灵魂出窍", GLFW.GLFW_KEY_V, () -> PropHuntBridge.KEY_TOGGLE_GHOST);
        CnHubApi.bindClientKey(PropHuntBridge.MOD_ID, "解除伪装", GLFW.GLFW_KEY_R, () -> PropHuntBridge.KEY_UNMORPH);
        CnHubApi.bindClientKey(PropHuntBridge.MOD_ID, "切换预设", GLFW.GLFW_KEY_P, () -> PropHuntBridge.KEY_CYCLE_PRESET);
        CnHubApi.setClientMenuOpener(PropHuntBridge.MOD_ID, () -> {
            class_310 mc = class_310.method_1551();
            HotEngine eng = PropHuntBridge.getEngine();
            if (mc != null && eng != null) {
                mc.method_1507(eng.createConfigScreen(mc.field_1755));
            }
        });
    }
}
