package com.prophunt.shell.mixin;

import com.prophunt.shell.PropHuntBridge;
import net.minecraft.class_1007;
import net.minecraft.class_4587;
import net.minecraft.class_4597;
import net.minecraft.class_742;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_1007.class, remap = false)
public class PlayerEntityRendererMixin {
    @Inject(
        method = "method_4215(Lnet/minecraft/class_742;FFLnet/minecraft/class_4587;Lnet/minecraft/class_4597;I)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void prophunt$onRenderPlayer(class_742 player, float yaw, float tickDelta, class_4587 matrices, class_4597 consumers, int light, CallbackInfo ci) {
        if (PropHuntBridge.onRenderPlayer(player, yaw, tickDelta, matrices, consumers, light)) {
            ci.cancel();
        }
    }
}
