package com.prophunt.shell.mixin;

import com.prophunt.shell.PropHuntBridge;
import net.minecraft.class_310;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = class_310.class, remap = false)
public class MinecraftClientMixin {
    @Inject(
        method = "method_1536()Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void prophunt$onDoAttack(CallbackInfoReturnable<Boolean> cir) {
        if (PropHuntBridge.onClientDoAttack()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
        method = "method_1583()V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void prophunt$onDoItemUse(CallbackInfo ci) {
        if (PropHuntBridge.onClientDoItemUse()) {
            ci.cancel();
        }
    }
}
