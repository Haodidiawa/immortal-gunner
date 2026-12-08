package com.bluefish.immortalgunner.mixin;
import com.bluefish.immortalgunner.GunTreasureStats;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 只替换容量读取，原TACZ弹药/库存/状态判断不变。 */
@Mixin(value=AbstractGunItem.class,remap=false)
public abstract class GunCanReloadCapacityMixin {
 @Redirect(method="canReload(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z",
  at=@At(value="INVOKE",target="Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment(Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"),remap=false)
 private int gunner$capacity(ItemStack stack,GunData data,LivingEntity owner,ItemStack input){
  return GunTreasureStats.capacity(stack,data,owner);
 }
}
