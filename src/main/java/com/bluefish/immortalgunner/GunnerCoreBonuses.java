package com.bluefish.immortalgunner;

import com.tearhpi.immortal.attribute.ModAttributes;
import com.tearhpi.immortal.profession.ProfessionService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

/** Persistent class bonuses for the sniper profession; re-applied after login/attribute rebuilds. */
public final class GunnerCoreBonuses {
    private static final UUID MOVE = UUID.fromString("b836d5be-5a5e-4318-b119-4d33a4e24030");
    private static final UUID DEFENSE = UUID.fromString("cb11e7cf-8f44-43df-bf27-b598cf274030");

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.m_9236_().m_5776_()) return;
        boolean gunner = GunnerProfessionInstaller.isGunner(ProfessionService.profession(player));
        apply(player.m_21051_(Attributes.f_22279_), MOVE, "immortal_gunner:core_speed", gunner ? 0.20 : null);
        apply(player.m_21051_(ModAttributes.IMMORTAL_DEFENSE.get()), DEFENSE, "immortal_gunner:core_defense", gunner ? 500.0 : null);
    }

    private static void apply(AttributeInstance instance, UUID id, String name, Double value) {
        if (instance == null) return;
        AttributeModifier current = instance.m_22111_(id);
        if (value == null) {
            if (current != null) instance.m_22120_(id);
        } else if (current == null || Math.abs(current.m_22218_() - value) > 1.0e-9
                || current.m_22217_() != (id.equals(MOVE) ? AttributeModifier.Operation.MULTIPLY_TOTAL : AttributeModifier.Operation.ADDITION)) {
            if (current != null) instance.m_22120_(id);
            instance.m_22118_(new AttributeModifier(id, name, value, id.equals(MOVE)
                    ? AttributeModifier.Operation.MULTIPLY_TOTAL : AttributeModifier.Operation.ADDITION));
        }
    }
}
