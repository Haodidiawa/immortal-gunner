package com.bluefish.immortalgunner.mixin.client;

import com.bluefish.immortalgunner.SniperProfiles;
import com.bluefish.immortalgunner.client.SniperAnimationSpeed;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateContext;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** 只在枪状态机启动bolt/reload时标记相应runner，不影响其它物品/行走/瞄准动画。 */
@Mixin(value = AnimationStateContext.class, remap = false)
public abstract class SniperAnimationMixin {
    @Unique private static Field immortalgunner$currentGunField;

    @Inject(method = "runAnimation(Ljava/lang/String;IZIF)V", at = @At("RETURN"), remap = false)
    private void immortalgunner$markSpeed(String name, int track, boolean blending, int playType,
                                         float transitionTime, CallbackInfo ci) {
        Object self = this;
        if (!(self instanceof GunAnimationStateContext)) return;
        ItemStack stack = immortalgunner$gunStack(self);
        if (stack == null || stack.m_41619_()) return;
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return;
        String id = gun.getGunId(stack).toString();
        SniperProfiles.Profile profile = SniperProfiles.find(id);
        double speed = 1.0;
        if (profile != null) {
            if ("bolt".equals(name)) {
                double nativeSeconds = "tacz:kar98".equals(id) ? 0.87
                        : TimelessAPI.getCommonGunIndex(gun.getGunId(stack))
                        .map(index -> (double) index.getGunData().getBoltActionTime()).orElse(profile.boltSeconds());
                speed = nativeSeconds / profile.boltSeconds();
            } else if (name != null && name.startsWith("reload")) {
                speed = profile.reloadSpeed();
            }
        }
        com.bluefish.immortalgunner.GunTreasureStats.Bonus bonus = com.bluefish.immortalgunner.GunTreasureStats.clientBonus();
        if ("bolt".equals(name)) speed *= 1.0 + bonus.bolt();
        else if (name != null && name.startsWith("reload")) speed *= 1.0 + bonus.reload();
        AnimationStateContext context = (AnimationStateContext) self;
        if (context.getStateMachine() == null) return;
        ObjectAnimationRunner runner = context.getStateMachine().getAnimationController().getAnimation(track);
        Set<ObjectAnimationRunner> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        while (runner != null && seen.add(runner)) {
            if (runner instanceof SniperAnimationSpeed tagged) tagged.immortalgunner$setAnimationSpeed(speed);
            runner = runner.getTransitionTo();
        }
    }

    @Unique
    private static ItemStack immortalgunner$gunStack(Object context) {
        try {
            if (immortalgunner$currentGunField == null) {
                Field field = GunAnimationStateContext.class.getDeclaredField("currentGunItem");
                field.setAccessible(true);
                immortalgunner$currentGunField = field;
            }
            return (ItemStack) immortalgunner$currentGunField.get(context);
        } catch (ReflectiveOperationException failure) {
            // 可选客户端兼容失配时保留原动画速度，不用玩家主手猜测其它context的枪。
            return null;
        }
    }
}
