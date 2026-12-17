package com.prophunt.hot;

import com.prophunt.shell.CameraAccess;
import net.minecraft.class_1297;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_4184;
import net.minecraft.class_5498;
import net.minecraft.class_743;

/**
 * Out-of-body ghost spectator freecam mode:
 * detaches the camera as a free-flying invisible spectator observer while the disguised structure stays locked on the ground.
 */
public final class GhostFreecamController {
    public boolean active = false;
    public class_243 ghostPos = class_243.field_1353;
    public class_243 prevGhostPos = class_243.field_1353;
    private class_243 velocity = class_243.field_1353;
    private class_243 originPos = class_243.field_1353;
    private float savedBodyYaw = 0f;
    private float savedBodyPitch = 0f;
    private class_5498 savedPerspective = null;

    public void enter(class_310 client) {
        if (client == null || client.field_1724 == null) return;
        this.active = true;
        this.originPos = client.field_1724.method_19538();
        this.savedBodyYaw = client.field_1724.method_36454();
        this.savedBodyPitch = client.field_1724.method_36455();
        this.ghostPos = client.field_1724.method_33571();
        this.prevGhostPos = this.ghostPos;
        this.velocity = class_243.field_1353;

        if (client.field_1690 != null) {
            this.savedPerspective = client.field_1690.method_31044();
            // Switch away from FIRST_PERSON so the held stick/hand doesn't float in front of the ghost camera
            if (this.savedPerspective == class_5498.field_26664) {
                client.field_1690.method_31043(class_5498.field_26665);
            }
        }
    }

    public void exit(class_310 client) {
        if (!this.active) return;
        this.active = false;
        this.velocity = class_243.field_1353;
        if (client != null) {
            if (client.field_1690 != null && this.savedPerspective != null) {
                client.field_1690.method_31043(this.savedPerspective);
                this.savedPerspective = null;
            }
            if (client.field_1724 != null) {
                var p = client.field_1724;
                p.method_36456(savedBodyYaw);
                p.field_5982 = savedBodyYaw;   // prevYaw
                p.field_6241 = savedBodyYaw;   // headYaw
                p.field_6259 = savedBodyYaw;   // prevHeadYaw
                p.field_6283 = savedBodyYaw;   // bodyYaw
                p.field_6220 = savedBodyYaw;   // prevBodyYaw
                p.method_36457(savedBodyPitch);
                p.field_6004 = savedBodyPitch; // prevPitch
            }
        }
    }

    public void onKeyboardInputTick(class_743 input, class_310 client, double maxDistance) {
        if (!active || client == null || client.field_1724 == null) return;

        float forward = (input.field_3910 ? 1.0f : 0.0f) - (input.field_3909 ? 1.0f : 0.0f);
        float strafe = (input.field_3908 ? 1.0f : 0.0f) - (input.field_3906 ? 1.0f : 0.0f);
        float up = (input.field_3904 ? 1.0f : 0.0f) - (input.field_3903 ? 1.0f : 0.0f);
        boolean sprint = client.field_1690.field_1867.method_1434();

        // Zero out movement on the real disguised body so it stays put
        input.field_3905 = 0.0f;
        input.field_3907 = 0.0f;
        input.field_3910 = false;
        input.field_3909 = false;
        input.field_3908 = false;
        input.field_3906 = false;
        input.field_3904 = false;
        input.field_3903 = false;

        this.prevGhostPos = this.ghostPos;

        // Ensure perspective stays THIRD_PERSON_BACK (not inverted front view) while ghosting
        if (client.field_1690 != null && client.field_1690.method_31044() != class_5498.field_26665) {
            client.field_1690.method_31043(class_5498.field_26665);
        }

        // Fly in 3D look direction like Spectator mode
        class_243 look = client.field_1724.method_5828(1.0f);
        float yawRad = (float) Math.toRadians(client.field_1724.method_36454());
        double rightX = Math.cos(yawRad); // left vector in MC
        double rightZ = Math.sin(yawRad);

        double dx = look.field_1352 * forward + rightX * strafe;
        double dy = look.field_1351 * forward + up;
        double dz = look.field_1350 * forward + rightZ * strafe;

        double lenSq = dx * dx + dy * dy + dz * dz;
        class_243 targetVel = class_243.field_1353;
        if (lenSq > 1e-6) {
            double speed = sprint ? 0.85 : 0.42;
            double scale = speed / Math.sqrt(lenSq);
            targetVel = new class_243(dx * scale, dy * scale, dz * scale);
        }

        // Smooth spectator damping
        this.velocity = new class_243(
                this.velocity.field_1352 * 0.55 + targetVel.field_1352 * 0.45,
                this.velocity.field_1351 * 0.55 + targetVel.field_1351 * 0.45,
                this.velocity.field_1350 * 0.55 + targetVel.field_1350 * 0.45
        );

        class_243 next = this.ghostPos.method_1019(this.velocity);
        if (maxDistance > 0.0 && next.method_1022(originPos) > maxDistance) {
            class_243 dir = next.method_1020(originPos).method_1029();
            next = originPos.method_1019(dir.method_1021(maxDistance));
        }
        this.ghostPos = next;
    }

    private static java.lang.reflect.Method CAMERA_SET_POS_METHOD = null;
    private static boolean CAMERA_REFLECT_INIT = false;

    public void onCameraUpdate(class_4184 camera, class_1297 focusedEntity, float tickDelta) {
        if (!active || focusedEntity == null) return;
        double x = prevGhostPos.field_1352 + (ghostPos.field_1352 - prevGhostPos.field_1352) * tickDelta;
        double y = prevGhostPos.field_1351 + (ghostPos.field_1351 - prevGhostPos.field_1351) * tickDelta;
        double z = prevGhostPos.field_1350 + (ghostPos.field_1350 - prevGhostPos.field_1350) * tickDelta;

        CameraAccess access = (CameraAccess) camera;
        access.prophunt$setThirdPerson(true);
        access.prophunt$setRotation(focusedEntity.method_5705(tickDelta), focusedEntity.method_5695(tickDelta));
        try {
            if (!CAMERA_REFLECT_INIT) {
                CAMERA_REFLECT_INIT = true;
                CAMERA_SET_POS_METHOD = class_4184.class.getDeclaredMethod("method_19327", double.class, double.class, double.class);
                CAMERA_SET_POS_METHOD.setAccessible(true);
            }
            if (CAMERA_SET_POS_METHOD != null) {
                CAMERA_SET_POS_METHOD.invoke(camera, x, y, z);
                return;
            }
        } catch (Throwable ignored) {}
        access.prophunt$setPos(x, y, z);
    }
}
