package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunProgression;
import com.tearhpi.immortal.combat.MainWeapon;
import com.tearhpi.immortal.item.forging.WeaponForging;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让原版锻造词条读取实际枪械 NBT，不把玩家手中物品替换成代理武器。
 * 原版近战/secondary/首击挥刀等条件继续由 ForgeAffixEffects 自己处理。
 */
@Mixin(targets = "com.tearhpi.immortal.item.forging.ForgeAffixEffects", remap = false)
public abstract class ForgeAffixEffectsMixin {
    @Inject(
            method = "forgedWeapon(Lnet/minecraft/server/level/ServerPlayer;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void immortalgunner$forgedGun(ServerPlayer player, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack stack = com.bluefish.immortalgunner.GunDamage.shotWeapon(player);
        if (stack != null) {
            cir.setReturnValue(WeaponForging.forged(stack) ? stack : null);
            return;
        }
        stack = MainWeapon.of(player);
        if (GunProgression.isGun(stack) && WeaponForging.forged(stack)) {
            cir.setReturnValue(stack);
        }
    }
}
