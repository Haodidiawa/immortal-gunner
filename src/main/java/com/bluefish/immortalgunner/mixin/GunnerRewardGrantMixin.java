package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunnerRewardBias;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "com.tearhpi.immortal.game.room.reward.RewardMessages", remap = false)
public abstract class GunnerRewardGrantMixin {
    @ModifyVariable(method = "give(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private static ItemStack gunner$reward(ItemStack stack, ServerPlayer player, ItemStack input, boolean announce) {
        if (stack.m_41782_() && stack.m_41783_().m_128471_("ImmortalGunnerGeneratedReward")) {
            stack.m_41783_().m_128473_("ImmortalGunnerGeneratedReward");
            return GunnerRewardBias.weapon(player, stack);
        }
        return stack;
    }
}
