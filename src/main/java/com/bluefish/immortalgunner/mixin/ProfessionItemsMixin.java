package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunnerTalents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 ProfessionItems.<clinit> 开始遍历 Talent.ALL 之前，把枪手天赋注册进去。
 *
 * 为什么不能放在 mod 构造器里：
 * FML 并行构造 mod，永生线程正在 ProfessionItems.<clinit> 里遍历 Talent.all()，
 * 我们线程往 ALL 里 add → ConcurrentModificationException → 永生初始化失败。
 * 挂在 HEAD 上，注册与遍历在同一线程、先后完成，既不冲突，也能让
 * ProfessionItems 为这些天赋生成 TALENT_DISPLAYS 物品。
 */
@Mixin(targets = "com.tearhpi.immortal.profession.ProfessionItems", remap = false)
public abstract class ProfessionItemsMixin {

    @Inject(method = "<clinit>", at = @At("HEAD"), remap = false)
    private static void gunner$registerTalents(CallbackInfo ci) {
        try {
            GunnerTalents.register();
        } catch (Throwable t) {
            System.out.println("[immortal-gunner] talent register failed: " + t);
        }
    }
}
