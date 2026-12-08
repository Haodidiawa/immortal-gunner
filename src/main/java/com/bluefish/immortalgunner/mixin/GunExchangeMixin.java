package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunProgression;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import com.tearhpi.immortal.unknownarea.room.ExchangeRoom;
import com.tearhpi.immortal.unknownarea.room.ExchangeStrategy;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.tearhpi.immortal.unknownarea.room.ExchangeRoom", remap = false)
public abstract class GunExchangeMixin {
    @Inject(method = "validInput(Lnet/minecraft/world/item/ItemStack;I)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$input(ItemStack stack, int category, CallbackInfoReturnable<Boolean> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(category == 1);
    }

    @Inject(method = "inputRarity(Lnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$rarity(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (GunProgression.isGun(stack)) cir.setReturnValue(SelfBreakthroughProgress.rarity(stack).index());
    }

    @Inject(method = "maximumOutputRarity(Lnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$maximum(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (GunProgression.isGun(stack)) {
            int top = ImmortalRarity.COMMON.index();
            for (ImmortalRarity rarity : ImmortalRarity.values()) {
                if (rarity != ImmortalRarity.SPECIAL && rarity.enabled()) top = Math.max(top, rarity.index());
            }
            cir.setReturnValue(top);
        }
    }

    @Inject(method = "exchange(Lnet/minecraft/server/level/ServerPlayer;ILcom/tearhpi/immortal/unknownarea/room/ExchangeStrategy;II)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void gunner$preserveModel(ServerPlayer player, int category, ExchangeStrategy strategy,
                                     int treasureId, int choice, CallbackInfoReturnable<Boolean> cir) {
        ExchangeRoom room = (ExchangeRoom) (Object) this;
        ExchangeRoom.PlayerState state = room.state(player.m_20148_());
        if (category == 1 && state != null && GunProgression.isGun(state.input.m_8020_(0))
                && strategy != ExchangeStrategy.SELF_BREAKTHROUGH) {
            // 原版其它交换会从刀剑物品池重建产物。与复合弓一样保留型号，只走自我突破。
            player.m_213846_(Component.m_237113_("枪械只支持自我突破，也可使用升阶券或铸冶升阶；其它交换会更换武器型号。"));
            cir.setReturnValue(false);
        }
    }
}
