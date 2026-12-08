package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunProgression;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 两个武器输入槽；保留 TabSlot 的当前页约束、原槽上限与原事务。 */
@Mixin(targets = {"com.tearhpi.immortal.menu.ForgeMenu$2", "com.tearhpi.immortal.menu.ForgeMenu$4"}, remap = false)
public abstract class GunForgeSlotMixin {
    @Inject(method = "m_5857_(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void gunner$mayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (GunProgression.isGun(stack)) {
            // 该版 TabSlot.m_5857_ 与 m_6659_ 均仅检查当前页是否为 ownerTab。
            cir.setReturnValue(((Slot) (Object) this).m_6659_());
        }
    }
}
