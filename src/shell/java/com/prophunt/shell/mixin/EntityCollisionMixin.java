package com.prophunt.shell.mixin;

import com.prophunt.shell.PropHuntBridge;
import net.minecraft.class_1297;
import net.minecraft.class_1937;
import net.minecraft.class_238;
import net.minecraft.class_265;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = class_1297.class, remap = false)
public class EntityCollisionMixin {
    @Redirect(
        method = "method_17835(Lnet/minecraft/class_243;)Lnet/minecraft/class_243;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/class_1937;method_20743(Lnet/minecraft/class_1297;Lnet/minecraft/class_238;)Ljava/util/List;"
        )
    )
    private List<class_265> prophunt$appendDisguiseCollisions(class_1937 world, class_1297 entity, class_238 box) {
        List<class_265> base = world.method_20743(entity, box);
        return PropHuntBridge.appendDisguiseCollisions(world, entity, box, base);
    }

    @Inject(
        method = "method_27298()Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void prophunt$suppressSprintParticles(CallbackInfoReturnable<Boolean> cir) {
        if (PropHuntBridge.shouldSuppressSprintingParticles((class_1297) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
