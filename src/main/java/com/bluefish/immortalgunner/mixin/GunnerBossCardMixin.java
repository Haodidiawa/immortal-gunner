package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunnerProfessionInstaller;
import com.bluefish.immortalgunner.GunnerRewardBias;
import com.tearhpi.immortal.game.room.reward.RoomReward;
import com.tearhpi.immortal.game.room.reward.RoomRewardAction;
import com.tearhpi.immortal.game.room.reward.RewardMessages;
import com.tearhpi.immortal.profession.ProfessionService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.tearhpi.immortal.game.room.reward.CombatRewardTemplate", remap = false)
public abstract class GunnerBossCardMixin {
    @Inject(method = "boss()Lcom/tearhpi/immortal/game/room/reward/RoomReward;", at = @At("RETURN"), cancellable = true, remap = false)
    private static void gunner$firstBossCard(CallbackInfoReturnable<RoomReward> cir) {
        RoomReward extra = RoomReward.action(new RoomRewardAction() {
            @Override public void grantPlayer(MinecraftServer server, ServerPlayer player) {
                if (!GunnerProfessionInstaller.isGunner(ProfessionService.profession(player))) return;
                CompoundTag state = GunnerRewardBias.state(player);
                if (state.m_128471_("ImmortalGunnerBossCard")) return;
                state.m_128379_("ImmortalGunnerBossCard", true);
                RewardMessages.give(player, new ItemStack(ProfessionService.cardItem(2)));
            }
        });
        cir.setReturnValue(cir.getReturnValue().plus(extra));
    }
}
