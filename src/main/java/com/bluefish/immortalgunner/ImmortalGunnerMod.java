package com.bluefish.immortalgunner;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.common.Mod;

/**
 * PoC 的 Forge 入口。
 *
 * 注意：FML 是用【无参构造器】实例化 mod 主类的（写成 (IEventBus) 会 NoSuchMethodException）。
 *
 * - 职业注入：ProfessionMixin 的 &lt;clinit&gt; TAIL 负责，这里再调一次兜底；
 * - TACZ 桥：只有在 TACZ 已加载时才反射实例化 TaczBridge 并注册，
 *   这样没装 TACZ 的玩家也不会因为 NoClassDefFoundError 崩掉。
 */
@Mod(ImmortalGunnerMod.MOD_ID)
public final class ImmortalGunnerMod {

    public static final String MOD_ID = "immortal_gunner";

    public ImmortalGunnerMod() {
        GunnerProfessionInstaller.install();
        GunTreasureItems.register(FMLJavaModLoadingContext.get().getModEventBus());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new GunnerCoreBonuses());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new GunnerBlackHole());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new GunAttackBonus());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new GunnerActive());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new GunProgressionEvents());
        if (Boolean.getBoolean("immortalgunner.progressionSelfTest")) {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new GunProgressionSelfTest());
        }

        if (ModList.get().isLoaded("tacz")) {
            GunnerStartingLoadout.register();
            try {
                Object bridge = Class.forName("com.bluefish.immortalgunner.TaczBridge")
                        .getDeclaredConstructor()
                        .newInstance();
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(bridge);
                System.out.println("[immortal-gunner] TACZ bridge registered");
            } catch (Throwable t) {
                System.out.println("[immortal-gunner] TACZ bridge failed: " + t);
            }
        } else {
            System.out.println("[immortal-gunner] TACZ not installed, bridge skipped");
        }
    }
}
