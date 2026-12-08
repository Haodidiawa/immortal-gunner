package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunnerActive;
import com.tearhpi.immortal.profession.Profession;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把「枪手」接到永生现成的职业主动技能框架上：
 * 技能键 → ProfessionNetwork.Cast → ProfessionActive.cast → castInternal → 这里。
 *
 * 不用自己写按键 / HUD / 冷却，全部复用。
 */
@Mixin(targets = "com.tearhpi.immortal.profession.ProfessionActive", remap = false)
public abstract class ProfessionActiveMixin {

    private static boolean gunner$isGunner(Profession profession) {
        return profession != null && "GUNNER".equals(profession.name());
    }

    @Inject(method = "supported", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$supported(Profession profession, CallbackInfoReturnable<Boolean> cir) {
        if (gunner$isGunner(profession)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "icon", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$icon(Profession profession, CallbackInfoReturnable<String> cir) {
        if (gunner$isGunner(profession)) {
            cir.setReturnValue("gunner_active");
        }
    }

    @Inject(method = "title", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$title(Profession profession, CallbackInfoReturnable<String> cir) {
        if (gunner$isGunner(profession)) {
            cir.setReturnValue("擦伤子弹");
        }
    }

    /** The active-detail GUI calls ProfessionActive.displayDescription directly. */
    @Inject(method = "displayDescription(Lcom/tearhpi/immortal/profession/Profession;ILnet/minecraft/nbt/CompoundTag;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$displayDescription(Profession profession, int level, net.minecraft.nbt.CompoundTag view,
                                                   CallbackInfoReturnable<String> cir) {
        if (gunner$isGunner(profession)) {
            cir.setReturnValue("消耗1层充能装填下一发擦伤弹。擦伤基础范围4格、伤害50%，扩散弹头天赋提升至6格和75%。生命低于50%时自动触发保命，冷却60秒：回复20%最大生命并获得3秒移速+100%。");
        }
    }

    @Inject(method = "description(Lcom/tearhpi/immortal/profession/Profession;II)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$description(Profession profession, int level, int upgrades,
                                           CallbackInfoReturnable<String> cir) {
        if (gunner$isGunner(profession)) {
            cir.setReturnValue("擦伤子弹：基础范围4格、伤害50%；扩散弹头天赋提升至6格和75%。枪手生命低于50%时自动触发保命效果，冷却60秒。");
        }
    }

    @Inject(method = "cooldownSeconds(Lcom/tearhpi/immortal/profession/Profession;I)D", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$cooldown(Profession profession, int level, CallbackInfoReturnable<Double> cir) {
        if (gunner$isGunner(profession)) {
            cir.setReturnValue(GunnerActive.RECHARGE_MS / 1000.0);
        }
    }

    @Inject(method = "mana(Lcom/tearhpi/immortal/profession/Profession;I)I", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$mana(Profession profession, int level, CallbackInfoReturnable<Integer> cir) {
        if (gunner$isGunner(profession)) {
            cir.setReturnValue(0);
        }
    }

    @Inject(method = "castInternal", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$cast(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        com.tearhpi.immortal.profession.Profession current =
                com.tearhpi.immortal.profession.ProfessionService.profession(player);
        System.out.println("[immortal-gunner] castInternal hit, profession=" + (current == null ? "null" : current.name()));
        if (gunner$isGunner(current)) {
            cir.setReturnValue(GunnerActive.cast(player));
        }
    }

    @Inject(method = "remaining(Lnet/minecraft/server/level/ServerPlayer;)J", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$remaining(ServerPlayer player, CallbackInfoReturnable<Long> cir) {
        if (gunner$isGunner(com.tearhpi.immortal.profession.ProfessionService.profession(player))) {
            cir.setReturnValue(GunnerActive.remainingTicks(player));
        }
    }

    @Inject(method = "remaining(Lnet/minecraft/server/level/ServerPlayer;Lcom/tearhpi/immortal/profession/Profession;)J", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gunner$remainingFor(ServerPlayer player, Profession profession, CallbackInfoReturnable<Long> cir) {
        if (gunner$isGunner(profession)) {
            cir.setReturnValue(GunnerActive.remainingTicks(player));
        }
    }
}
