package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunRewardPool;
import com.tearhpi.immortal.shop.ShopOffer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.tearhpi.immortal.shop.ShopOfferGenerator", remap = false)
public abstract class GunShopPoolMixin {
    @Inject(method = "stock(Lnet/minecraft/server/MinecraftServer;Ljava/lang/String;IIIZLjava/util/List;Ljava/lang/String;Ljava/lang/String;ZLjava/util/Set;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void gunner$guaranteedStock(net.minecraft.server.MinecraftServer server, String prefix,
            int layer, int tier, int maximum, boolean advanced, java.util.List<ShopOffer> previous,
            String chaosKey, String seedKey, boolean resonanceSlot, java.util.Set<Integer> bought,
            CallbackInfoReturnable<java.util.List<ShopOffer>> cir) {
        boolean gunner = server.m_6846_().m_11314_().stream().anyMatch(p ->
                com.bluefish.immortalgunner.GunnerProfessionInstaller.isGunner(
                        com.tearhpi.immortal.profession.ProfessionService.profession(p)));
        if (!gunner || cir.getReturnValue() == null) return;
        java.util.List<ShopOffer> result = new java.util.ArrayList<>(cir.getReturnValue());
        if (result.stream().anyMatch(o -> o.available() && com.bluefish.immortalgunner.GunProgression.isGun(o.stack()))) return;
        int index = Math.max(1, Math.min(com.tearhpi.immortal.shop.ShopOfferGenerator.GEAR_MAX_RARITY, tier));
        com.tearhpi.immortal.client.tooltip.ImmortalRarity rarity = com.tearhpi.immortal.client.tooltip.ImmortalRarity.byIndex(index);
        RandomSource random = com.tearhpi.immortal.seed.RunSeeds.map(server,
                (seedKey == null ? prefix : seedKey) + "/immortal_gunner_stock");
        net.minecraft.world.item.ItemStack stack = GunRewardPool.sniper(random, rarity);
        int[] prices = {0,29,42,61,89,130,189,275};
        result.add(new ShopOffer(new ResourceLocation("immortal", prefix + "gunner_sniper"),
                com.tearhpi.immortal.shop.ShopCategory.WEAPON, stack, rarity, Math.round(prices[index] * 0.9f)));
        cir.setReturnValue(result);
    }
    @Inject(method = "baseItemPrice(Lnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$price(net.minecraft.world.item.ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (com.bluefish.immortalgunner.GunProgression.isGun(stack)) {
            int tier = com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress.rarity(stack).index();
            int[] prices = {0,29,42,61,89,130,189,275};
            cir.setReturnValue(prices[Math.max(1, Math.min(7, tier))]);
        }
    }
    @Inject(method = "weapon(Lnet/minecraft/resources/ResourceLocation;ILnet/minecraft/util/RandomSource;)Lcom/tearhpi/immortal/shop/ShopOffer;", at = @At("RETURN"), cancellable = true, remap = false)
    private static void gunner$weapon(ResourceLocation id, int tier, RandomSource random, CallbackInfoReturnable<ShopOffer> cir) {
        ShopOffer offer = cir.getReturnValue();
        if (offer != null && ModList.get().isLoaded("tacz")) {
            cir.setReturnValue(new ShopOffer(offer.id(), offer.category(), GunRewardPool.pick(random, offer.rarity()),
                    offer.rarity(), offer.price(), offer.groupId()));
        }
    }
}
