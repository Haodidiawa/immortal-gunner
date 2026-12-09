package com.bluefish.immortalgunner;

import com.tearhpi.immortal.effect.DebuffSystem;
import com.tearhpi.immortal.summon.SummonTargeting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 枪手专属被动「击杀黑洞」的服务器端效果实体（纯状态，无真实世界实体）。
 * 调用方只应在已确认的枪械直击击杀后调用trySpawn；本类内部独立进行20% roll。
 */
public final class GunnerBlackHole {
    public static final double RADIUS = 6.0;
    public static final int DURATION_TICKS = 40;
    private static final double MAX_PULL_PER_TICK = 0.085;
    private static final double MAX_INWARD_SPEED = 0.20;
    private static final int PARTICLE_INTERVAL = 2;

    private static final Map<UUID, Well> ACTIVE = new HashMap<>();

    public GunnerBlackHole() {
    }

    /** 击杀位置按服务端维度定位；每玩家至多一处，新触发成功时替换旧黑洞。 */
    public static void trySpawn(ServerPlayer player, Vec3 deathPosition) {
        if (player == null || !player.m_6084_() || !(player.m_9236_() instanceof ServerLevel level)
                || deathPosition == null || !Double.isFinite(deathPosition.f_82479_)
                || !Double.isFinite(deathPosition.f_82480_) || !Double.isFinite(deathPosition.f_82481_)) {
            return;
        }
        if (player.m_217043_().m_188500_() >= 0.20) {
            return;
        }
        UUID owner = player.m_20148_();
        long startTick = level.m_7654_().m_129921_();
        ACTIVE.put(owner, new Well(level, deathPosition, startTick));
        particles(level, deathPosition, 0, RADIUS);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        long now = server.m_129921_();
        Iterator<Map.Entry<UUID, Well>> iterator = ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Well> entry = iterator.next();
            Well well = entry.getValue();
            long age = now - well.startTick;
            if (age < 0 || age >= DURATION_TICKS || !well.level.m_7654_().equals(server)) {
                iterator.remove();
                continue;
            }

            double progress = (double) age / (double) DURATION_TICKS;
            // 先渐强、后渐弱：0秒与2秒强度为零，1秒附近最强。
            double envelope = 1.0 - Math.abs(progress * 2.0 - 1.0);
            if (envelope > 0.0) {
                pullEnemies(well, envelope);
            }
            if (age % PARTICLE_INTERVAL == 0) {
                particles(well.level, well.position, age, RADIUS);
            }
        }
    }

    private static void pullEnemies(Well well, double envelope) {
        double radius = RADIUS;
        AABB bounds = new AABB(
                well.position.f_82479_ - radius, well.position.f_82480_ - radius, well.position.f_82481_ - radius,
                well.position.f_82479_ + radius, well.position.f_82480_ + radius, well.position.f_82481_ + radius);
        for (Mob mob : well.level.m_6443_(Mob.class, bounds, GunnerBlackHole::validEnemy)) {
            Vec3 delta = well.position.m_82546_(mob.m_20182_());
            double distanceSqr = delta.m_82553_();
            if (distanceSqr < 1.0e-6 || distanceSqr > radius * radius) {
                continue;
            }

            double distance = Math.sqrt(distanceSqr);
            double radial = Math.max(0.0, 1.0 - distance / radius);
            double resistance = mob.m_21133_(Attributes.f_22278_);
            double susceptibility = Math.max(0.0, 1.0 - Math.min(1.0, resistance));
            double strength = MAX_PULL_PER_TICK * envelope * radial * susceptibility;
            if (!(strength > 0.0) || !Double.isFinite(strength)) {
                continue;
            }

            // 设置有上限的朝心速度分量，不重置无敌/受击状态，也不主动改导航或免控属性。
            Vec3 direction = delta.m_82541_();
            Vec3 velocity = mob.m_20184_();
            double inward = velocity.m_82526_(direction);
            double desired = Math.min(MAX_INWARD_SPEED, MAX_INWARD_SPEED * envelope * radial * susceptibility);
            if (inward < desired) {
                mob.m_20256_(velocity.m_82549_(direction.m_82490_(Math.min(desired - inward, MAX_PULL_PER_TICK))));
            }
            mob.f_19789_ = 0.0F;
        }
    }

    private static boolean validEnemy(Mob mob) {
        return mob != null && mob.m_6084_() && !mob.m_213877_()
                && !DebuffSystem.isBoss(mob) && SummonTargeting.isEnemy(mob);
    }

    private static void particles(ServerLevel level, Vec3 center, long age, double radius) {
        // Server broadcasts vanilla particles: visible to nearby players, no client-only classes or assets.
        double phase = age * 0.24;
        double fade = Math.min(1.0, Math.max(0.0, (DURATION_TICKS - age) / 10.0));
        double ring = (0.65 + 0.35 * Math.sin(age * Math.PI / DURATION_TICKS)) * fade;
        // Dense rotating accretion ring; two tilted arcs give the center a spherical silhouette.
        for (int i = 0; i < 16; i++) {
            double angle = phase + i * Math.PI * 2.0 / 16;
            double x = Math.cos(angle) * ring;
            double z = Math.sin(angle) * ring;
            level.m_8767_(ParticleTypes.f_123810_, center.f_82479_ + x,
                    center.f_82480_ + 0.65 + Math.sin(angle) * 0.28, center.f_82481_ + z,
                    1, 0, 0, 0, 0);
        }
        // Three spiral arms contract from the pull radius toward the core over a half-second cycle.
        double contraction = 1.0 - (age % 12) / 12.0;
        for (int arm = 0; arm < 3; arm++) {
            for (int step = 0; step < 4; step++) {
                double r = (0.3 + (radius - 0.3) * contraction) * (1.0 - step * 0.18);
                double angle = -phase + arm * Math.PI * 2.0 / 3 + step * 0.45;
                level.m_8767_(ParticleTypes.f_123810_, center.f_82479_ + Math.cos(angle) * r,
                        center.f_82480_ + 0.2 + step * 0.08, center.f_82481_ + Math.sin(angle) * r,
                        1, 0, 0, 0, 0);
            }
        }
        // Sparse ground outline communicates the actual six-block gameplay radius.
        if (age % 8 == 0) {
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI * 2.0 / 24 + phase * 0.1;
                level.m_8767_(ParticleTypes.f_123810_, center.f_82479_ + Math.cos(angle) * radius,
                        center.f_82480_ + 0.08, center.f_82481_ + Math.sin(angle) * radius,
                        1, 0, 0, 0, 0);
            }
        }
        level.m_8767_(ParticleTypes.f_123815_, center.f_82479_, center.f_82480_ + 0.65, center.f_82481_,
                3, 0.12 * fade, 0.18 * fade, 0.12 * fade, 0.01);
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    private record Well(ServerLevel level, Vec3 position, long startTick) {
    }
}
