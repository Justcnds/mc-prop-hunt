package com.prophunt.hot;

import net.minecraft.class_1297;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_3675;
import net.minecraft.class_4184;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWScrollCallback;

import java.lang.reflect.Method;

/**
 * Scheme 1 + Scheme 4 combo:
 * Automatically pulls out the 3rd-person (F5) camera based on the disguised building's size,
 * and allows real-time smooth zooming via Alt + Mouse Wheel or [=]/[-] keys.
 */
public final class ThirdPersonZoomController {
    private static Method CAMERA_SET_POS = null;
    private static Method CAMERA_MOVE_BY = null;
    private static Method CAMERA_CLIP_TO_SPACE = null;
    private static boolean CAMERA_METHODS_INIT = false;

    private long hookedWindow = 0L;
    private GLFWScrollCallback prevScrollCallback = null;
    private GLFWScrollCallback customScrollCallback = null;

    private boolean plusWasDown = false;
    private boolean minusWasDown = false;
    private boolean zeroWasDown = false;

    private volatile DisguiseInstance activeLocalDisguise = null;
    private volatile boolean activeGhostMode = false;

    public void installScrollHook() {
        class_310 client = class_310.method_1551();
        if (client == null || client.method_22683() == null) return;
        long win = client.method_22683().method_4490();
        if (win == 0L || win == hookedWindow) return;

        customScrollCallback = GLFWScrollCallback.create((window, xoffset, yoffset) -> {
            if (shouldCaptureWheel(client)) {
                adjustZoom(-yoffset * 1.25);
                return;
            }
            if (prevScrollCallback != null) {
                prevScrollCallback.invoke(window, xoffset, yoffset);
            }
        });
        prevScrollCallback = GLFW.glfwSetScrollCallback(win, customScrollCallback);
        hookedWindow = win;
    }

    public void uninstallScrollHook() {
        if (hookedWindow != 0L) {
            try {
                GLFW.glfwSetScrollCallback(hookedWindow, prevScrollCallback);
            } catch (Throwable ignored) {}
            if (customScrollCallback != null) {
                try {
                    customScrollCallback.close();
                } catch (Throwable ignored) {}
            }
        }
        hookedWindow = 0L;
        prevScrollCallback = null;
        customScrollCallback = null;
    }

    private boolean shouldCaptureWheel(class_310 client) {
        if (client == null || client.field_1755 != null || client.field_1690 == null) return false;
        if (activeLocalDisguise == null || activeGhostMode) return false;
        if (client.field_1690.method_31044().method_31034()) return false; // only in 3rd-person (F5)
        return client.field_1690.field_1832.method_1434(); // sneakKey.isPressed()
    }

    private PropHuntConfig config;

    public void tick(class_310 client, DisguiseInstance localDisguise, boolean ghostActive, PropHuntConfig cfg) {
        this.activeLocalDisguise = localDisguise;
        this.activeGhostMode = ghostActive;
        this.config = cfg;
        if (hookedWindow == 0L) {
            installScrollHook();
        }
        if (client == null || client.field_1755 != null || client.field_1690 == null) return;
        if (localDisguise == null || ghostActive) return;
        if (client.field_1690.method_31044().method_31034()) return; // only in F5

        long win = client.method_22683().method_4490();
        boolean plusDown = class_3675.method_15987(win, GLFW.GLFW_KEY_EQUAL) || class_3675.method_15987(win, GLFW.GLFW_KEY_KP_ADD);
        boolean minusDown = class_3675.method_15987(win, GLFW.GLFW_KEY_MINUS) || class_3675.method_15987(win, GLFW.GLFW_KEY_KP_SUBTRACT);
        boolean zeroDown = class_3675.method_15987(win, GLFW.GLFW_KEY_0) || class_3675.method_15987(win, GLFW.GLFW_KEY_KP_0);

        if (plusDown && !plusWasDown) adjustZoom(-1.5);
        if (minusDown && !minusWasDown) adjustZoom(1.5);
        if (zeroDown && !zeroWasDown && cfg != null) {
            cfg.thirdPersonZoomOffset = 0.0;
            cfg.save();
        }
        plusWasDown = plusDown;
        minusWasDown = minusDown;
        zeroWasDown = zeroDown;
    }

    public void adjustZoom(double delta) {
        if (config == null) return;
        double base = computeAutoDistance(activeLocalDisguise);
        double target = clamp(base + config.thirdPersonZoomOffset + delta, 2.0, 48.0);
        config.thirdPersonZoomOffset = target - base;
        config.save();
    }

    public static double computeAutoDistance(DisguiseInstance disguise) {
        if (disguise == null) return 4.0;
        DisguiseBlueprint bp = disguise.blueprint;
        double diag = Math.sqrt((double) bp.sizeX * bp.sizeX + (double) bp.sizeY * bp.sizeY + (double) bp.sizeZ * bp.sizeZ);
        return clamp(Math.max(4.0, diag * 0.85 + 2.0), 4.0, 40.0);
    }

    public double getEffectiveDistance(DisguiseInstance disguise, PropHuntConfig cfg) {
        double base = (cfg == null || cfg.autoThirdPersonZoom) ? computeAutoDistance(disguise) : 4.0;
        double offset = cfg != null ? cfg.thirdPersonZoomOffset : 0.0;
        return clamp(base + offset, 2.0, 48.0);
    }

    public void onCameraUpdate(
            class_4184 camera,
            class_1297 focusedEntity,
            boolean thirdPerson,
            float tickDelta,
            DisguiseInstance localDisguise,
            PropHuntConfig cfg
    ) {
        if (!thirdPerson || localDisguise == null || focusedEntity == null) return;
        double desiredDist = getEffectiveDistance(localDisguise, cfg);
        // If essentially vanilla 4.0 and small prop, still center vertically on prop for better framing
        DisguiseBlueprint bp = localDisguise.blueprint;
        if (bp.sizeX <= 1 && bp.sizeY <= 2 && bp.sizeZ <= 1 && Math.abs(desiredDist - 4.0) < 0.05) {
            return;
        }

        ensureCameraMethods();
        if (CAMERA_SET_POS == null || CAMERA_MOVE_BY == null || CAMERA_CLIP_TO_SPACE == null) return;

        try {
            double px = focusedEntity.field_6014 + (focusedEntity.method_23317() - focusedEntity.field_6014) * tickDelta;
            double py = focusedEntity.field_6036 + (focusedEntity.method_23318() - focusedEntity.field_6036) * tickDelta;
            double pz = focusedEntity.field_5969 + (focusedEntity.method_23321() - focusedEntity.field_5969) * tickDelta;
            class_243 anchor = localDisguise.getEffectiveAnchorPos(new class_243(px, py, pz));

            double pivotY = anchor.field_1351 + Math.max(1.2, bp.sizeY * 0.5);
            CAMERA_SET_POS.invoke(camera, anchor.field_1352, pivotY, anchor.field_1350);

            double dist = desiredDist;
            if (cfg == null || !cfg.thirdPersonIgnoreWalls) {
                dist = (double) CAMERA_CLIP_TO_SPACE.invoke(camera, desiredDist);
            }
            CAMERA_MOVE_BY.invoke(camera, -dist, 0.0, 0.0);
        } catch (Throwable ignored) {}
    }

    private static void ensureCameraMethods() {
        if (CAMERA_METHODS_INIT) return;
        CAMERA_METHODS_INIT = true;
        try {
            CAMERA_SET_POS = class_4184.class.getDeclaredMethod("method_19327", double.class, double.class, double.class);
            CAMERA_SET_POS.setAccessible(true);
            CAMERA_MOVE_BY = class_4184.class.getDeclaredMethod("method_19324", double.class, double.class, double.class);
            CAMERA_MOVE_BY.setAccessible(true);
            CAMERA_CLIP_TO_SPACE = class_4184.class.getDeclaredMethod("method_19318", double.class);
            CAMERA_CLIP_TO_SPACE.setAccessible(true);
        } catch (Throwable t) {
            t.printStackTrace(System.err);
        }
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
