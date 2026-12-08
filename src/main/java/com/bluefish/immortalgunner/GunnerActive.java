package com.bluefish.immortalgunner;

import com.tearhpi.immortal.profession.ProfessionService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 烈焰狙击手主动技能「擦伤子弹」。
 *
 * 机制照抄永生的剑术师（SwordsmanActive）：
 *  - 充能次数与冷却都写进玩家的存档数据（ProfessionService.data），重进游戏不丢；
 *  - 最多 5 层，每 8 秒回 1 层（各自排队，用一发扣一层）；
 *  - 按技能键（默认 V）装填下一发子弹，命中时对主目标周围 2 格内的所有其他敌人造成 50% 擦伤。
 *
 * 存档键：
 *  - GunnerCharges   int   当前层数
 *  - GunnerRecharge  long  下一层就绪的时间戳（毫秒）
 *  - GunnerArmed     bool  下一发是否已装填
 */
public final class GunnerActive {

    public static final int MAX_CHARGES = 5;
    public static final long RECHARGE_MS = 8_000L;

    public static final double GRAZE_RADIUS = 4.0;
    public static final double GRAZE_RATE = 0.5;
    public static final long LAST_STAND_COOLDOWN_MS = 60_000L;
    public static final double LAST_STAND_TRIGGER_RATIO = 0.50;
    public static final double LAST_STAND_HEALTH_BONUS = 500.0;
    public static final float LAST_STAND_HEAL_RATIO = 0.20F;
    private static final String LAST_STAND_READY_AT = "GunnerLastStandReadyAt";
    private static final String LAST_STAND_SPEED_UNTIL = "GunnerLastStandSpeedUntil";
    private static final java.util.UUID LAST_STAND_SPEED_ID = java.util.UUID.fromString("55c468de-a530-4540-8853-67a111921030");

    public GunnerActive() {
    }

    private static CompoundTag data(ServerPlayer player) {
        return ProfessionService.data(player);
    }

    /** 按当前时间把该回的层数补上，并写回存档。 */
    private static int settle(ServerPlayer player) {
        CompoundTag d = data(player);
        if (d == null) {
            return 0;
        }
        int charges = d.m_128441_("GunnerCharges")
                ? Math.max(0, Math.min(MAX_CHARGES, d.m_128451_("GunnerCharges")))
                : MAX_CHARGES;
        long nextAt = d.m_128454_("GunnerRecharge");
        long now = System.currentTimeMillis();

        if (charges >= MAX_CHARGES) {
            nextAt = 0L;
        } else {
            if (nextAt <= 0L) {
                nextAt = now + RECHARGE_MS;
            }
            while (charges < MAX_CHARGES && now >= nextAt) {
                charges++;
                nextAt += RECHARGE_MS;
            }
            if (charges >= MAX_CHARGES) {
                nextAt = 0L;
            }
        }

        d.m_128405_("GunnerCharges", charges);
        d.m_128356_("GunnerRecharge", nextAt);
        return charges;
    }

    public static int charges(ServerPlayer player) {
        return settle(player);
    }

    /** HUD 用：还剩多少 tick 回下一层（客户端会 /20 显示秒）。 */
    public static long remainingTicks(ServerPlayer player) {
        CompoundTag d = data(player);
        if (d == null) {
            return 0L;
        }
        int charges = settle(player);
        if (charges >= MAX_CHARGES) {
            return 0L;
        }
        long nextAt = d.m_128454_("GunnerRecharge");
        long ms = Math.max(0L, nextAt - System.currentTimeMillis());
        return Math.max(1L, ms / 50L);
    }

    public static boolean isArmed(ServerPlayer player) {
        CompoundTag d = data(player);
        return d != null && d.m_128471_("GunnerArmed");
    }

    public static boolean triggerLastStand(ServerPlayer player) {
        CompoundTag d = data(player);
        if (d == null || !player.m_6084_()
                || !GunnerProfessionInstaller.isGunner(ProfessionService.profession(player))) return false;
        long now = System.currentTimeMillis();
        float health = player.m_21223_();
        float maxHealth = player.m_21233_();
        if (!lastStandReady(health, maxHealth, now, d.m_128454_(LAST_STAND_READY_AT))) return false;
        d.m_128356_(LAST_STAND_READY_AT, now + LAST_STAND_COOLDOWN_MS);
        d.m_128356_(LAST_STAND_SPEED_UNTIL, now + 3_000L);
        player.m_21153_(Math.min(maxHealth, health + maxHealth * LAST_STAND_HEAL_RATIO));
        ProfessionService.sync(player);
        net.minecraft.world.entity.ai.attributes.AttributeInstance speed = player.m_21051_(net.minecraft.world.entity.ai.attributes.Attributes.f_22279_);
        if (speed != null) {
            if (speed.m_22111_(LAST_STAND_SPEED_ID) != null) speed.m_22120_(LAST_STAND_SPEED_ID);
            speed.m_22118_(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    LAST_STAND_SPEED_ID, "immortal_gunner:last_stand_speed", 1.0,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        return true;
    }

    private static void updateLastStandSpeed(ServerPlayer player) {
        CompoundTag d = data(player);
        if (d != null && player.m_6084_() && GunnerProfessionInstaller.isGunner(ProfessionService.profession(player))
                && System.currentTimeMillis() < d.m_128454_(LAST_STAND_SPEED_UNTIL)) return;
        net.minecraft.world.entity.ai.attributes.AttributeInstance speed = player.m_21051_(net.minecraft.world.entity.ai.attributes.Attributes.f_22279_);
        if (speed != null && speed.m_22111_(LAST_STAND_SPEED_ID) != null) speed.m_22120_(LAST_STAND_SPEED_ID);
    }

    /** 技能键触发（由 ProfessionActive 的 mixin 调进来）。 */
    public static boolean cast(ServerPlayer player) {
        if (!player.m_6084_() || player.m_5833_()) {
            return false;
        }
        CompoundTag d = data(player);
        if (d == null) {
            return false;
        }
        if (d.m_128471_("GunnerArmed")) {
            message(player, "擦伤子弹已装填");
            return false;
        }
        int charges = settle(player);
        if (charges <= 0) {
            message(player, "擦伤子弹:充能不足");
            return false;
        }

        d.m_128405_("GunnerCharges", charges - 1);
        if (d.m_128454_("GunnerRecharge") <= 0L) {
            d.m_128356_("GunnerRecharge", System.currentTimeMillis() + RECHARGE_MS);
        }
        d.m_128379_("GunnerArmed", true);
        ProfessionService.sync(player);
        message(player, "擦伤子弹已装填(" + (charges - 1) + "/" + MAX_CHARGES + ")");
        System.out.println("[immortal-gunner] cast ok, charges=" + (charges - 1));
        return true;
    }

    /** 命中时调用：这一发是否带擦伤。 */
    public static boolean consumeArmed(Player player) {
        if (!(player instanceof ServerPlayer sp)) {
            return false;
        }
        CompoundTag d = data(sp);
        if (d == null || !d.m_128471_("GunnerArmed")) {
            return false;
        }
        d.m_128379_("GunnerArmed", false);
        return true;
    }

    public static boolean lastStandReady(double health, double maximum, long now, long readyAt) {
        return Double.isFinite(health) && Double.isFinite(maximum) && health > 0 && maximum > 0
                && health / maximum < LAST_STAND_TRIGGER_RATIO && now >= readyAt;
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (event.player instanceof ServerPlayer sp && !sp.m_9236_().m_5776_()) {
            settle(sp);
            updateLastStandSpeed(sp);
            triggerLastStand(sp);
        }
    }

    /** 由 ProfessionService.snapshot 的 mixin 调用，把充能写进同步给客户端的 view。 */
    public static void snapshot(ServerPlayer player, CompoundTag view) {
        int charges = settle(player);
        long cooldownTicks = charges >= MAX_CHARGES ? 0L : remainingTicks(player);
        view.m_128405_("GunnerCharges", charges);
        view.m_128356_("GunnerCooldown", cooldownTicks);
        view.m_128379_("GunnerArmed", isArmed(player));
    }

    private static void message(ServerPlayer player, String text) {
        try {
            ProfessionService.talentMessage(player, text);
        } catch (Throwable t) {
            System.out.println("[immortal-gunner] " + text);
        }
    }
}
