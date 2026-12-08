package com.bluefish.immortalgunner;

import com.tearhpi.immortal.attribute.ModAttributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 给"开枪的人"临时补一份攻击力。
 *
 * 为什么需要：
 *  - 永生的攻击力来自【武器】的属性修正（WeaponItem 那一套），TACZ 的枪不是永生武器
 *    → immortal:attack_damage 一直是 0 → 子弹 0 伤害，灼烧 DOT（读 owner 攻击力）也是 0。
 *  - 所以按枪种给一个"基础攻击力"，再跟着层数缩放（敌人的血量也是按层数涨的）。
 *
 * 缩放：敌人血量 = base × 2.7^(layer-1)（见 EnemyLayerScaling / DifficultyProfile），
 * 枪如果固定攻击力，后期一定打不动，所以这里也用同一条曲线。
 *
 * 坑：永生自己的 WitheredShadowAttributeMixin 改过 AttributeInstance，
 * hasModifier(UUID) 不可靠 → 重复 add 会抛 "Modifier is already applied on this attribute!"。
 * 所以用本地状态记录"我加了什么值"，add/remove 都包 try/catch。
 */
public final class GunAttackBonus {

    private static final UUID MODIFIER_ID = UUID.fromString("6f1c2a44-9d3b-4a1e-8c77-2b0f5d9e1a30");
    private static final String MODIFIER_NAME = "immortal_gunner:gun_attack";
    private static final long ACTIVE_MS = 15_000L;

    private static final Map<UUID, Long> LAST_SHOT = new ConcurrentHashMap<>();
    /** 当前实际挂着的修正值（玩家 UUID → 数值）。 */
    private static final Map<UUID, Double> APPLIED = new ConcurrentHashMap<>();
    /** 这次开枪想要的修正值。 */
    private static final Map<UUID, Double> WANTED = new ConcurrentHashMap<>();

    public GunAttackBonus() {
    }

    /** 按枪种给基础攻击力，再按"层数"缩放。 */
    public static double baseAttackFor(String gunId) {
        SniperProfiles.Profile sniper = SniperProfiles.find(gunId);
        if (sniper != null) return sniper.attack();
        String id = gunId.toLowerCase();
        double base;
        if (id.contains("awp")) {
            base = 300.0;
        } else if (id.contains("m249")) {
            base = 60.0;
        } else if (id.contains("hk416")) {
            base = 45.0;
        } else if (id.contains("glock")) {
            base = 30.0;
        } else if (id.contains("aa12") || id.contains("saiga")) {
            base = 35.0;
        } else {
            base = 40.0;
        }
        return base;
    }

    /** Convert TACZ's native per-shot damage into the multiplier used by Immortal's attack panel. */
    public static double nativeDamageRate(String gunId, double nativeDamage) {
        double basis = baseAttackFor(gunId);
        if (!Double.isFinite(nativeDamage) || nativeDamage <= 0.0 || !Double.isFinite(basis) || basis <= 0.0) return 0.0;
        return nativeDamage / basis;
    }

    /**
     * 枪械基础攻击固定按型号/基础品质给定；不再按主层自动指数补攻。
     * 高层成长由枪械品质、突破、锻造和玩家已选的元素/天赋/藏品构筑承担。
     */

    /** 由 TaczBridge 在每次命中时调用：命中当帧就把修正挂上（否则第一发 attack 还是 0）。 */
    public static void ensureActive(Player player, double amount) {
        UUID id = player.m_20148_();
        LAST_SHOT.put(id, System.currentTimeMillis());
        WANTED.put(id, amount);
        sync(player, id, amount);
    }

    @SubscribeEvent
    public void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getSlot() == EquipmentSlot.MAINHAND && event.getEntity() instanceof Player player
                && !player.m_9236_().m_5776_()) {
            remove(player, player.m_20148_());
            LAST_SHOT.remove(player.m_20148_());
            WANTED.remove(player.m_20148_());
        }
    }

    public static void releaseUnlessHolding(Player player, String expectedGunId, double expectedProgression) {
        net.minecraft.world.item.ItemStack held = player.m_21205_();
        if (!GunProgression.isGun(held)
                || !expectedGunId.equals(com.tacz.guns.api.item.IGun.getIGunOrNull(held).getGunId(held).toString())
                || Math.abs(GunProgression.attackMultiplier(held) - expectedProgression) > 1.0e-9) {
            remove(player, player.m_20148_());
            LAST_SHOT.remove(player.m_20148_());
            WANTED.remove(player.m_20148_());
        }
    }

    public static void releaseIfNotHoldingGun(Player player) {
        if (!GunProgression.isGun(player.m_21205_())) {
            remove(player, player.m_20148_());
            LAST_SHOT.remove(player.m_20148_());
            WANTED.remove(player.m_20148_());
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        if (player == null || player.m_9236_().m_5776_()) {
            return;
        }

        releaseIfNotHoldingGun(player);
        UUID id = player.m_20148_();
        Long last = LAST_SHOT.get(id);
        boolean active = last != null && System.currentTimeMillis() - last < ACTIVE_MS;

        if (active) {
            Double wanted = WANTED.get(id);
            if (wanted != null) {
                sync(player, id, wanted);
            }
        } else if (APPLIED.containsKey(id)) {
            remove(player, id);
            WANTED.remove(id);
            LAST_SHOT.remove(id);
        }
    }

    private static void sync(Player player, UUID id, double amount) {
        syncAttribute(player.m_21051_(ModAttributes.IMMORTAL_ATTACK_DAMAGE.get()), id, amount);
    }

    static void syncAttribute(AttributeInstance instance, UUID id, double amount) {
        if (instance == null) return;
        // Core resets, death and clone events can remove the actual modifier without updating our map.
        // Inspect the entity's attribute, not the UUID-only cache (which can belong to the old entity).
        AttributeModifier actual = instance.m_22111_(MODIFIER_ID);
        if (actual != null && Math.abs(actual.m_22218_() - amount) < 0.0001
                && actual.m_22217_() == AttributeModifier.Operation.ADDITION) {
            APPLIED.put(id, amount);
            return;
        }
        if (actual != null) instance.m_22120_(MODIFIER_ID);
        APPLIED.remove(id);
        try {
            instance.m_22118_(new AttributeModifier(
                    MODIFIER_ID,
                    MODIFIER_NAME,
                    amount,
                    AttributeModifier.Operation.ADDITION
            ));
            APPLIED.put(id, amount);
        } catch (IllegalArgumentException already) {
            try {
                instance.m_22120_(MODIFIER_ID);
                instance.m_22118_(new AttributeModifier(
                        MODIFIER_ID,
                        MODIFIER_NAME,
                        amount,
                        AttributeModifier.Operation.ADDITION
                ));
                APPLIED.put(id, amount);
            } catch (Throwable t) {
                System.out.println("[immortal-gunner] re-apply gun attack failed: " + t);
            }
        } catch (Throwable t) {
            System.out.println("[immortal-gunner] apply gun attack failed: " + t);
        }
    }

    private static void remove(Player player, UUID id) {
        AttributeInstance instance = player.m_21051_(ModAttributes.IMMORTAL_ATTACK_DAMAGE.get());
        if (instance != null) {
            try {
                instance.m_22120_(MODIFIER_ID);
            } catch (Throwable t) {
                System.out.println("[immortal-gunner] remove gun attack failed: " + t);
            }
        }
        APPLIED.remove(id);
    }
}
