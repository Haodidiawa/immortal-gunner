package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunProgression;
import com.tacz.guns.api.item.IGun;
import com.tearhpi.immortal.item.custom.WeaponItem;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import com.tearhpi.immortal.unknownarea.room.BreakthroughRules;
import com.tearhpi.immortal.unknownarea.room.ExchangeRoom;
import com.tearhpi.immortal.unknownarea.room.SelfBreakthroughRules;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.tearhpi.immortal.unknownarea.room.SelfBreakthroughRules", remap = false)
public abstract class GunSelfBreakthroughRulesMixin {
    @Inject(method = "validCore(Lnet/minecraft/world/item/ItemStack;I)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$core(ItemStack core, int category, CallbackInfoReturnable<Boolean> cir) {
        if (GunProgression.isGun(core)) cir.setReturnValue(category == 1 && SelfBreakthroughProgress.canImprove(core));
    }

    @Inject(method = "validMaterial(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;I)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$material(ItemStack core, ItemStack material, int category, CallbackInfoReturnable<Boolean> cir) {
        if (GunProgression.isGun(core)) {
            cir.setReturnValue(category == 1 && !material.m_41619_()
                    && (GunProgression.isGun(material) || material.m_41720_() instanceof WeaponItem)
                    && ExchangeRoom.inputRarity(material) <= ExchangeRoom.inputRarity(core));
        } else if (GunProgression.isGun(material)) {
            cir.setReturnValue(category == 1 && SelfBreakthroughRules.validCore(core, category)
                    && !ExchangeRoom.unity(core)
                    && ExchangeRoom.inputRarity(material) <= ExchangeRoom.inputRarity(core));
        }
    }

    @Inject(method = "contribution(Lnet/minecraft/world/Container;I)I", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$contribution(Container input, int category, CallbackInfoReturnable<Integer> cir) {
        ItemStack core = input.m_8020_(0);
        if (!GunProgression.isGun(core)) return;
        if (!SelfBreakthroughRules.validCore(core, category)) {
            cir.setReturnValue(0);
            return;
        }
        int total = 0;
        int ordinal = 0;
        for (int slot = 1; slot <= 5; slot++) {
            ItemStack material = input.m_8020_(slot);
            if (!material.m_41619_()) {
                if (!SelfBreakthroughRules.validMaterial(core, material, category)) {
                    cir.setReturnValue(0);
                    return;
                }
                // TACZ 多个型号共用一个 Item，必须比较 gunId，不能仅比较 getItem()。
                boolean sameModel = GunProgression.isGun(material)
                        && IGun.getIGunOrNull(core).getGunId(core).equals(IGun.getIGunOrNull(material).getGunId(material));
                total += sameModel && GunProgression.baseRarity(material) == GunProgression.baseRarity(core)
                        && SelfBreakthroughProgress.stars(material) == SelfBreakthroughProgress.stars(core)
                        ? 10000 : BreakthroughRules.contribution(ordinal,
                        ExchangeRoom.inputRarity(core) - ExchangeRoom.inputRarity(material)) * 5;
                ordinal++;
            }
        }
        cir.setReturnValue(total);
    }
}
