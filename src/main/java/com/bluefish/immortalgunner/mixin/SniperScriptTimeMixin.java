package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.SniperProfiles;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 脚本与默认换弹共同读取的逻辑时钟，兼容Kar98逐发装填脚本。 */
@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
public abstract class SniperScriptTimeMixin {
    private SniperProfiles.Profile gunner$profile() {
        ItemStack stack = ((ModernKineticGunScriptAPI)(Object)this).getItemStack();
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? null : SniperProfiles.find(gun.getGunId(stack).toString());
    }
    @Inject(method = "getReloadTime()J", at = @At("RETURN"), cancellable = true, remap = false)
    private void gunner$reload(CallbackInfoReturnable<Long> cir) {
        SniperProfiles.Profile p = gunner$profile();
        ModernKineticGunScriptAPI api = (ModernKineticGunScriptAPI)(Object)this;
        ItemStack stack = api.getItemStack();
        boolean held = api.getShooter() instanceof net.minecraft.server.level.ServerPlayer player
                && player.m_21205_().equals(stack);
        double speed = held && p != null ? p.reloadSpeed() : 1.0;
        if (held) speed *= (1.0 + com.bluefish.immortalgunner.GunTreasureStats.forHeldGun(
                (net.minecraft.server.level.ServerPlayer)api.getShooter(), stack).reload());
        if (cir.getReturnValue() >= 0) cir.setReturnValue((long)(cir.getReturnValue() * speed));
    }
    @Inject(method = "getBoltTime()J", at = @At("RETURN"), cancellable = true, remap = false)
    private void gunner$bolt(CallbackInfoReturnable<Long> cir) {
        SniperProfiles.Profile p = gunner$profile();
        ModernKineticGunScriptAPI api = (ModernKineticGunScriptAPI)(Object)this;
        double speed = 1.0;
        if (p != null && p.light()) {
            double nativeBolt = p.id().equals("tacz:kar98") ? 0.87 : api.getGunIndex().getGunData().getBoltActionTime();
            speed = nativeBolt / p.boltSeconds();
        }
        if (api.getShooter() instanceof net.minecraft.server.level.ServerPlayer player
                && player.m_21205_().equals(api.getItemStack()))
            speed *= 1.0 + com.bluefish.immortalgunner.GunTreasureStats.forHeldGun(player, api.getItemStack()).bolt();
        if (cir.getReturnValue() >= 0) cir.setReturnValue((long)(cir.getReturnValue() * speed));
    }
}
