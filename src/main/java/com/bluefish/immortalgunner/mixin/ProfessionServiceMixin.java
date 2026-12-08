package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunnerActive;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把枪手的充能写进 ProfessionService.snapshot 返回的 view，
 * 客户端 HUD / 冷却读秒就能拿到（照抄剑术师 SwordCharges 的做法）。
 */
@Mixin(targets = "com.tearhpi.immortal.profession.ProfessionService", remap = false)
public abstract class ProfessionServiceMixin {

    @Inject(method = "snapshot", at = @At("RETURN"), remap = false)
    private static void gunner$snapshot(ServerPlayer player, CallbackInfoReturnable<CompoundTag> cir) {
        try {
            CompoundTag view = cir.getReturnValue();
            if (view != null) {
                GunnerActive.snapshot(player, view);
            }
        } catch (Throwable t) {
            System.out.println("[immortal-gunner] snapshot failed: " + t);
        }
    }
}
