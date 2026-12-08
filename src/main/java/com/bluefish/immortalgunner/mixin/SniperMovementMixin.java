package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.SniperProfiles;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 接管四枪原有重量/状态移速，避免把两套惩罚叠加。 */
@Mixin(targets = "com.tacz.guns.entity.shooter.LivingEntitySpeedModifier", remap = false)
public abstract class SniperMovementMixin {
    @Shadow @Final private LivingEntity shooter;
    @Shadow @Final private ShooterDataHolder dataHolder;
    private static final UUID GUNNER_MOVE = UUID.fromString("85eca94e-d413-4b4b-8d13-5ef1263f6091");
    private static final UUID WEIGHT = UUID.fromString("2CB6F5AD-C6D2-9D29-4E84-0856ACD47CDB");
    private static final UUID EXTRA = UUID.fromString("4D5696AE-A7C5-C59C-80E9-2A2DC8373C46");
    @Inject(method = "updateSpeedModifier()V", at = @At("TAIL"), remap = false)
    private void gunner$movement(CallbackInfo ci) {
        AttributeInstance attribute = shooter.m_21051_(Attributes.f_22279_);
        if (attribute == null) return;
        ItemStack stack = shooter.m_21205_();
        IGun gun = IGun.getIGunOrNull(stack);
        SniperProfiles.Profile p = gun == null ? null : SniperProfiles.find(gun.getGunId(stack).toString());
        if (p == null) {
            attribute.m_22120_(GUNNER_MOVE);
            return;
        }
        attribute.m_22120_(WEIGHT);
        attribute.m_22120_(EXTRA);
        // Retain meaningful weapon-weight penalty, but soften ADS/reload slowdowns so a gunner can reposition.
        double penalty = p.movePenalty();
        if (dataHolder.reloadStateType.isReloading()) penalty += p.reloadPenalty();
        else if (dataHolder.isAiming) penalty += p.aimingPenalty();
        AttributeModifier old = attribute.m_22111_(GUNNER_MOVE);
        if (old == null || Math.abs(old.m_22218_() + penalty) > 1e-9) {
            attribute.m_22120_(GUNNER_MOVE);
            attribute.m_22118_(new AttributeModifier(GUNNER_MOVE, "immortal_gunner:sniper_mobility",
                    -penalty, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }
}
