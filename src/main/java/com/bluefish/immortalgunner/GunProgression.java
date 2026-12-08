package com.bluefish.immortalgunner;

import com.tacz.guns.api.item.IGun;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.item.forging.WeaponForging;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/** 每把真实 TACZ 枪自己的品质；不替换 Item，不覆盖 TACZ 的弹药、配件或皮肤 NBT。 */
public final class GunProgression {
    public static final String BASE_RARITY = "ImmortalGunBaseRarity";

    private GunProgression() {
    }

    public static boolean isGun(ItemStack stack) {
        return stack != null && !stack.m_41619_() && ModList.get().isLoaded("tacz")
                && IGun.getIGunOrNull(stack) != null;
    }

    /** 无养成数据的旧枪默认普通品质，维持已有基础攻击。rare 是展示值，不作基础品质反推。 */
    public static ImmortalRarity baseRarity(ItemStack stack) {
        CompoundTag tag = stack.m_41783_();
        if (tag != null && tag.m_128441_(BASE_RARITY)) {
            ImmortalRarity rarity = ImmortalRarity.fromName(tag.m_128461_(BASE_RARITY));
            if (rarity != ImmortalRarity.SPECIAL && rarity.enabled()) {
                return rarity;
            }
        }
        return ImmortalRarity.COMMON;
    }

    public static double attackMultiplier(ItemStack stack) {
        if (!isGun(stack)) {
            return 1.0;
        }
        // 每次升阶按原版同一武器成长规则；锻造锋利只在这里计一次。
        double result = SelfBreakthroughProgress.weaponStarMultiplier(baseRarity(stack),
                SelfBreakthroughProgress.stars(stack)) * WeaponForging.attackMultiplier(stack);
        return Double.isFinite(result) ? Math.max(0.0, Math.min(1.0e18, result)) : 1.0;
    }

    public static String upgradeRefusal(ItemStack stack) {
        if (stack.m_41613_() != 1) {
            return "一次只能升阶一把武器.";
        }
        if (SelfBreakthroughProgress.temporary(stack)) {
            return "这把武器正处于临时升阶(淬炼)中,无法在这里升阶.";
        }
        if (!SelfBreakthroughProgress.canImprove(stack)) {
            return "特殊品级的武器无法升阶.";
        }
        if (SelfBreakthroughProgress.topTier(stack)) {
            return "这把武器已经是最高品级了.";
        }
        return SelfBreakthroughProgress.rarity(stack).ordinal() > WeaponForging.UPGRADE_LIMIT.ordinal()
                ? "只能升阶传说及以下品质的武器." : null;
    }
}
