package com.bluefish.immortalgunner;

import com.tacz.guns.api.item.IGun;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.profession.Talent;
import com.tearhpi.immortal.item.forging.ForgeAffix;
import com.tearhpi.immortal.item.forging.WeaponForging;
import com.tearhpi.immortal.item.weapon.SelfBreakthroughProgress;
import com.tearhpi.immortal.item.weapon.WeaponBreakthroughProgress;
import com.tearhpi.immortal.unknownarea.room.ExchangeRoom;
import com.tearhpi.immortal.unknownarea.room.SelfBreakthroughRules;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/** 显式 -Dimmortalgunner.progressionSelfTest=true 才运行；只操作内存副本，不改玩家/世界。 */
public final class GunProgressionSelfTest {
    private int checks;

    @SubscribeEvent
    public void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean("immortalgunner.progressionSelfTest")) return;
        try {
            ItemStack core = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "modern_kinetic_gun")));
            IGun gun = IGun.getIGunOrNull(core);
            require(gun != null, "real TACZ item");
            gun.setGunId(core, new ResourceLocation("tacz", "ai_awp"));
            gun.setCurrentAmmoCount(core, 3);
            core.m_41784_().m_128359_("ImmortalGunnerTestSentinel", "preserve");
            require(SelfBreakthroughProgress.canImprove(core), "gun can improve");
            require(SelfBreakthroughProgress.probabilistic(core), "gun follows weapon probability");
            require(SelfBreakthroughProgress.rarity(core) == ImmortalRarity.COMMON, "legacy gun defaults Common");
            require(WeaponForging.forgeable(core), "gun forgeable");
            require(WeaponForging.decomposable(core), "gun decomposable");
            require(ExchangeRoom.validInput(core, 1), "exchange weapon tab accepts gun");
            require(!ExchangeRoom.validInput(core, 0), "equipment tab rejects gun");
            ItemStack upgraded = SelfBreakthroughProgress.apply(core, 10000, 0);
            require(IGun.getIGunOrNull(upgraded) != null, "upgrade keeps TACZ Item");
            require(gun.getGunId(upgraded).equals(gun.getGunId(core)), "upgrade keeps gunId");
            require(gun.getCurrentAmmoCount(upgraded) == 3, "upgrade keeps ammo");
            require("preserve".equals(upgraded.m_41783_().m_128461_("ImmortalGunnerTestSentinel")), "upgrade keeps arbitrary NBT");
            require(SelfBreakthroughProgress.stars(core) == 0 && SelfBreakthroughProgress.stars(upgraded) == 1, "copy does not mutate input");
            require(SelfBreakthroughProgress.rarity(upgraded) == ImmortalRarity.UNCOMMON, "effective tier increases");
            require(Math.abs(GunProgression.attackMultiplier(upgraded) - 1.5) < 1e-9, "one tier gives x1.5 base attack");
            WeaponBreakthroughProgress.set(upgraded, 2500);
            require(Math.abs(WeaponBreakthroughProgress.damageMultiplier(upgraded) - 1.25) < 1e-9, "breakthrough progress gives x1.25");
            WeaponForging.set(upgraded, List.of(new WeaponForging.Entry(ForgeAffix.SHARPNESS, 1)));
            require(Math.abs(GunProgression.attackMultiplier(upgraded) - 1.5 * 1.075) < 1e-9,
                    "sharpness applies exactly once to base attack");
            WeaponForging.set(upgraded, List.of(new WeaponForging.Entry(ForgeAffix.HEAVY_BLOW, 1)));
            require(!upgraded.m_41638_(EquipmentSlot.MAINHAND).isEmpty(), "forge attribute event adds modifiers");
            SimpleContainer input = new SimpleContainer(6);
            input.m_6836_(0, core);
            input.m_6836_(1, core.m_41777_());
            require(SelfBreakthroughRules.contribution(input, 1) == 10000, "same gunId same stars guarantees tier");
            ItemStack other = core.m_41777_();
            gun.setGunId(other, new ResourceLocation("tacz", "hk416d"));
            input.m_6836_(1, other);
            require(SelfBreakthroughRules.contribution(input, 1) < 10000, "different gunId not mistaken for duplicate");
            ItemStack higherBase = core.m_41777_();
            higherBase.m_41784_().m_128359_(GunProgression.BASE_RARITY, ImmortalRarity.RARE.serializedName());
            input.m_6836_(0, higherBase);
            input.m_6836_(1, core.m_41777_());
            require(SelfBreakthroughRules.contribution(input, 1) < 10000, "different base rarity not duplicate guarantee");
            ItemStack failed = SelfBreakthroughProgress.apply(core, 5, 9999);
            require(SelfBreakthroughProgress.get(failed) == 5 && SelfBreakthroughProgress.stars(failed) == 0,
                    "failed attempt accumulates progress");
            require(gun.getCurrentAmmoCount(failed) == 3 && gun.getGunId(failed).equals(gun.getGunId(core)),
                    "failed attempt preserves gun data");
            ItemStack top = core.m_41777_();
            SelfBreakthroughProgress.setStars(top, 100);
            require(SelfBreakthroughProgress.topTier(top), "stars clamp to enabled top tier");
            ItemStack strengthened = SelfBreakthroughProgress.apply(top, 250, 0);
            require(SelfBreakthroughProgress.stars(strengthened) == SelfBreakthroughProgress.stars(top)
                    && SelfBreakthroughProgress.damageMultiplier(strengthened) == 1.025,
                    "top tier strengthens without exceeding tier cap");
            ItemStack vanilla = new ItemStack(Items.f_42390_);
            require(!SelfBreakthroughProgress.canImprove(vanilla), "vanilla non-weapon eligibility unchanged");
            require(Talent.all().contains(GunnerTalents.PRECISION)
                    && Talent.all().contains(GunnerTalents.DIFFUSION)
                    && Talent.all().contains(GunnerTalents.COLLAPSE), "all gunner talents registered for profession GUI");
            require(GunnerTalents.PRECISION.theme().name().equals("GUNNER") && GunnerTalents.PRECISION.exclusive()
                    && GunnerTalents.PRECISION.rarity() == 6, "precision talent is legendary exclusive");
            require(GunnerTalents.DIFFUSION.theme().name().equals("GUNNER") && GunnerTalents.DIFFUSION.exclusive()
                    && GunnerTalents.DIFFUSION.rarity() == 6, "diffusion talent is legendary exclusive");
            require(GunnerTalents.COLLAPSE.theme().name().equals("GUNNER") && GunnerTalents.COLLAPSE.exclusive()
                    && GunnerTalents.COLLAPSE.rarity() == 7, "collapse talent is mythic exclusive");
            require(GunnerActive.GRAZE_RADIUS == 4.0 && GunnerActive.LAST_STAND_COOLDOWN_MS == 60000L
                    && GunnerActive.LAST_STAND_TRIGGER_RATIO == .50 && GunnerActive.LAST_STAND_HEAL_RATIO == .20F,
                    "gunner baseline graze range and cooldown-gated last stand values");
            net.minecraft.world.entity.ai.attributes.AttributeInstance attackAttribute =
                    new net.minecraft.world.entity.ai.attributes.AttributeInstance(
                            com.tearhpi.immortal.attribute.ModAttributes.IMMORTAL_ATTACK_DAMAGE.get(), unused -> {});
            java.util.UUID attackOwner = java.util.UUID.randomUUID();
            GunAttackBonus.syncAttribute(attackAttribute, attackOwner, 42);
            double initialAttack = attackAttribute.m_22135_();
            attackAttribute.m_22132_();
            GunAttackBonus.syncAttribute(attackAttribute, attackOwner, 42);
            require(Math.abs(attackAttribute.m_22135_() - initialAttack) < 1e-9,
                    "gun base recovers after core removes actual modifier despite cached amount");
            net.minecraft.world.entity.ai.attributes.AttributeInstance clonedAttribute =
                    new net.minecraft.world.entity.ai.attributes.AttributeInstance(
                            com.tearhpi.immortal.attribute.ModAttributes.IMMORTAL_ATTACK_DAMAGE.get(), unused -> {});
            GunAttackBonus.syncAttribute(clonedAttribute, attackOwner, 42);
            GunAttackBonus.syncAttribute(clonedAttribute, attackOwner, 42);
            require(Math.abs(clonedAttribute.m_22135_() - initialAttack) < 1e-9,
                    "same player UUID on new entity restores gun base without stacking");
            require(GunnerActive.lastStandReady(49, 100, 60000, 60000), "low health triggers after cooldown");
            require(!GunnerActive.lastStandReady(50, 100, 60000, 60000), "exact half health does not trigger");
            require(!GunnerActive.lastStandReady(1, 100, 59999, 60000), "low health cannot bypass cooldown");
            require(!GunnerActive.lastStandReady(0, 100, 60000, 60000), "dead player cannot trigger recovery");
            require(SniperProfiles.ALL.get(0).aimingPenalty() == .06
                    && SniperProfiles.ALL.get(3).aimingPenalty() == .18,
                    "sniper mobility penalties reduced while preserving heavy/light distinction");
            require(GunWeaponCompatibility.heldAttackBonus(java.util.Set.of(72), ImmortalRarity.RARE) == 16,
                    "quality gun receives core treasure +16");
            require(GunWeaponCompatibility.heldAttackBonus(java.util.Set.of(72), ImmortalRarity.UNCOMMON) == 0,
                    "ordinary gun cannot receive quality-tier treasure");
            require(GunWeaponCompatibility.heldAttackBonus(java.util.Set.of(71), ImmortalRarity.COMMON) == 4,
                    "low-tier gun receives core treasure +4");
            require(GunWeaponCompatibility.heldAttackBonus(java.util.Set.of(71,72,73), ImmortalRarity.EPIC) == 50,
                    "high-tier gun receives +50 exactly once");
            com.tearhpi.immortal.combat.DamageContext penetration = com.tearhpi.immortal.combat.PlayerDamage.rateSnapshot(
                    null, new net.minecraft.world.entity.decoration.ArmorStand(event.getServer().m_129783_(), 0, 0, 0),
                    new net.minecraft.world.damagesource.DamageSource(net.minecraft.core.Holder.m_205709_(
                            new net.minecraft.world.damagesource.DamageType("gunner_test", 0.0F))),
                    com.tearhpi.immortal.combat.DamageElement.PHYSICAL, 10, 1);
            penetration.setDefense(1000);
            penetration.setIgnoredDefense(100);
            penetration.multiplyRemainingDefense(.9);
            require(Math.abs(penetration.effectiveDefense() - 800) < 1e-9,
                    "core percentage penetration and fixed penetration combine once");
            // Controlled four-way simulation on real MC attributes and core DamageContext.
            // KEEN_BLADE's core refresh applies +20 flat and MULTIPLY_BASE +15%; treasure 72 adds +16.
            double[] panels = new double[4];
            double[] damage = new double[4];
            for (int scenario = 0; scenario < 4; scenario++) {
                net.minecraft.world.entity.ai.attributes.AttributeInstance panel =
                        new net.minecraft.world.entity.ai.attributes.AttributeInstance(
                                com.tearhpi.immortal.attribute.ModAttributes.IMMORTAL_ATTACK_DAMAGE.get(), unused -> {});
                panel.m_22100_(0);
                GunAttackBonus.syncAttribute(panel, java.util.UUID.randomUUID(), 94.5);
                if ((scenario & 1) != 0) {
                    panel.m_22118_(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            "test:keen_flat", 20, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
                    panel.m_22118_(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            "test:keen_percent", .15, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_BASE));
                }
                if ((scenario & 2) != 0) panel.m_22118_(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        "test:held_treasure", GunWeaponCompatibility.heldAttackBonus(java.util.Set.of(72), ImmortalRarity.RARE),
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
                panels[scenario] = panel.m_22135_();
                com.tearhpi.immortal.combat.DamageContext sample = com.tearhpi.immortal.combat.PlayerDamage.rateSnapshot(
                        null, penetration.getTarget(), penetration.getSource(),
                        com.tearhpi.immortal.combat.DamageElement.PHYSICAL, panels[scenario], 1);
                sample.setNonAttack(false);
                sample.setMelee(com.tearhpi.immortal.combat.MeleeOrigin.BOW_ARROW);
                sample.setDefense(1000);
                sample.setCriticalHit(false);
                damage[scenario] = sample.calculate();
                System.out.println(String.format(java.util.Locale.ROOT,
                        "[immortal-gunner:bonus-simulation] scenario=%d panel=%.6f defense=1000 crit=false headshot=false damage=%.6f",
                        scenario, panels[scenario], damage[scenario]));
            }
            require(Math.abs(panels[0] - 94.5) < 1e-6 && Math.abs(panels[1] - 131.675) < 1e-6
                    && Math.abs(panels[2] - 110.5) < 1e-6 && Math.abs(panels[3] - 150.075) < 1e-6,
                    "talent flat/percent and quality treasure stack on real gun attack attribute");
            require(damage[1] > damage[0] && damage[2] > damage[0]
                    && damage[3] > damage[1] && damage[3] > damage[2],
                    "talent and treasure each increase core melee gun damage, combined increases further");
            int capacity = com.tacz.guns.api.TimelessAPI.getCommonGunIndex(gun.getGunId(core))
                    .map(index -> com.tacz.guns.util.AttachmentDataUtils.getAmmoCountWithAttachment(core, index.getGunData()))
                    .orElseThrow(() -> new IllegalStateException("AWM data unavailable"));
            gun.setCurrentAmmoCount(core, capacity - 1);
            require(GunTreasureStats.capacity(capacity, .05) == (int)Math.floor(capacity * 1.05), "capacity bonus uses base magazine percentage");
            require(GunTreasureStats.capacity(capacity, 9.0) == (int)Math.floor(capacity * 1.40), "capacity bonus respects +40% cap");
            java.util.Set<Integer> sampleIds = java.util.Set.of(21001, 21002, 21003, 21004, 21005, 21006,
                    21007, 21008, 21009, 21010, 21011, 21012);
            GunTreasureStats.Bonus capped = GunTreasureStats.fromIds(sampleIds);
            require(capped.headshot() == .60 && capped.reload() == .50 && capped.capacity() == .33
                    && capped.damage() == .28 && capped.bolt() == .27 && capped.rpm() == .30,
                    "all twelve treasure bonuses sum without exceeding per-stat caps");
            require(com.tearhpi.immortal.profession.TalentRoller.available(
                    com.tearhpi.immortal.profession.Profession.valueOf("GUNNER"), java.util.Set.of(), true, "")
                    .containsAll(java.util.List.of(GunnerTalents.PRECISION, GunnerTalents.DIFFUSION, GunnerTalents.COLLAPSE)),
                    "gunner exclusive pool contains all three talents");
            require(!com.tearhpi.immortal.profession.TalentRoller.available(
                    com.tearhpi.immortal.profession.Profession.SOLDIER, java.util.Set.of(), true, "")
                    .contains(GunnerTalents.PRECISION), "other profession cannot draw gunner exclusives");
            for (SniperProfiles.Profile profile : SniperProfiles.ALL) {
                ItemStack reward = GunRewardPool.create(profile.id(), ImmortalRarity.RARE);
                require(IGun.getIGunOrNull(reward).getGunId(reward).toString().equals(profile.id()), "reward retains " + profile.title());
                require(SelfBreakthroughProgress.rarity(reward) == ImmortalRarity.RARE
                        && SelfBreakthroughProgress.stars(reward) == 2, "reward tier scales " + profile.title());
                require(GunAttackBonus.baseAttackFor(profile.id()) == profile.attack(), "base damage " + profile.title());
            require(GunAttackBonus.baseAttackFor("tacz:hk416d") > 0,
                    "generic TACZ gun keeps a positive native-base fallback for Immortal melee pipeline");
            require(GunAttackBonus.nativeDamageRate("tacz:hk416d", 45.0) == 1.0,
                    "native TACZ base maps to neutral Immortal attack rate");
            require(GunAttackBonus.nativeDamageRate("tacz:hk416d", 90.0) == 2.0,
                    "native TACZ base maps proportionally without bypassing Immortal melee bonuses");
            }
            for (GunTreasureItem treasure : GunTreasureItems.all()) {
                require(treasure.getTreasureId() >= 21001 && treasure.getTreasureId() <= 21012, "gun treasure assigned id");
                require(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(treasure).m_135827_().equals("immortal_gunner"),
                        "gun treasure remains in separate mod namespace");
                require(com.tearhpi.immortal.treasure.ModTreasureItems.byId(treasure.getTreasureId()) == treasure,
                        "gun treasure visible in original ID catalog");
                require(com.tearhpi.immortal.treasure.ModTreasureItems.all().contains(treasure),
                        "gun treasure visible in drop/compendium catalog");
                com.tearhpi.immortal.item.custom.TreasureItem rolled = com.tearhpi.immortal.treasure.TreasureDrops.pick(
                        net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer(),
                        net.minecraft.util.RandomSource.m_216335_(treasure.getTreasureId()),
                        treasure.getTreasureRarity().index(), treasure.getTreasureRarity().index(), java.util.Set.of());
                require(rolled != null && rolled.getTreasureRarity() == treasure.getTreasureRarity(),
                        "gun treasure rarity in random selection range");
                require(!treasure.excludedFromRandomPools(), "gun treasure remains eligible for random pool");
            }
            java.util.Set<String> seenGuns = new java.util.HashSet<>();
            net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.m_216335_(123456L);
            for (int i = 0; i < 600; i++) {
                ItemStack picked = com.tearhpi.immortal.game.room.reward.CombatRewardTemplate.randomWeapon(random, ImmortalRarity.COMMON);
                IGun pickedGun = IGun.getIGunOrNull(picked);
                if (pickedGun != null) seenGuns.add(pickedGun.getGunId(picked).toString());
            }
            require(seenGuns.containsAll(SniperProfiles.ALL.stream().map(SniperProfiles.Profile::id).toList()),
                    "combat reward pool can roll all four snipers");
            ItemStack ammoBox = GunnerStartingLoadout.creativeAmmoBox();
            require(ammoBox.m_41613_() == 1 && ammoBox.m_41720_() instanceof com.tacz.guns.api.item.IAmmoBox,
                    "starting ammo is one real TACZ box");
            com.tacz.guns.api.item.IAmmoBox box = (com.tacz.guns.api.item.IAmmoBox) ammoBox.m_41720_();
            require(box.isAllTypeCreative(ammoBox), "starting ammo box is all-type creative");
            for (SniperProfiles.Profile profile : SniperProfiles.ALL) {
                require(box.isAmmoBoxOfGun(GunRewardPool.create(profile.id(), ImmortalRarity.COMMON), ammoBox),
                        "creative ammo box supports " + profile.title());
            }
            require(GunnerRewardBias.chooseSniper(0, 0.3999), "weapon bias below 40 percent");
            require(!GunnerRewardBias.chooseSniper(0, 0.4), "weapon bias boundary is 40 percent");
            require(!GunnerRewardBias.chooseSniper(2, 0.999), "third miss remains random");
            require(GunnerRewardBias.chooseSniper(3, 0.999), "fourth weapon reward guaranteed sniper");
            java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
            tooltip.add(net.minecraft.network.chat.Component.m_237113_("test"));
            new GunProgressionEvents().tooltip(new net.minecraftforge.event.entity.player.ItemTooltipEvent(
                    core, null, tooltip, new net.minecraft.world.item.TooltipFlag.Default(false, false)));
            require(tooltip.stream().anyMatch(c -> c.getString().contains("当前枪械攻击")), "gun tooltip shows attack");
            require(tooltip.stream().anyMatch(c -> c.getString().contains("拉栓目标周期")), "gun tooltip shows handling");
            System.out.println("[immortal-gunner] progression selftest PASS checks=" + checks);
        } catch (Throwable failure) {
            System.err.println("[immortal-gunner] progression selftest FAIL after=" + checks);
            failure.printStackTrace();
            System.exit(2);
        }
    }

    private void require(boolean condition, String label) {
        if (!condition) throw new IllegalStateException(label);
        checks++;
    }
}
