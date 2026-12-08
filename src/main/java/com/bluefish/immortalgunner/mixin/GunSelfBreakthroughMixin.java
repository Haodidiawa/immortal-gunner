package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunProgression;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 只放行枪械，星级上限、成功率、复制结果、NBT进度等继续由原版计算。 */
@Mixin(targets = "com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress", remap = false)
public abstract class GunSelfBreakthroughMixin {
    @Inject(method = "baseRarity(Lnet/minecraft/world/item/ItemStack;)Lcom/tearhpi/immortal/client/tooltip/ImmortalRarity;", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$base(ItemStack stack, CallbackInfoReturnable<ImmortalRarity> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(GunProgression.baseRarity(stack));
    }

    @Inject(method = "canImprove(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$improve(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(true);
    }

    @Inject(method = "probabilistic(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$probabilistic(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(!SelfBreakthroughProgress.topTier(stack));
    }

    @Inject(method = "baseMultiplier(Lnet/minecraft/world/item/ItemStack;)D", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$baseMultiplier(ItemStack stack, CallbackInfoReturnable<Double> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(GunProgression.attackMultiplier(stack));
    }

    @Inject(method = "damageMultiplier(Lnet/minecraft/world/item/ItemStack;)D", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$damageMultiplier(ItemStack stack, CallbackInfoReturnable<Double> cir) {
        if (GunProgression.isGun(stack)) {
            cir.setReturnValue(SelfBreakthroughProgress.topTier(stack)
                    ? 1.0 + (double) SelfBreakthroughProgress.get(stack) / 10000.0 : 1.0);
        }
    }
}
