package com.bluefish.immortalgunner;

import com.tearhpi.immortal.combat.DamageContext;
import com.tearhpi.immortal.combat.DamageElement;
import com.tearhpi.immortal.combat.DamageOrigin;
import com.tearhpi.immortal.combat.ImmortalDamageSystem;
import com.tearhpi.immortal.effect.DebuffApplicator;
import com.tearhpi.immortal.effect.DebuffType;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.api.item.IGun;
import com.tearhpi.immortal.item.weapon.WeaponBreakthroughProgress;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import com.tearhpi.immortal.summon.SummonTargeting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.extensions.IForgeEntity;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PoC-2：把 TACZ 的子弹命中接管进永生的伤害管线（目前只做 AWM / 火元素）。
 *
 * 流程：
 *   EntityHurtByGunEvent.Pre（可取消）
 *    - 取消 TACZ 自己的伤害（顺带消灭 AP / 非 AP 两段的问题）
 *    - 销毁子弹实体（否则 onBulletTick 外层还会 pierce-- 继续飞，二次触发）
 *    - GunDamage 读取永生面板，直击视为近战命中（不是玩家挥刀）
 *    - 通过原版 applyContext 流程结算，不触发弓专属藏品
 *    - 普通弹为物理伤害；主动装填的技能弹才附火并叠灼烧（限频）
 *    - 擦伤：主目标周围 2 格内所有其它存活 Mob 各吃50%
 *
 * 注意：这个类引用了 TACZ 的类，只能在确认 TACZ 已加载后再实例化（见 ImmortalGunnerMod）。
 */
public final class TaczBridge {

    /** 四把差异化栓动狙击。 */
    private static final String RESOLVED_TAG = "ImmortalGunnerResolved";

    /** 单发倍率：先给 1.0，手感不对再调。 */
    private static final double AWM_RATE = 1.0;

    /** 灼烧叠层的内部冷却（毫秒）——防止高射速武器瞬间叠满。 */
    private static final long BURN_STACK_COOLDOWN_MS = 500;

    /** 擦伤：由主动技能「擦伤子弹」装填，命中时对附近另一个敌人造成 50% 伤害。 */
    private static final double GRAZE_RADIUS = GunnerActive.GRAZE_RADIUS;
    private static final double GRAZE_RATE = GunnerActive.GRAZE_RATE;

    private static final Map<UUID, Long> LAST_BURN = new ConcurrentHashMap<>();

    public TaczBridge() {
    }

    @SubscribeEvent
    public void onBulletSpawn(EntityJoinLevelEvent event) {
        if (event.getLevel().m_5776_() || !(event.getEntity() instanceof EntityKineticBullet bullet)
                || !(bullet.m_19749_() instanceof Player player)) return;
        ItemStack gun = player.m_21205_();
        if (GunProgression.isGun(gun)
                && bullet.getGunId().equals(IGun.getIGunOrNull(gun).getGunId(gun))) {
            net.minecraft.nbt.CompoundTag tag = ((IForgeEntity) bullet).getPersistentData();
            net.minecraft.nbt.CompoundTag gunTag = gun.m_41784_();
            if (!gunTag.m_128441_("ImmortalGunnerIdentity")) {
                gunTag.m_128359_("ImmortalGunnerIdentity", UUID.randomUUID().toString());
            }
            tag.m_128359_("ImmortalGunnerIdentity", gunTag.m_128461_("ImmortalGunnerIdentity"));
            ImmortalDamageSystem.refreshWeaponStates(player);
            GunAttackBonus.ensureActive(player, GunAttackBonus.baseAttackFor(bullet.getGunId().toString())
                    * GunProgression.attackMultiplier(gun));
            tag.m_128347_("ImmortalGunPanelAttack", player.m_21133_(
                    com.tearhpi.immortal.attribute.ModAttributes.IMMORTAL_ATTACK_DAMAGE.get()));
            tag.m_128365_("ImmortalGunShotStack", gun.m_41739_(new net.minecraft.nbt.CompoundTag()));
            tag.m_128347_("ImmortalGunAttackScale", GunProgression.attackMultiplier(gun));
            tag.m_128347_("ImmortalGunBreakthrough", WeaponBreakthroughProgress.damageMultiplier(gun));
            GunTreasureStats.Bonus bonus = player instanceof ServerPlayer sp
                    ? GunTreasureStats.forHeldGun(sp, gun) : GunTreasureStats.NONE;
            tag.m_128347_("ImmortalGunTreasureDamage", bonus.damage());
            tag.m_128347_("ImmortalGunTreasureHeadshot", bonus.headshot());

        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onGunHit(EntityHurtByGunEvent.Pre event) {
        try {
            if (event.getLogicalSide() != LogicalSide.SERVER) {
                return;
            }

            LivingEntity attacker = event.getAttacker();
            Entity hurt = event.getHurtEntity();
            if (!(attacker instanceof Player player) || !(hurt instanceof Mob target)) {
                return;
            }
            if (!target.m_6084_()) {
                return;
            }

            String gunId = String.valueOf(event.getGunId());
            Entity bullet = event.getBullet();
            net.minecraft.nbt.CompoundTag shotTag = bullet == null ? null : ((IForgeEntity) bullet).getPersistentData();
            double treasureHeadshot = shotTag != null && shotTag.m_128441_("ImmortalGunTreasureHeadshot")
                    ? shotTag.m_128459_("ImmortalGunTreasureHeadshot") : 0.0;
            double treasureDamage = shotTag != null && shotTag.m_128441_("ImmortalGunTreasureDamage")
                    ? shotTag.m_128459_("ImmortalGunTreasureDamage") : 0.0;

            // All TACZ guns use Immortal's melee damage pipeline so generic melee bonuses apply.
            event.setCanceled(true);
            if (bullet != null && SniperProfiles.supported(gunId)) {
                // Only custom-sniper interception discards bullets; generic TACZ bullets stay under TACZ ownership.
                if (((IForgeEntity) bullet).getPersistentData().m_128471_(RESOLVED_TAG)) return;
                ((IForgeEntity) bullet).getPersistentData().m_128379_(RESOLVED_TAG, true);
                bullet.m_146870_();
            }

            boolean headshot = event.isHeadShot();
            // Custom sniper bases come from the balance profile. Other TACZ guns keep their native
            // per-shot damage as the Immortal base; normalize headshots before applying the multiplier.
            double nativeBase = SniperProfiles.supported(gunId) ? AWM_RATE
                    : GunAttackBonus.nativeDamageRate(gunId, event.getBaseAmount());
            double headshotMultiplier = headshot
                    ? (SniperProfiles.supported(gunId) ? SniperProfiles.HEADSHOT_MULTIPLIER + treasureHeadshot
                    : event.getHeadshotMultiplier() + treasureHeadshot) : 1.0;
            double rate = nativeBase * headshotMultiplier * (1.0 + treasureDamage);
            // 命中前快照：普通弹物理；已装填的技能弹才是火元素。
            boolean armed = SniperProfiles.supported(gunId) && player instanceof ServerPlayer sp && GunnerActive.isArmed(sp);
            DamageElement element = armed ? DamageElement.FIRE : DamageElement.PHYSICAL;
            double attackScale = shotTag != null && shotTag.m_128441_("ImmortalGunAttackScale")
                    ? shotTag.m_128459_("ImmortalGunAttackScale") : 1.0;
            double breakthrough = shotTag != null && shotTag.m_128441_("ImmortalGunBreakthrough")
                    ? shotTag.m_128459_("ImmortalGunBreakthrough") : 1.0;
            boolean aliveBefore = target.m_6084_();
            net.minecraft.world.phys.Vec3 hitPosition = target.m_20182_();
            DamageContext context;
            if (shotTag != null && shotTag.m_128441_("ImmortalGunPanelAttack")
                    && shotTag.m_128441_("ImmortalGunShotStack")) {
                ItemStack shotStack = ItemStack.m_41712_(shotTag.m_128469_("ImmortalGunShotStack"));
                context = GunDamage.hitSnapshot(player, target, gunId, rate, element, attackScale, breakthrough,
                        shotStack, shotTag.m_128459_("ImmortalGunPanelAttack"));
            } else {
                context = GunDamage.hit(player, target, gunId, rate, element, attackScale, breakthrough);
            }
            if (!GunDamage.confirmedHit(context)) {
                return;
            }

            if (player instanceof ServerPlayer sp && SniperProfiles.supported(gunId)) {
                if (headshot && GunnerTalents.has(sp, GunnerTalents.PRECISION)) {
                    String shotIdentity = shotTag != null && shotTag.m_128441_("ImmortalGunnerIdentity")
                            ? shotTag.m_128461_("ImmortalGunnerIdentity") : null;
                    GunnerAmmo.refund(sp, gunId, shotIdentity);
                }
                // 仅直击导致的击杀触发，不把随后擦伤造成的击杀连锁成黑洞。
                if (aliveBefore && !target.m_6084_() && GunnerTalents.has(sp, GunnerTalents.COLLAPSE)
                        && SummonTargeting.isEnemy(target)) {
                    GunnerBlackHole.trySpawn(sp, hitPosition);
                }
            }
            // 有效命中后才消耗装填；擦伤保持 secondary，不再次触发主命中链。
            if (SniperProfiles.supported(gunId) && armed && GunnerActive.consumeArmed(player)) {
                applyBurning(player, target);
                double radius = player instanceof ServerPlayer sp ? GunnerTalents.grazeRadius(sp) : GRAZE_RADIUS;
                double grazeRate = player instanceof ServerPlayer sp ? GunnerTalents.grazeRate(sp) : GRAZE_RATE;
                List<Mob> grazedTargets = findGrazeTargets(target, radius);
                for (Mob grazed : grazedTargets) {
                    DamageOrigin origin = DamageOrigin.named("擦伤").derived(context);
                    boolean grazedHit = ImmortalDamageSystem.dealSplashDamage(
                            origin, context, player, grazed, element, grazeRate);
                    if (grazedHit) {
                        applyBurning(player, grazed);
                        System.out.println("[immortal-gunner] graze -> " + grazed.m_20148_());
                    }
                }
            }

            System.out.println("[immortal-gunner] " + SniperProfiles.title(gunId) + " hit " + gunId
                    + " attack=" + String.format("%.2f", context.getBaseDamage())
                    + " melee=" + context.isMelee()
                    + " critical=" + context.isCriticalHit()
                    + " element=" + element
                    + " armed=" + armed
                    + " headshot=" + headshot);
        } catch (Throwable t) {
            System.out.println("[immortal-gunner] bridge error: " + t);
            t.printStackTrace();
        }
    }

    private static void applyBurning(Player player, Mob target) {
        long now = System.currentTimeMillis();
        UUID id = target.m_20148_();
        Long last = LAST_BURN.get(id);
        if (last != null && now - last < BURN_STACK_COOLDOWN_MS) {
            return;
        }
        LAST_BURN.put(id, now);
        // Only add a Burning level when hits are spaced out; DebuffApplicator keeps the greater of current and new duration,
        // so rapid continuous hits do not append duration. Stacks are capped by the core DebuffType limit.
        DebuffApplicator.stackOne(target, DebuffType.BURNING, 5, player);
    }

    /** 收集命中点为圆心、半径2格球形范围内的全部其它存活Mob。 */
    private static List<Mob> findGrazeTargets(LivingEntity primary, double r) {
        double x = primary.m_20185_();
        double y = primary.m_20186_();
        double z = primary.m_20189_();
        AABB box = new AABB(x - r, y - r, z - r, x + r, y + r, z + r);

        List<Mob> candidates = primary.m_9236_().m_45976_(Mob.class, box);
        List<Mob> result = new ArrayList<>();
        java.util.Set<UUID> seen = new java.util.HashSet<>();
        for (Mob mob : candidates) {
            if (mob == primary || !mob.m_6084_() || !SummonTargeting.isEnemy(mob)
                    || !seen.add(mob.m_20148_())) {
                continue;
            }
            if (mob.m_20280_(primary) <= r * r) {
                result.add(mob);
            }
        }
        result.sort(java.util.Comparator.comparingDouble(primary::m_20280_));
        return result;
    }
}
