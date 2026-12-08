package com.bluefish.immortalgunner;

import com.tacz.guns.api.item.IAmmoBox;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.game.loadout.StartingLoadoutService;
import com.tearhpi.immortal.profession.ProfessionService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** 仅追加到原版开局装备事务，不在登录/切换界面时直接发物品。 */
public final class GunnerStartingLoadout {
    private GunnerStartingLoadout() {}
    public static void register() {
        StartingLoadoutService.registerModifier(new ResourceLocation("immortal_gunner", "starting_sniper"),
                (player, loadout) -> {
                    if (GunnerProfessionInstaller.isGunner(ProfessionService.profession(player))) {
                        loadout.add(GunRewardPool.create("tacz:kar98", ImmortalRarity.COMMON));
                        loadout.add(creativeAmmoBox());
                    }
                });
    }
    public static ItemStack creativeAmmoBox() {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "ammo_box"));
        if (!(item instanceof IAmmoBox box)) throw new IllegalStateException("TACZ ammo box unavailable");
        // TACZ的true参数代表全类型创造模式；false反而是单类型创造模式。
        return box.setCreative(new ItemStack(item, 1), true);
    }
}
