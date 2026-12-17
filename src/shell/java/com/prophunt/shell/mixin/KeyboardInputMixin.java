package com.prophunt.shell.mixin;

import com.prophunt.shell.PropHuntBridge;
import net.minecraft.class_743;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_743.class, remap = false)
public class KeyboardInputMixin {
    @Inject(
        method = "method_3129(ZF)V",
        at = @At("TAIL")
    )
    private void prophunt$onKeyboardInputTick(boolean slowDown, float slowDownFactor, CallbackInfo ci) {
        PropHuntBridge.onKeyboardInputTick((class_743) (Object) this, slowDown, slowDownFactor);
    }
}
