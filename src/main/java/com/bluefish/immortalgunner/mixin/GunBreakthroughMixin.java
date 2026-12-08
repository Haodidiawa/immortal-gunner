package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunProgression;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import com.tearhpi.immortal.item.weapon.WeaponBreakthroughProgress;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.tearhpi.immortal.item.weapon.WeaponBreakthroughProgress", remap = false)
public abstract class GunBreakthroughMixin {
    @Inject(method = "tracked(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$tracked(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(true);
    }

    @Inject(method = "damageMultiplier(Lnet/minecraft/world/item/ItemStack;)D", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$damage(ItemStack stack, CallbackInfoReturnable<Double> cir) {
        if (GunProgression.isGun(stack)) {
            cir.setReturnValue((1.0 + (double) WeaponBreakthroughProgress.get(stack) / 10000.0)
                    * SelfBreakthroughProgress.damageMultiplier(stack));
        }
    }
}
