package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunnerActive;
import com.tearhpi.immortal.profession.Profession;
import com.tearhpi.immortal.profession.ProfessionClient;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 客户端 HUD / 按键放行条件。
 *
 * 永生原本按"单格职业"处理枪手：activeCharges() = (冷却==0 ? 1 : 0)，
 * 所以第一次用完、8 秒冷却没跑完时，客户端认为没有充能，按技能键根本不发包。
 * 这里照剑术师那套改成"多格充能"：读服务端快照里的 GunnerCharges / GunnerCooldown。
 */
@Mixin(targets = "com.tearhpi.immortal.profession.ProfessionClient", remap = false)
public abstract class ProfessionClientMixin {

    private static boolean gunner$isGunner() {
        CompoundTag state = ProfessionClient.state;
        if (state == null) {
            return false;
        }
        return "GUNNER".equals(Profession.byId(state.m_128451_("Profession")).name());
    }

    @Inject(method = "activeMaxCharges", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$maxCharges(CallbackInfoReturnable<Integer> cir) {
        if (gunner$isGunner()) {
            cir.setReturnValue(GunnerActive.MAX_CHARGES);
        }
    }

    @Inject(method = "activeCharges", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$charges(CallbackInfoReturnable<Integer> cir) {
        if (gunner$isGunner()) {
            CompoundTag state = ProfessionClient.state;
            int charges = state != null && state.m_128441_("GunnerCharges")
                    ? state.m_128451_("GunnerCharges") : 0;
            cir.setReturnValue(Math.max(0, Math.min(GunnerActive.MAX_CHARGES, charges)));
        }
    }

    @Inject(method = "activeCooldown", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$cooldown(CallbackInfoReturnable<Long> cir) {
        if (gunner$isGunner()) {
            CompoundTag state = ProfessionClient.state;
            long cooldown = state != null && state.m_128441_("GunnerCooldown")
                    ? state.m_128454_("GunnerCooldown") : 0L;
            cir.setReturnValue(Math.max(0L, cooldown));
        }
    }
}
