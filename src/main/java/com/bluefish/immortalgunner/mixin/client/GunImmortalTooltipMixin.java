package com.bluefish.immortalgunner.mixin.client;

import com.bluefish.immortalgunner.GunProgression;
import com.bluefish.immortalgunner.GunProgressionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 永生自己的提示渲染器绕开ItemTooltipEvent，必须在它的实际文本收集入口补充。 */
@Mixin(targets = "com.tearhpi.immortal.client.tooltip.ImmortalTooltipRenderer", remap = false)
public abstract class GunImmortalTooltipMixin {
    @Inject(method = "collectLore(Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;", at = @At("RETURN"), cancellable = true, remap = false)
    private static void gunner$details(ItemStack stack, CallbackInfoReturnable<List<Component>> cir) {
        if (!GunProgression.isGun(stack) && !(stack.m_41720_() instanceof com.bluefish.immortalgunner.GunTreasureItem)) return;
        List<Component> result = new ArrayList<>(cir.getReturnValue());
        if (stack.m_41720_() instanceof com.bluefish.immortalgunner.GunTreasureItem treasure) result.addAll(treasure.gunLore());
        else GunProgressionEvents.appendTooltip(stack, result);
        cir.setReturnValue(result);
    }
}
