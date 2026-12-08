package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunProgression;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.combat.MainWeapon;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import com.tearhpi.immortal.treasure.TreasureService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Extend the core's held-weapon predicate without replacing TACZ's Item inheritance.
 * Return the bonus to TreasureRuntime itself: its original modifier/source/sync owns application.
 */
@Mixin(targets = "com.tearhpi.immortal.treasure.TreasureRuntime", remap = false)
public abstract class GunHeldTreasureMixin {
    @Inject(method = "collectRarity(Lnet/minecraft/world/item/ItemStack;Ljava/util/Set;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$rarity(ItemStack stack, java.util.Set<ImmortalRarity> out,
                                      org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (GunProgression.isGun(stack)) {
            out.add(SelfBreakthroughProgress.rarity(stack));
            ci.cancel();
        }
    }

    @Inject(method = "heldWeaponAttackBonus(Lnet/minecraft/server/level/ServerPlayer;)D",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$heldBonus(ServerPlayer player, CallbackInfoReturnable<Double> cir) {
        ItemStack held = MainWeapon.of(player);
        if (!GunProgression.isGun(held)) return;
        ImmortalRarity rarity = SelfBreakthroughProgress.rarity(held);
        cir.setReturnValue(com.bluefish.immortalgunner.GunWeaponCompatibility.heldAttackBonus(
                TreasureService.acquiredIds(player), rarity));
    }
}
