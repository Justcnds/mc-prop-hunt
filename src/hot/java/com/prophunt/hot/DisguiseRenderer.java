package com.prophunt.hot;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.class_1921;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2464;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_4608;
import net.minecraft.class_742;
import net.minecraft.class_761;
import net.minecraft.class_776;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.Map;

/**
 * Client-side rendering for selection previews, multi-block disguises (with vanilla hurt red flash),
 * water/fluid blocks inside disguises, and status HUD.
 */
public final class DisguiseRenderer {
    private static final class_2960 WHITE_TEX = new class_2960("minecraft", "textures/misc/white.png");

    private DisguiseRenderer() {}

    public static boolean renderPlayerDisguise(
            class_742 player,
            DisguiseInstance disguise,
            float yaw,
            float tickDelta,
            class_4587 matrices,
            class_4597 consumers,
            int light,
            boolean followYaw
    ) {
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1687 == null) return false;

        boolean hurt = player.field_6235 > 0 || player.field_6213 > 0; // hurtTime > 0 || deathTime > 0
        int overlay = class_4608.method_23624(0.0f, hurt);

        double px = lerp(tickDelta, player.field_6014, player.method_23317());
        double py = lerp(tickDelta, player.field_6036, player.method_23318());
        double pz = lerp(tickDelta, player.field_5969, player.method_23321());
        // PlayerEntityRenderer already translated matrices to (lerpedPlayerPos - cameraPos).
        // If locked at a world integer block grid, compensate offset between player lerped pos and lockedOrigin!
        matrices.method_22903();
        if (disguise.locked) {
            class_243 anchor = disguise.getEffectiveAnchorPos(new class_243(px, py, pz));
            matrices.method_22904(anchor.field_1352 - px, anchor.field_1351 - py, anchor.field_1350 - pz);
        }

        float effectiveYaw = lerpAngle(tickDelta, player.field_6259, player.field_6241); // headYaw smooth follow
        disguise.followYaw = followYaw;
        float deltaYaw = disguise.getEffectiveDeltaYaw(effectiveYaw);
        if (Math.abs(deltaYaw) > 0.001f) {
            matrices.method_22907(new Quaternionf().rotateY((float) Math.toRadians(-deltaYaw)));
        }

        // Subtle vanilla hurt tilt/shake when struck
        if (hurt && player.field_6235 > 0) {
            float progress = (player.field_6235 - tickDelta) / 10.0f;
            float tilt = (float) Math.sin(Math.max(0.0f, progress) * Math.PI) * 4.5f;
            matrices.method_22907(new Quaternionf().rotateZ((float) Math.toRadians(tilt)));
        }

        class_776 blockRenderer = client.method_1541();
        class_2338.class_2339 lightPos = new class_2338.class_2339();
        class_243 baseWorld = disguise.getEffectiveAnchorPos(new class_243(px, py, pz));

        for (Map.Entry<Long, class_2680> e : disguise.liveStates.entrySet()) {
            class_2680 state = e.getValue();
            if (state.method_26215() && state.method_26227().method_15769()) continue;

            int dx = DisguiseBlueprint.unpackX(e.getKey());
            int dy = DisguiseBlueprint.unpackY(e.getKey());
            int dz = DisguiseBlueprint.unpackZ(e.getKey());

            matrices.method_22903();
            matrices.method_22904(dx - 0.5, dy, dz - 0.5);

            lightPos.method_10103(
                    (int) Math.floor(baseWorld.field_1352 + dx),
                    (int) Math.floor(baseWorld.field_1351 + dy),
                    (int) Math.floor(baseWorld.field_1350 + dz)
            );
            int blockLight = class_761.method_23794(client.field_1687, lightPos);
            int finalLight = Math.max(light, blockLight);

            if (state.method_26217() != class_2464.field_11455) { // != INVISIBLE
                blockRenderer.method_3353(state, matrices, consumers, finalLight, overlay);
            }

            // Render fluid volume (e.g. water tank / waterlogged block)
            if (!state.method_26227().method_15769()) {
                renderWaterCube(matrices, consumers, finalLight, overlay, hurt);
            }

            matrices.method_22909();
        }

        matrices.method_22909();
        return true;
    }

    private static void renderWaterCube(class_4587 matrices, class_4597 consumers, int light, int overlay, boolean hurt) {
        class_4588 vc = consumers.getBuffer(class_1921.method_23588(WHITE_TEX));
        Matrix4f mat = matrices.method_23760().method_23761();
        float r = hurt ? 0.9f : 0.2f;
        float g = hurt ? 0.25f : 0.55f;
        float b = hurt ? 0.25f : 0.95f;
        float a = 0.55f;

        float x0 = 0.02f, y0 = 0.02f, z0 = 0.02f;
        float x1 = 0.98f, y1 = 0.88f, z1 = 0.98f;

        // Top (+Y)
        quad(vc, mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, r, g, b, a, light, overlay);
        // Bottom (-Y)
        quad(vc, mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, r, g, b, a, light, overlay);
        // North (-Z)
        quad(vc, mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, r, g, b, a, light, overlay);
        // South (+Z)
        quad(vc, mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, r, g, b, a, light, overlay);
        // West (-X)
        quad(vc, mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, r, g, b, a, light, overlay);
        // East (+X)
        quad(vc, mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, r, g, b, a, light, overlay);
    }

    private static void quad(
            class_4588 vc, Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            float r, float g, float b, float a,
            int light, int overlay
    ) {
        vc.method_22918(mat, x0, y0, z0).method_22915(r, g, b, a).method_22913(0f, 0f).method_22922(overlay).method_22916(light).method_22914(nx, ny, nz).method_1344();
        vc.method_22918(mat, x1, y1, z1).method_22915(r, g, b, a).method_22913(1f, 0f).method_22922(overlay).method_22916(light).method_22914(nx, ny, nz).method_1344();
        vc.method_22918(mat, x2, y2, z2).method_22915(r, g, b, a).method_22913(1f, 1f).method_22922(overlay).method_22916(light).method_22914(nx, ny, nz).method_1344();
        vc.method_22918(mat, x3, y3, z3).method_22915(r, g, b, a).method_22913(0f, 1f).method_22922(overlay).method_22916(light).method_22914(nx, ny, nz).method_1344();
    }

    public static void renderSelectionBox(
            WorldRenderContext ctx,
            class_2338 pos1,
            class_2338 pos2,
            DisguiseInstance targetedDisguise,
            DisguiseInstance.RaycastHit targetedHit
    ) {
        class_4587 matrices = ctx.matrixStack();
        class_4597 consumers = ctx.consumers();
        if (matrices == null || consumers == null) return;

        class_243 cam = ctx.camera().method_19326();
        class_4588 lines = consumers.getBuffer(class_1921.method_23594());

        matrices.method_22903();
        matrices.method_22904(-cam.field_1352, -cam.field_1351, -cam.field_1350);

        if (pos1 != null) {
            class_761.method_22980(matrices, lines,
                    pos1.method_10263(), pos1.method_10264(), pos1.method_10260(),
                    pos1.method_10263() + 1, pos1.method_10264() + 1, pos1.method_10260() + 1,
                    0.2f, 0.9f, 1.0f, 0.9f);
        }
        if (pos2 != null) {
            class_761.method_22980(matrices, lines,
                    pos2.method_10263(), pos2.method_10264(), pos2.method_10260(),
                    pos2.method_10263() + 1, pos2.method_10264() + 1, pos2.method_10260() + 1,
                    1.0f, 0.7f, 0.2f, 0.9f);
        }
        if (pos1 != null && pos2 != null) {
            int minX = Math.min(pos1.method_10263(), pos2.method_10263());
            int minY = Math.min(pos1.method_10264(), pos2.method_10264());
            int minZ = Math.min(pos1.method_10260(), pos2.method_10260());
            int maxX = Math.max(pos1.method_10263(), pos2.method_10263()) + 1;
            int maxY = Math.max(pos1.method_10264(), pos2.method_10264()) + 1;
            int maxZ = Math.max(pos1.method_10260(), pos2.method_10260()) + 1;
            class_761.method_22980(matrices, lines,
                    minX - 0.004, minY - 0.004, minZ - 0.004,
                    maxX + 0.004, maxY + 0.004, maxZ + 0.004,
                    0.3f, 1.0f, 0.45f, 0.95f);
        }

        // Subtle vanilla-like block outline when crosshair aims at a disguised block
        if (targetedDisguise != null && targetedHit != null) {
            class_310 client = class_310.method_1551();
            if (client != null && client.field_1687 != null) {
                var owner = client.field_1687.method_18470(targetedDisguise.playerId);
                if (owner != null && targetedDisguise.locked && targetedDisguise.lockedGridSnap) {
                    class_2338 wp = targetedDisguise.relToLockedWorldPos(targetedHit.dx, targetedHit.dy, targetedHit.dz);
                    class_761.method_22980(matrices, lines,
                            wp.method_10263() - 0.002, wp.method_10264() - 0.002, wp.method_10260() - 0.002,
                            wp.method_10263() + 1.002, wp.method_10264() + 1.002, wp.method_10260() + 1.002,
                            0f, 0f, 0f, 0.4f);
                }
            }
        }

        matrices.method_22909();
    }

    public static String keyName(net.minecraft.class_304 kb, String fallback) {
        if (kb == null) return fallback;
        try {
            String s = kb.method_16007().getString();
            return (s != null && !s.isBlank()) ? s : fallback;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    public static void renderHud(
            class_332 ctx,
            class_2338 pos1,
            class_2338 pos2,
            DisguiseInstance localDisguise,
            boolean ghostActive,
            String matchBanner,
            boolean hideAllPrompts
    ) {
        if (hideAllPrompts) return;
        class_310 client = class_310.method_1551();
        if (client == null || client.field_1772 == null || client.field_1724 == null) return;

        String kConfirm = keyName(com.prophunt.shell.PropHuntBridge.KEY_CONFIRM_MORPH, "G");
        String kGhost = keyName(com.prophunt.shell.PropHuntBridge.KEY_TOGGLE_GHOST, "V");
        String kPreset = keyName(com.prophunt.shell.PropHuntBridge.KEY_CYCLE_PRESET, "P");
        String kUnmorph = keyName(com.prophunt.shell.PropHuntBridge.KEY_UNMORPH, "R");

        int y = 8;
        if (matchBanner != null && !matchBanner.isEmpty()) {
            ctx.method_51433(client.field_1772, matchBanner, 8, y, 0xFFFFD54F, true);
            y += 12;
        }

        if (localDisguise != null) {
            String mode = ghostActive ? "§d灵魂出窍中 (本体原地冻结)" : "§a自由移动(锁定第三视角)";
            ctx.method_51433(client.field_1772, "§f伪装: §e" + localDisguise.blueprint.displayName + " §7| " + mode, 8, y, 0xFFFFFF, true);
            y += 11;
            String kSneak = keyName(client.field_1690 != null ? client.field_1690.field_1832 : null, "Shift");
            ctx.method_51433(client.field_1772, "§7[" + kConfirm + "]还原  [" + kGhost + "]灵魂出窍  [" + kPreset + "]预设  [M]菜单  [" + kSneak + "+滚轮]F5视距", 8, y, 0xCCCCCC, true);
            y += 12;
        }

        boolean holdingWand = client.field_1724.method_6047().method_7909() == com.prophunt.shell.PropHuntBridge.SELECTION_WAND;
        if (holdingWand || pos1 != null || pos2 != null) {
            String sizeInfo;
            if (pos1 != null && pos2 != null) {
                int sx = Math.abs(pos1.method_10263() - pos2.method_10263()) + 1;
                int sy = Math.abs(pos1.method_10264() - pos2.method_10264()) + 1;
                int sz = Math.abs(pos1.method_10260() - pos2.method_10260()) + 1;
                sizeInfo = "§a" + sx + "x" + sy + "x" + sz;
            } else if (pos1 != null) {
                sizeInfo = "§b已设起点(右键扩大)";
            } else {
                sizeInfo = "§7左键起点/右键扩大";
            }
            ctx.method_51433(client.field_1772, "§3选区: " + sizeInfo + " §7| [" + kConfirm + "]变身 [M]总菜单", 8, y, 0xFFFFFF, true);
        }
    }

    private static double lerp(float delta, double prev, double cur) {
        return prev + (cur - prev) * delta;
    }

    private static float lerpAngle(float delta, float prev, float cur) {
        float diff = cur - prev;
        while (diff < -180.0f) diff += 360.0f;
        while (diff >= 180.0f) diff -= 360.0f;
        return prev + diff * delta;
    }
}
