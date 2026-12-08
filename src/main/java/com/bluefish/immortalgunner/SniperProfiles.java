package com.bluefish.immortalgunner;

import java.util.List;

/** 四把狙击的统一平衡表；数值按同品质比较，不自动按层增长。 */
public final class SniperProfiles {
    public record Profile(String id, String title, boolean light, double attack,
                          double rpm, double boltSeconds, double reloadSpeed, double movePenalty,
                          double aimingPenalty, double reloadPenalty) {}
    public static final double HEADSHOT_MULTIPLIER = 2.0;
    public static final List<Profile> ALL = List.of(
            new Profile("tacz:kar98", "Kar98K", true, 18.0, 320.0, 0.52, 1.50, 0.02, 0.06, 0.04),
            new Profile("tacz:m700", "M700", true, 22.0, 285.0, 0.58, 1.40, 0.03, 0.09, 0.06),
            new Profile("tacz:ai_awp", "AWP", false, 30.0, 205.0, 0.78, 1.15, 0.06, 0.15, 0.09),
            new Profile("tacz:m95", "M95", false, 42.0, 180.0, 1.20, 1.10, 0.09, 0.18, 0.12));
    private SniperProfiles() {}
    public static Profile find(String id) {
        return ALL.stream().filter(profile -> profile.id().equals(id)).findFirst().orElse(null);
    }
    public static boolean supported(String id) { return find(id) != null; }
    public static String title(String id) { Profile p = find(id); return p == null ? id : p.title(); }
    public static boolean supportedStack(net.minecraft.world.item.ItemStack stack) {
        com.tacz.guns.api.item.IGun gun = com.tacz.guns.api.item.IGun.getIGunOrNull(stack);
        return gun != null && supported(gun.getGunId(stack).toString());
    }
}
