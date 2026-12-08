package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunProgression;
import com.tearhpi.immortal.item.forging.ForgeRoll;
import com.tearhpi.immortal.item.forging.WeaponForging;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import com.tearhpi.immortal.seed.RunSeeds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.tearhpi.immortal.item.forging.WeaponForging", remap = false)
public abstract class GunForgingMixin {
    @Inject(method = "forgeRefusal(Lnet/minecraft/world/item/ItemStack;)Ljava/lang/String;", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$forge(ItemStack stack, CallbackInfoReturnable<String> cir) {
        if (GunProgression.isGun(stack)) {
            cir.setReturnValue(stack.m_41613_() == 1 ? null : "一次只能锻造一把武器.");
        }
    }

    @Inject(method = "upgradeRefusal(Lnet/minecraft/world/item/ItemStack;)Ljava/lang/String;", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$upgrade(ItemStack stack, CallbackInfoReturnable<String> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(GunProgression.upgradeRefusal(stack));
    }

    @Inject(method = "decomposable(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$decompose(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(!SelfBreakthroughProgress.temporary(stack));
    }

    @Inject(method = "issue(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$issue(ServerPlayer player, ItemStack stack, CallbackInfo ci) {
        if (GunProgression.isGun(stack)) {
            if (!WeaponForging.forged(stack) && WeaponForging.forgeable(stack)) {
                RandomSource random = RunSeeds.playerNext(player, "forge_issue");
                if (random.m_188503_(1000) < WeaponForging.ISSUE_PERMILLE) {
                    WeaponForging.set(stack, ForgeRoll.roll(random, null));
                }
            }
            ci.cancel();
        }
    }
}
