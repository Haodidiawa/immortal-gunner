package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunRewardPool;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.tearhpi.immortal.game.room.reward.CombatRewardTemplate", remap = false)
public abstract class GunRewardPoolMixin {
    @Inject(method = "randomWeapon(Lnet/minecraft/util/RandomSource;Lcom/tearhpi/immortal/client/tooltip/ImmortalRarity;)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$pick(RandomSource random, ImmortalRarity rarity, CallbackInfoReturnable<ItemStack> cir) {
        if (ModList.get().isLoaded("tacz")) {
            ItemStack reward = GunRewardPool.pick(random, rarity);
            reward.m_41784_().m_128379_("ImmortalGunnerGeneratedReward", true);
            cir.setReturnValue(reward);
        }
    }
}
