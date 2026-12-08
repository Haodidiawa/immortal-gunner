package com.bluefish.immortalgunner;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.util.AttachmentDataUtils;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.item.forging.ForgeAffix;
import com.tearhpi.immortal.item.forging.WeaponForging;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import com.tearhpi.immortal.item.weapon.WeaponBreakthroughProgress;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 枪械保留 TACZ Item 类型，仅把永生锻造产生的附加属性并入主手属性。
 * 枪基础攻击由 GunAttackBonus/GunProgression 处理，这里不重复添加。
 * 由入口类注册到 Forge EVENT_BUS，不使用自动订阅，避免重复注册。
 */
public final class GunProgressionEvents {
    @SubscribeEvent
    public void attributes(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (event.getSlotType() != EquipmentSlot.MAINHAND || !GunProgression.isGun(stack)) {
            return;
        }

        // 空 base 只生成锻造附加项；保留 event 中 TACZ 和其它模组的已有修正。
        Multimap<Attribute, AttributeModifier> forged = WeaponForging.modifiers(
                EquipmentSlot.MAINHAND, stack, ImmutableMultimap.of());
        for (Map.Entry<Attribute, AttributeModifier> entry : forged.entries()) {
            event.addModifier(entry.getKey(), entry.getValue());
        }
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        appendTooltip(event.getItemStack(), event.getToolTip());
    }

    /** 普通Forge提示及永生自定义悬停框共享相同数值源。 */
    public static void appendTooltip(ItemStack stack, List<Component> lines) {
        if (!GunProgression.isGun(stack)) return;
        ImmortalRarity rarity = SelfBreakthroughProgress.rarity(stack);
        lines.add(Component.m_237113_("永生品质：").m_7220_(rarity.displayComponent()));
        lines.add(Component.m_237113_("升阶次数：" + SelfBreakthroughProgress.stars(stack)
                + "；基础攻击倍率 ×" + String.format(Locale.ROOT, "%.3f", GunProgression.attackMultiplier(stack)))
                .m_130940_(ChatFormatting.GRAY));

        IGun gun = IGun.getIGunOrNull(stack);
        SniperProfiles.Profile profile = gun == null ? null : SniperProfiles.find(gun.getGunId(stack).toString());
        if (profile != null) {
            double stackAttack = profile.attack() * GunProgression.attackMultiplier(stack);
            lines.add(Component.m_237113_("狙击类型：" + (profile.light() ? "轻型狙击枪" : "重型狙击枪"))
                    .m_130940_(ChatFormatting.GOLD));
            lines.add(Component.m_237113_("当前枪械攻击：" + String.format(Locale.ROOT, "%.2f", stackAttack)
                    + "（含升阶/锻造，不含玩家构筑与突破乘区）")
                    .m_130940_(ChatFormatting.GRAY));
            lines.add(Component.m_237113_("突破独立倍率：×"
                    + String.format(Locale.ROOT, "%.3f", WeaponBreakthroughProgress.damageMultiplier(stack)))
                    .m_130940_(ChatFormatting.GRAY));
            GunTreasureStats.Bonus treasure = GunTreasureStats.clientBonus();
            lines.add(Component.m_237113_("爆头倍率增量：+" + String.format(Locale.ROOT, "%.2f", treasure.headshot())
                    + "；枪伤 +" + String.format(Locale.ROOT, "%.0f%%", treasure.damage() * 100.0)
                    + "；弹容 +" + String.format(Locale.ROOT, "%.0f%%", treasure.capacity() * 100.0))
                    .m_130940_(ChatFormatting.GRAY));
            lines.add(Component.m_237113_("拉栓目标周期：" + String.format(Locale.ROOT, "%.2f秒", profile.boltSeconds())
                    + "；换弹速度：×" + String.format(Locale.ROOT, "%.2f", profile.reloadSpeed()))
                    .m_130940_(ChatFormatting.GRAY));
            double adsPenalty = profile.movePenalty() + profile.aimingPenalty();
            double reloadPenalty = profile.movePenalty() + profile.reloadPenalty();
            lines.add(Component.m_237113_(String.format(Locale.ROOT,
                    "枪械移速减益（持枪/开镜/换弹）：-%.0f%% / -%.0f%% / -%.0f%%",
                    profile.movePenalty() * 100.0, adsPenalty * 100.0, reloadPenalty * 100.0))
                    .m_130940_(ChatFormatting.GRAY));
            lines.add(Component.m_237113_("RPM间隔参数：" + String.format(Locale.ROOT, "%.0f", profile.rpm())
                    + "；实际栓动射速还受拉栓、上膛及操作限制。")
                    .m_130940_(ChatFormatting.DARK_GRAY));
        }

        int breakthrough = WeaponBreakthroughProgress.get(stack);
        if (breakthrough > 0) {
            String percentage = WeaponBreakthroughProgress.formatPercent(breakthrough);
            lines.add(Component.m_237113_("升阶强化进度：" + percentage + "；造成伤害 +" + percentage + "（独立乘区）")
                    .m_130940_(ChatFormatting.GRAY));
        }
        lines.addAll(WeaponBreakthroughProgress.equipmentLore(stack));
        lines.addAll(WeaponForging.lore(stack));

        if (WeaponForging.tier(stack, ForgeAffix.SWIFT_SLASH) > 0) {
            lines.add(Component.m_237113_("快斩只增加近战攻击速度，尚不改变枪械射速（RPM）。")
                    .m_130940_(ChatFormatting.DARK_GRAY));
        }
        if (WeaponForging.tier(stack, ForgeAffix.FIRST_STRIKE) > 0) {
            lines.add(Component.m_237113_("先发限定玩家挥刀，枪械射击不触发。")
                    .m_130940_(ChatFormatting.DARK_GRAY));
        }
    }
}
