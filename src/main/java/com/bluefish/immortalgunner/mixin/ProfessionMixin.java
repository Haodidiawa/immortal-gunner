package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunnerProfessionInstaller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 目标：com.tearhpi.immortal.profession.Profession（永生模组的职业枚举）
 *
 * - &lt;clinit&gt; TAIL：枚举刚初始化完，立刻把 GUNNER 塞进 $VALUES；
 * - core(boolean) HEAD：新常量在 mod 自己的 switch 里会走 default（"请选择职业后进入开局传送门"），
 *   这里提前返回枪手词条。
 *
 * remap = false：目标是别的 mod 的类，不参与 MC 的混淆映射。
 */
@Mixin(targets = GunnerProfessionInstaller.TARGET_CLASS, remap = false)
public abstract class ProfessionMixin {

    @Inject(method = "<clinit>", at = @At("TAIL"), remap = false)
    private static void immortalgunner$installGunner(CallbackInfo ci) {
        GunnerProfessionInstaller.install();
    }

    @Inject(method = "core", at = @At("HEAD"), cancellable = true, remap = false)
    private void immortalgunner$gunnerCore(boolean upgraded, CallbackInfoReturnable<String> cir) {
        GunnerProfessionInstaller.install();
        if (GunnerProfessionInstaller.isGunner((Enum<?>) (Object) this)) {
            cir.setReturnValue(GunnerProfessionInstaller.coreText(upgraded));
        }
    }
}
