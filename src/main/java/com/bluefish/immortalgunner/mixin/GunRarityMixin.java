package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunProgression;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.tearhpi.immortal.client.tooltip.ImmortalRarity", remap = false)
public abstract class GunRarityMixin {
    @Inject(method = "fromStack(Lnet/minecraft/world/item/ItemStack;)Lcom/tearhpi/immortal/client/tooltip/ImmortalRarity;", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$rarity(ItemStack stack, CallbackInfoReturnable<ImmortalRarity> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(SelfBreakthroughProgress.rarity(stack));
    }
}
