package com.bluefish.immortalgunner.mixin.client;

import com.bluefish.immortalgunner.client.SniperAnimationSpeed;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 修改runner原始时间增量，让动作与音效关键帧一同加速；不跳过原播放逻辑。 */
@Mixin(value = ObjectAnimationRunner.class, remap = false)
public abstract class SniperRunnerMixin implements SniperAnimationSpeed {
    @Unique private double immortalgunner$animationSpeed = 1.0;

    @Override
    public void immortalgunner$setAnimationSpeed(double speed) {
        immortalgunner$animationSpeed = Double.isFinite(speed) && speed > 0.0
                ? Math.max(0.1, Math.min(10.0, speed)) : 1.0;
    }

    @ModifyVariable(method = "updateProgress(J)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private long immortalgunner$scaledProgress(long deltaNs) {
        if (deltaNs <= 0L || immortalgunner$animationSpeed == 1.0) return deltaNs;
        double scaled = deltaNs * immortalgunner$animationSpeed;
        return (long) Math.min((double) Long.MAX_VALUE, scaled);
    }
}
