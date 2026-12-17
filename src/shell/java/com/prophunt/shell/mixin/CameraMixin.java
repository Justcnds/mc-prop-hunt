package com.prophunt.shell.mixin;

import com.prophunt.shell.CameraAccess;
import com.prophunt.shell.PropHuntBridge;
import net.minecraft.class_1297;
import net.minecraft.class_1922;
import net.minecraft.class_4184;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_4184.class, remap = false)
public abstract class CameraMixin implements CameraAccess {
    @Shadow
    private boolean field_18719;

    @Shadow
    protected abstract void method_19327(double x, double y, double z);

    @Shadow
    protected abstract void method_19325(float yaw, float pitch);

    @Override
    public void prophunt$setPos(double x, double y, double z) {
        this.method_19327(x, y, z);
    }

    @Override
    public void prophunt$setRotation(float yaw, float pitch) {
        this.method_19325(yaw, pitch);
    }

    @Override
    public void prophunt$setThirdPerson(boolean thirdPerson) {
        this.field_18719 = thirdPerson;
    }

    @Inject(
        method = "method_19321(Lnet/minecraft/class_1922;Lnet/minecraft/class_1297;ZZF)V",
        at = @At("TAIL")
    )
    private void prophunt$onCameraUpdate(class_1922 area, class_1297 focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        PropHuntBridge.onCameraUpdate((class_4184) (Object) this, area, focusedEntity, thirdPerson, inverseView, tickDelta);
    }
}
