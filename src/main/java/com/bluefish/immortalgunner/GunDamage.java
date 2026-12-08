package com.bluefish.immortalgunner;

import com.tearhpi.immortal.attribute.ModAttributes;
import com.tearhpi.immortal.combat.CriticalMechanics;
import com.tearhpi.immortal.combat.DamageContext;
import com.tearhpi.immortal.combat.DamageElement;
import com.tearhpi.immortal.combat.DamageStatistics;
import com.tearhpi.immortal.combat.ImmortalDamageSystem;
import com.tearhpi.immortal.combat.MeleeOrigin;
import com.tearhpi.immortal.combat.PlayerDamage;
import com.tearhpi.immortal.profession.ProfessionCombat;
import com.tearhpi.immortal.summon.SummonEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * 枪械直击：使用永生的主近战命中规则，不经过复合弓的专属藏品入口。
 * BOW_ARROW 是原版已有的远程近战来源，不等于 PLAYER_SWING；
 * 这里只复用其判定语义，伤害来源与说明单独标为枪械。
 */
public final class GunDamage {
    private record Shot(Player owner, net.minecraft.world.item.ItemStack weapon, double attack) {}
    private static final ThreadLocal<Shot> SHOT = new ThreadLocal<>();

    public static net.minecraft.world.item.ItemStack shotWeapon(Player player) {
        Shot shot = SHOT.get();
        return shot != null && shot.owner() == player ? shot.weapon() : null;
    }

    public static DamageContext hitSnapshot(Player player, Mob target, String gunId, double rate,
            DamageElement element, double progression, double breakthrough,
            net.minecraft.world.item.ItemStack weapon, double attack) {
        Shot previous = SHOT.get();
        SHOT.set(new Shot(player, weapon, attack));
        try { return hit(player, target, gunId, rate, element, progression, breakthrough); }
        finally { if (previous == null) SHOT.remove(); else SHOT.set(previous); }
    }

    private GunDamage() {
    }

    public static DamageContext hit(Player player, Mob target, String gunId, double rate, DamageElement element,
                                    double progression, double breakthrough) {
        if (player.m_9236_().m_5776_() || !target.m_6084_()
                || target.m_213877_() || target instanceof SummonEntity) {
            return null;
        }
        if (!Double.isFinite(rate) || rate <= 0.0) {
            return null;
        }

        // 先刷新职业/武器临时状态，再读取面板，避免取到上一 tick 的属性。
        ImmortalDamageSystem.refreshWeaponStates(player);
        if (!Double.isFinite(progression) || progression < 0.0) progression = 1.0;
        try {
        Shot shot = SHOT.get();
        boolean snapshot = shot != null && shot.owner() == player && Double.isFinite(shot.attack()) && shot.attack() >= 0;
        if (!snapshot) GunAttackBonus.ensureActive(player, GunAttackBonus.baseAttackFor(gunId) * progression);
        double attack = snapshot ? shot.attack() : player.m_21133_(ModAttributes.IMMORTAL_ATTACK_DAMAGE.get());
        if (!Double.isFinite(attack) || attack < 0.0) {
            return null;
        }

        // rate() 读取额外伤害、元素、防御/穿防、最终加值和敌人阶级加成。
        // 只继承玩家已有的固定穿防/加值，不给枪新增固定数值词条。
        DamageContext context = PlayerDamage.rate(player, target, element, attack, rate);
        context.setNonAttack(false);
        context.setMelee(MeleeOrigin.BOW_ARROW);
        context.setWeaponBreakthroughMultiplier(breakthrough);
        context.trace().source("枪械·" + SniperProfiles.title(gunId));
        if (context.trace().enabled()) {
            context.trace().note("枪械直击：视为近战命中，不是玩家挥刀；爆头计入单发倍率，暴击独立结算。" );
        }

        // 与原版弓首目标一样只掷一次普通暴击；必暴与其它近战效果交给原版事件。
        if (CriticalMechanics.randomCritical(player)) {
            context.setCriticalHit(true);
            if (player instanceof ServerPlayer serverPlayer) {
                ProfessionCombat.applyCriticalMultiplier(context, serverPlayer, false);
            } else {
                context.setCriticalMultiplier(CriticalMechanics.multiplier(player, false));
            }
        }

        float healthBefore = target.m_21223_();
        boolean hurt = PlayerDamage.applyIndependent(target, context);
        // One compact server-side record separates panel changes, target defenses and final damage.
        // No names, inventory contents or other players' personal information are recorded.
        System.out.println(String.format(java.util.Locale.ROOT,
                "[immortal-gunner:damage] gun=%s target=%s#%d panel=%.4f gunBase=%.4f progression=%.4f rate=%.4f breakthrough=%.4f crit=%s critMult=%.4f extra=%.4f element=%s elementMult=%.4f defense=%.4f ignore=%.4f ignorePct=%.4f resistance=%.4f extension=%.4f calculated=%.4f hpBefore=%.4f hpAfter=%.4f confirmed=%s",
                gunId, net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(target.m_6095_()),
                target.m_19879_(), attack, GunAttackBonus.baseAttackFor(gunId), progression, rate, breakthrough,
                context.isCriticalHit(), context.getCriticalMultiplier(), context.getExtraMultiplier(), element,
                context.getElementMultiplier(), context.getDefense(), context.getIgnoredDefense(),
                context.getIgnoredDefenseFraction(), context.getResistance(), context.getExtensionMultiplier(),
                context.getCalculatedDamage(), (double)healthBefore, (double)target.m_21223_(), context.hasConfirmedDamage()));
        if (hurt || context.hasConfirmedDamage()) {
            player.m_21335_(target);
            DamageStatistics.awardDealt(player, target,
                    (double) Math.max(0.0F, healthBefore - target.m_21223_()));
        }
        return context;
        } finally {
            GunAttackBonus.releaseUnlessHolding(player, gunId, progression);
        }
    }

    /** 闪避、免疫、取消伤害或抑制命中效果时，不额外叠火或消耗擦伤装填。 */
    public static boolean confirmedHit(DamageContext context) {
        return context != null && context.hasConfirmedDamage() && !context.suppressesHitEffects();
    }
}
