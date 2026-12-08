package com.bluefish.immortalgunner;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.item.ModWeaponItems;
import com.tearhpi.immortal.item.custom.WeaponItem;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import com.tearhpi.immortal.seed.RunSeeds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 原版每个武器候选与每个有效枪型各占一份权重；产出真实带gunId的TACZ栈。 */
public final class GunRewardPool {
    private record Choice(String key, Supplier<ItemStack> make) {}
    private GunRewardPool() {}
    public static ItemStack create(String id, ImmortalRarity rarity) {
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "modern_kinetic_gun")));
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) throw new IllegalStateException("TACZ gun item unavailable");
        ResourceLocation gunId = new ResourceLocation(id);
        gun.setGunId(stack, gunId);
        // 统一以Common为底，奖励品级转换为星级，品质与伤害成长一致。
        SelfBreakthroughProgress.setStars(stack, rarity.ordinal() - ImmortalRarity.COMMON.ordinal());
        gun.setCurrentAmmoCount(stack, 0);
        gun.setBulletInBarrel(stack, false);
        return stack;
    }
    public static ItemStack sniper(RandomSource random, ImmortalRarity rarity) {
        List<SniperProfiles.Profile> guns = SniperProfiles.ALL.stream()
                .filter(p -> TimelessAPI.getCommonGunIndex(new ResourceLocation(p.id())).isPresent()).toList();
        if (guns.isEmpty()) throw new IllegalStateException("No configured sniper gun data available");
        return create(RunSeeds.pick(guns, random, SniperProfiles.Profile::id).id(), rarity);
    }
    public static ItemStack vanilla(RandomSource random, ImmortalRarity rarity) {
        List<WeaponItem> weapons = ModWeaponItems.registrationEntries().stream().map(e -> (WeaponItem)e.get())
                .filter(w -> w.getWeaponRarity() == rarity).toList();
        if (weapons.isEmpty()) return sniper(random, rarity);
        return RunSeeds.pick(weapons, random, RunSeeds::id).m_7968_();
    }
    public static ItemStack pick(RandomSource random, ImmortalRarity rarity) {
        List<Choice> pool = new ArrayList<>();
        ModWeaponItems.registrationEntries().forEach(entry -> {
            WeaponItem weapon = (WeaponItem) entry.get();
            if (weapon.getWeaponRarity() == rarity) pool.add(new Choice(RunSeeds.id(weapon), weapon::m_7968_));
        });
        if (rarity != ImmortalRarity.SPECIAL && rarity.enabled()) {
            for (SniperProfiles.Profile profile : SniperProfiles.ALL) {
                if (TimelessAPI.getCommonGunIndex(new ResourceLocation(profile.id())).isPresent()) {
                    pool.add(new Choice("immortal_gunner:" + profile.id(), () -> create(profile.id(), rarity)));
                }
            }
        }
        if (pool.isEmpty()) throw new IllegalStateException("Empty weapon pool " + rarity);
        return RunSeeds.pick(pool, random, Choice::key).make().get();
    }
}
