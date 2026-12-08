package com.bluefish.immortalgunner;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;

/** 通过TACZ官方附加弹匣容量规则返弹；不直接改动其它弹药或枪附件数据。 */
public final class GunnerAmmo {
    private GunnerAmmo() {}

    public static boolean refund(ServerPlayer player, String gunId, String shotIdentity) {
        ItemStack stack = player.m_21205_();
        if (!GunProgression.isGun(stack)) return false;
        IGun gun = IGun.getIGunOrNull(stack);
        ResourceLocation heldId = gun == null ? null : gun.getGunId(stack);
        if (heldId == null || !gunId.equals(heldId.toString()) || shotIdentity == null) return false;
        String identity = stack.m_41782_() ? stack.m_41783_().m_128461_("ImmortalGunnerIdentity") : "";
        if (!shotIdentity.equals(identity)) return false;
        try {
            if (!refundStack(player, stack)) return false;
            player.m_150109_().m_6596_();
            player.f_36095_.m_38946_();
            return true;
        } catch (Throwable t) {
            System.err.println("[immortal-gunner] ammo refund failed: " + t);
            return false;
        }
    }

    /** 共享纯物品路径，供真实引擎内存回归核对返弹与满弹匣边界。 */
    static boolean refundStack(ServerPlayer player, ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return false;
        GunData data = TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).map(CommonGunIndex::getGunData).orElse(null);
        if (data == null) return false;
        int capacity = GunTreasureStats.capacity(stack, data, player);
        int current = gun.getCurrentAmmoCount(stack);
        if (capacity <= 0 || current >= capacity) return false;
        gun.setCurrentAmmoCount(stack, current + 1);
        return true;
    }
}
