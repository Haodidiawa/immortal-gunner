package com.bluefish.immortalgunner;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.Set;

/** 同类内部加算、仅本批收藏品封顶。 */
public final class GunTreasureStats {
    public record Bonus(double headshot, double reload, double capacity, double damage, double bolt, double rpm) {}
    public static final Bonus NONE = new Bonus(0,0,0,0,0,0);
    private GunTreasureStats() {}
    public static Bonus fromIds(Set<Integer> ids) {
        double h=0,r=0,c=0,d=0,b=0,f=0;
        if(ids.contains(21001))h+=.08;
        if(ids.contains(21002))r+=.08;
        if(ids.contains(21003))c+=.05;
        if(ids.contains(21004))d+=.04;
        if(ids.contains(21005))b+=.05;
        if(ids.contains(21006))f+=.06;
        if(ids.contains(21007)){r+=.12;c+=.06;}
        if(ids.contains(21008)){h+=.12;d+=.06;}
        if(ids.contains(21009)){r+=.16;b+=.10;f+=.08;}
        if(ids.contains(21010)){h+=.18;c+=.10;d+=.08;}
        if(ids.contains(21011)){r+=.20;c+=.12;b+=.12;f+=.10;}
        if(ids.contains(21012)){h+=.22;r+=.20;d+=.10;f+=.10;}
        return new Bonus(Math.min(.75,h),Math.min(.50,r),Math.min(.40,c),Math.min(.40,d),Math.min(.50,b),Math.min(.30,f));
    }
    public static Bonus forEntity(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player)) {
            if (entity != null && entity.m_9236_().m_5776_()) return clientBonus();
            return NONE;
        }
        return forHeldGun(player, player.m_21205_());
    }
    /** Bonuses are scoped to the actual held TACZ gun stack, never to a melee weapon or another slot. */
    public static Bonus forHeldGun(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || !GunProgression.isGun(stack) || !player.m_21205_().equals(stack)) return NONE;
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (int id : com.tearhpi.immortal.treasure.TreasureService.acquiredIds(player))
            if (id >= GunTreasureItems.FIRST_ID && id <= GunTreasureItems.LAST_ID) ids.add(id);
        return fromIds(ids);
    }
    public static Bonus clientBonus() {
        return fromIds(com.tearhpi.immortal.client.treasure.ClientTreasureCache.snapshot());
    }
    public static double headshotMultiplier(){return 2.0 + clientBonus().headshot();}
    public static double headshotMultiplier(ServerPlayer player, ItemStack stack){return 2.0 + forHeldGun(player, stack).headshot();}
    public static int capacity(int base, double bonus) {
        return Math.max(0,(int)Math.min(Integer.MAX_VALUE,Math.floor(base*(1.0+Math.max(0,Math.min(.4,bonus)))+1e-9)));
    }
    public static int capacity(ItemStack stack, com.tacz.guns.resource.pojo.data.gun.GunData data, LivingEntity owner) {
        double bonus = owner instanceof ServerPlayer player ? forHeldGun(player, stack).capacity() : 0.0;
        return capacity(com.tacz.guns.util.AttachmentDataUtils.getAmmoCountWithAttachment(stack,data), bonus);
    }
}
