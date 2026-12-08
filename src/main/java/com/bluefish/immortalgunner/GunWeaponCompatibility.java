package com.bluefish.immortalgunner;

import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import java.util.Set;

/** Core held-weapon treasure semantics, using the gun stack's effective rarity. */
public final class GunWeaponCompatibility {
    private GunWeaponCompatibility() {}

    public static double heldAttackBonus(Set<Integer> owned, ImmortalRarity rarity) {
        if (owned.contains(73) && rarity.index() >= ImmortalRarity.LEGENDARY.index()) return 50.0;
        if (owned.contains(71) && (rarity == ImmortalRarity.COMMON || rarity == ImmortalRarity.UNCOMMON)) return 4.0;
        if (owned.contains(72) && (rarity == ImmortalRarity.RARE || rarity == ImmortalRarity.DIVINE)) return 16.0;
        return 0.0;
    }
}
