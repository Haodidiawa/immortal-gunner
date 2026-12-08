package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.SniperProfiles;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.tacz.guns.resource.pojo.data.gun.GunData", remap = false)
public abstract class SniperRpmMixin {
    @Inject(method = "getShootInterval(Lnet/minecraft/world/entity/LivingEntity;Lcom/tacz/guns/api/item/gun/FireMode;Lnet/minecraft/world/item/ItemStack;)J", at = @At("RETURN"), cancellable = true, remap = false)
    private void gunner$interval(LivingEntity shooter, FireMode mode, ItemStack stack, CallbackInfoReturnable<Long> cir) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return;
        SniperProfiles.Profile p = SniperProfiles.find(gun.getGunId(stack).toString());
        // One interval hook owns both the sniper profile baseline and treasure bonus.
        long nativeInterval = cir.getReturnValue();
        double base = nativeInterval;
        if (shooter.m_21205_().equals(stack)) {
            if (p != null) base = 60000.0 / p.rpm();
            double bonus = shooter instanceof net.minecraft.server.level.ServerPlayer player
                    ? com.bluefish.immortalgunner.GunTreasureStats.forHeldGun(player, stack).rpm()
                    : com.bluefish.immortalgunner.GunTreasureStats.clientBonus().rpm();
            base /= (1.0 + bonus);
        }
        cir.setReturnValue(Math.max(50L, Math.round(base)));
    }
}
