package com.bluefish.immortalgunner.mixin;
import com.bluefish.immortalgunner.GunTreasureStats;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ModernKineticGunScriptAPI.class,remap=false)
public abstract class GunScriptCapacityMixin {
 private int gunner$capacity(){
  ModernKineticGunScriptAPI api=(ModernKineticGunScriptAPI)(Object)this;
  return GunTreasureStats.capacity(api.getItemStack(),api.getGunIndex().getGunData(),api.getShooter());
 }
 @Inject(method="getMaxAmmoCount()I",at=@At("HEAD"),cancellable=true,remap=false)
 private void gunner$max(CallbackInfoReturnable<Integer> cir){cir.setReturnValue(gunner$capacity());}
 @Inject(method="getNeededAmmoAmount()I",at=@At("HEAD"),cancellable=true,remap=false)
 private void gunner$needed(CallbackInfoReturnable<Integer> cir){
  ModernKineticGunScriptAPI api=(ModernKineticGunScriptAPI)(Object)this;
  cir.setReturnValue(Math.max(0,gunner$capacity()-api.getAmmoAmount()));
 }
 @Inject(method="putAmmoInMagazine(I)I",at=@At("HEAD"),cancellable=true,remap=false)
 private void gunner$put(int amount,CallbackInfoReturnable<Integer> cir){
  if(amount<0){cir.setReturnValue(0);return;}
  ModernKineticGunScriptAPI api=(ModernKineticGunScriptAPI)(Object)this;
  int current=api.getAmmoAmount(),max=gunner$capacity();
  int accepted=Math.min(amount,Math.max(0,max-current));
  api.getAbstractGunItem().setCurrentAmmoCount(api.getItemStack(),current+accepted);
  cir.setReturnValue(amount-accepted);
 }
}
