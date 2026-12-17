package com.prophunt.hot;

import com.prophunt.shell.PropHuntHubCompat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.class_2540;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_4185;
import net.minecraft.class_437;

/**
 * Total Control Menu for Interactive Prop Hunt (opened via M key or /ph menu).
 * Provides clickable buttons for all shortcuts and toggles (including Hide All Prompts & Auto-Hide Wand).
 */
public class PropHuntMenuScreen extends class_437 {
    private final HotEngineImpl engine;

    public PropHuntMenuScreen(HotEngineImpl engine) {
        super(class_2561.method_43470("方块躲猫猫 - 总控制台"));
        this.engine = engine;
    }

    @Override
    protected void method_25426() {
        int cx = this.field_22789 / 2;
        int top = Math.max(36, this.field_22790 / 2 - 96);
        int colW = 166;
        int leftX = cx - colW - 8;
        int rightX = cx + 8;
        int rowH = 24;

        String kConfirm = DisguiseRenderer.keyName(com.prophunt.shell.PropHuntBridge.KEY_CONFIRM_MORPH, "G");
        String kGhost = DisguiseRenderer.keyName(com.prophunt.shell.PropHuntBridge.KEY_TOGGLE_GHOST, "V");
        String kPreset = DisguiseRenderer.keyName(com.prophunt.shell.PropHuntBridge.KEY_CYCLE_PRESET, "P");
        String kUnmorph = DisguiseRenderer.keyName(com.prophunt.shell.PropHuntBridge.KEY_UNMORPH, "R");

        // Left column: Gameplay Actions & Hotkey Reference
        addBtn(leftX, top, colW, "变身选区 / 还原人形 [" + kConfirm + "]", () -> {
            engine.triggerActionFromUi("toggle_morph");
            this.method_25419();
        });
        addBtn(leftX, top + rowH, colW, "灵魂出窍模式 [" + kGhost + "]", () -> {
            engine.triggerActionFromUi("toggle_ghost");
            this.method_25419();
        });
        addBtn(leftX, top + rowH * 2, colW, "切换伪装预设 [" + kPreset + "]", () -> engine.triggerActionFromUi("cycle_preset"));
        addBtn(leftX, top + rowH * 3, colW, "还原人形 (复原建筑) [" + kUnmorph + "]", () -> {
            engine.triggerActionFromUi("unmorph");
            this.method_25419();
        });
        addBtn(leftX, top + rowH * 4, colW, "获取选区魔杖 (/ph wand)", () -> {
            engine.triggerActionFromUi("give_wand");
            this.method_25419();
        });
        // F5 Zoom adjustment buttons in left column row 5 & 6
        addBtn(leftX, top + rowH * 5, 52, "F5拉近", () -> {
            engine.getThirdPersonZoom().adjustZoom(-2.0);
            rebuildWidgets();
        });
        addBtn(leftX + 57, top + rowH * 5, 52, "重置视距", () -> {
            engine.getConfig().thirdPersonZoomOffset = 0.0;
            engine.getConfig().save();
            rebuildWidgets();
        });
        addBtn(leftX + 114, top + rowH * 5, 52, "F5拉远", () -> {
            engine.getThirdPersonZoom().adjustZoom(2.0);
            rebuildWidgets();
        });
        addBtn(leftX, top + rowH * 6, colW, toggleText("F5镜头穿墙防顶脸", engine.getConfig().thirdPersonIgnoreWalls), () -> {
            PropHuntConfig cfg = engine.getConfig();
            cfg.thirdPersonIgnoreWalls = !cfg.thirdPersonIgnoreWalls;
            engine.syncRuleFromUi("thirdPersonIgnoreWalls", String.valueOf(cfg.thirdPersonIgnoreWalls));
            rebuildWidgets();
        });

        // Right column: Toggles & Recording Settings (no hotkeys required!)
        PropHuntConfig cfg = engine.getConfig();
        addBtn(rightX, top, colW, toggleText("隐藏全部提示与HUD", cfg.hideAllPrompts), () -> {
            cfg.hideAllPrompts = !cfg.hideAllPrompts;
            engine.syncRuleFromUi("hideAllPrompts", String.valueOf(cfg.hideAllPrompts));
            rebuildWidgets();
        });
        addBtn(rightX, top + rowH, colW, toggleText("变身后自动收起魔杖", cfg.hideWandWhileDisguised), () -> {
            cfg.hideWandWhileDisguised = !cfg.hideWandWhileDisguised;
            engine.syncRuleFromUi("hideWandWhileDisguised", String.valueOf(cfg.hideWandWhileDisguised));
            rebuildWidgets();
        });
        addBtn(rightX, top + rowH * 2, colW, toggleText("原地接管原建筑", cfg.consumeOriginalBlocks), () -> {
            cfg.consumeOriginalBlocks = !cfg.consumeOriginalBlocks;
            engine.syncRuleFromUi("consumeOriginalBlocks", String.valueOf(cfg.consumeOriginalBlocks));
            rebuildWidgets();
        });
        addBtn(rightX, top + rowH * 3, colW, toggleText("还原时复原原建筑", cfg.restoreOriginalBlocksOnUnmorph), () -> {
            cfg.restoreOriginalBlocksOnUnmorph = !cfg.restoreOriginalBlocksOnUnmorph;
            engine.syncRuleFromUi("restoreOriginalBlocksOnUnmorph", String.valueOf(cfg.restoreOriginalBlocksOnUnmorph));
            rebuildWidgets();
        });
        addBtn(rightX, top + rowH * 4, colW, toggleText("移动时随视角旋转", cfg.followYawWhenUnlocked), () -> {
            cfg.followYawWhenUnlocked = !cfg.followYawWhenUnlocked;
            engine.syncRuleFromUi("followYawWhenUnlocked", String.valueOf(cfg.followYawWhenUnlocked));
            rebuildWidgets();
        });
        addBtn(rightX, top + rowH * 5, colW, toggleText("灵魂出窍自动摆正90°", cfg.snapGridOnGhost), () -> {
            cfg.snapGridOnGhost = !cfg.snapGridOnGhost;
            engine.syncRuleFromUi("snapGridOnGhost", String.valueOf(cfg.snapGridOnGhost));
            rebuildWidgets();
        });
        addBtn(rightX, top + rowH * 6, colW, toggleText("F5按建筑自动拉远", cfg.autoThirdPersonZoom), () -> {
            cfg.autoThirdPersonZoom = !cfg.autoThirdPersonZoom;
            engine.syncRuleFromUi("autoThirdPersonZoom", String.valueOf(cfg.autoThirdPersonZoom));
            rebuildWidgets();
        });
        addBtn(rightX, top + rowH * 7, colW, toggleText("躲猫猫右键快捷工具", cfg.itemToolsEnabled), () -> {
            cfg.itemToolsEnabled = !cfg.itemToolsEnabled;
            engine.syncRuleFromUi("itemToolsEnabled", String.valueOf(cfg.itemToolsEnabled));
            rebuildWidgets();
        });
        boolean hubOn = PropHuntHubCompat.isEnabled("prophunt");
        addBtn(leftX, top + rowH * 8, colW, "模组总开关: " + (hubOn ? "§a已开启" : "§c已关闭"), () -> {
            boolean next = !PropHuntHubCompat.isEnabled("prophunt");
            class_310 mc = class_310.method_1551();
            if (mc != null && mc.method_1562() != null) {
                if (PropHuntHubCompat.isHubLoaded()) {
                    class_2540 buf = PacketByteBufs.create();
                    buf.method_10814("toggle");
                    buf.method_10814("prophunt");
                    buf.writeBoolean(next);
                    class_2960 ch = new class_2960("cnhub", "c2s_action");
                    if (ClientPlayNetworking.canSend(ch)) ClientPlayNetworking.send(ch, buf);
                }
                PropHuntHubCompat.setEnabled("prophunt", next, mc.method_1576(), true);
            } else {
                PropHuntHubCompat.setEnabled("prophunt", next, null, true);
            }
            rebuildWidgets();
        });
        addBtn(rightX, top + rowH * 8, colW, "关闭菜单 (ESC)", this::method_25419);
    }

    private void rebuildWidgets() {
        if (this.field_22787 != null) {
            this.field_22787.method_1507(new PropHuntMenuScreen(engine));
        }
    }

    private static String toggleText(String label, boolean on) {
        return label + ": " + (on ? "§a开" : "§c关");
    }

    private void addBtn(int x, int y, int w, String label, Runnable onPress) {
        this.method_37063(
                class_4185.method_46430(class_2561.method_43470(label), btn -> onPress.run())
                        .method_46434(x, y, w, 20)
                        .method_46431()
        );
    }

    @Override
    public void method_25394(class_332 ctx, int mouseX, int mouseY, float delta) {
        this.method_25420(ctx, mouseX, mouseY, delta);
        super.method_25394(ctx, mouseX, mouseY, delta);

        int cx = this.field_22789 / 2;
        int top = Math.max(36, this.field_22790 / 2 - 96);
        ctx.method_25300(this.field_22793, "§e方块躲猫猫 · 总菜单 §7(按 [M] 键或 /ph menu 打开)", cx, top - 22, 0xFFFFFF);
        ctx.method_25300(this.field_22793, "§b快捷键操作区", cx - 91, top - 11, 0xAADDFF);
        ctx.method_25300(this.field_22793, "§a拍片 / 规则开关区", cx + 91, top - 11, 0xAAFFAA);
    }

    @Override
    public boolean method_25421() {
        return false; // do not pause singleplayer world
    }
}
