package com.bluefish.immortalgunner;

import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import com.tearhpi.immortal.profession.ProfessionService;
import com.tearhpi.immortal.seed.RunSeeds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** 仅为进入原版战斗奖励生成作用域的武器应用职业倾向；商店/登录不推进个人保底。 */
public final class GunnerRewardBias {
    private GunnerRewardBias() {}
    public static boolean chooseSniper(int misses, double roll) { return misses >= 3 || roll < 0.40; }
    public static ItemStack weapon(ServerPlayer player, ItemStack original) {
        if (!GunnerProfessionInstaller.isGunner(ProfessionService.profession(player))) return original;
        ImmortalRarity rarity = SelfBreakthroughProgress.rarity(original);
        if (rarity == ImmortalRarity.SPECIAL) return original;
        CompoundTag state = state(player);
        int misses = Math.max(0, Math.min(3, state.m_128451_("ImmortalGunnerWeaponMisses")));
        RandomSource random = RunSeeds.scopedPlayer(player, "immortal_gunner/weapon_bias");
        boolean sniper = chooseSniper(misses, random.m_188500_());
        ItemStack result = sniper ? GunRewardPool.sniper(random, rarity) : GunRewardPool.vanilla(random, rarity);
        state.m_128405_("ImmortalGunnerWeaponMisses", sniper ? 0 : misses + 1);
        return result;
    }
    public static CompoundTag state(ServerPlayer player) {
        CompoundTag state = ((net.minecraftforge.common.extensions.IForgeEntity) player).getPersistentData();
        String run = com.tearhpi.immortal.game.settlement.SettlementData.get(player.f_8924_).runId().toString();
        if (!run.equals(state.m_128461_("ImmortalGunnerBiasRun"))) {
            state.m_128359_("ImmortalGunnerBiasRun", run);
            reset(player);
        }
        return state;
    }
    public static void reset(ServerPlayer player) {
        ((net.minecraftforge.common.extensions.IForgeEntity) player).getPersistentData().m_128405_("ImmortalGunnerWeaponMisses", 0);
        ((net.minecraftforge.common.extensions.IForgeEntity) player).getPersistentData().m_128379_("ImmortalGunnerBossCard", false);
    }
}
