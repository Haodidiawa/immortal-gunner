# 枪械复用原版近战构筑：调查结论

> 本文记录改动前的调查基线，表中“当前false”指旧版。后续已实现独立伤害入口，并按用户补充改为普通物理弹、主动才附火与擦伤，见 [实施记录](MELEE-IMPLEMENTATION.md)。

日期：2026-12-07。范围：当前附属源码与永生 公测V1.3-hotfix1 的已有反编译缓存；另直接检查测试jar的DamageNumberDamageMixin字节码。仅新增调查档案和源码快照，没有修改Java、构建jar或游戏存档；以下“可接入”是代码条件判断，不代表游戏内验证。

## 核心结论

可复用大量原版近战增伤/命中效果，但不能只把playerBowShot最后一个false改true。当前同时存在属性未读、非近战标记、借弓入口附带弓藏品效果三件事。

1. TaczBridge.java89-114读取攻击力、暴击率、暴伤、火元素倍率，却将BowShot.extra固定1、ignoreDefense固定0、finalAdd固定0、breakthrough固定1。任何来源写入EXTRA_MDAMAGE的面板伤害倍率都不会自动成为主弹的extra。
2. PlayerDamage.rateSnapshot（compat-source/combat/PlayerDamage.java98-102）不调用applyAttackerStats；playerBowShot又明确从shot取extra/穿防/finalAdd（ImmortalDamageSystem.java256-261）。所以true也不会修复漏读属性。
3. playerBowShot(...true)在235-243设nonAttack=false和MeleeOrigin.BOW_ARROW。由DamageContext.java606-607、691-700可知，这会使isAttack/isMelee成立，isPlayerMeleeSwing仍false。这是远程命中视为近战，不是玩家挥刀。
4. 原版Post事件来自ImmortalCombatEvents.java195-196。藏品confirmedDamage等不只是未调用的辅助函数：本轮直接用javap检查DamageNumberDamageMixin，实际字节码调用TreasureRuntime、TreasureExpansionCombat、TreasureExpansionSurvival、TreasureExpansionMechanics、CriticalMechanics、ElementalResonance及ProfessionElementalCombat。证据保存在compat-source/DamageNumberDamageMixin.javap.txt。

## 兼容分类

| 效果/例子 | 当前false | 接入要求与边界 |
| --- | --- | --- |
| 攻击力面板、暴击面板、火元素增伤 | 已读取 | 仍受属性何时刷新影响；接入时在取值前明确刷新，避免依赖下一tick |
| 额外伤害面板EXTRA_MDAMAGE | 主弹漏读 | 读取真实面板extra，与true无关 |
| 对负面目标增伤藏品49/50/51/52 | 条件满足时已可用 | TreasureRuntime.java382-399，不要求近战；不应手动再乘一次 |
| 高血/低血攻击面板藏品116/119 | 条件满足时已可用 | TreasureRuntime.java673-690，分别攻击+30%/+50% |
| 汲血之刃132、血魔冠冕133 | 条件满足时已可用 | TreasureRuntime.java471-518，确认伤害回血3%/6%最大HP；InternalCooldowns原缓存75-78各utility50tick，不需要改true |
| 藏品1—7的5%—35%额外增伤、32的10%、135/136、207/225、满怒256 | 其中EXTRA部分漏读 | 读真实extra；同一藏品的攻击面板部分可能已吃，不能把整件视为完全无效 |
| 藏品168暴伤、169高血目标增伤9%、188破盾强化下一击12% | 当前attack门槛不满足 | true等价语义可接；168需暴击且目标<50%HP，169需目标>70%HP，188需已armed并消费状态 |
| 175暴击连锁、203同目标连击禁锢 | 近战门槛不满足 | attack+melee+非secondary；175最多8层/100tick，203为5秒内3击禁锢2秒并启动output100tick冷却 |
| 狂怒248吸血触发、254连击增长 | 近战门槛不满足 | 狂怒+attack+melee+非secondary；248有25%概率；这些处理段没有按扳机去重 |
| COUNTER_STANCE | 当前不满足 | 拥有天赋、受伤armed、attack+melee+非secondary；伤害×3/进化×8，命中消费并回血10%maxHP，60/40tick冷却 |
| BREAK_FORMATION | 暴伤面板部分已可用 | 暴伤+.35/.70已读；近战暴击击退/缓慢及进化脆弱，需近战标记 |
| BLOOD_EXTRACTION | 当前attack门槛不满足 | 有该天赋后，主attack命中可接流血上限+20、流血伤害+.4/.8等；不是获得天赋本身 |
| PRESSURE_COLLAPSE | 暴伤/部分伤害已可用 | 流血目标近战必暴要通过CriticalMechanics.prepareGuaranteedAttack的attack+melee+非secondary门槛 |
| COLD_CURRENT | 当前近战门槛不满足 | 冻结目标×1.5/进化×2.1和相应命中寒冷；还需拥有天赋及对应状态 |
| ICE_CONDENSATION | 部分当前已可用 | 冻结增伤与其寒冷命中段不要求attack；目标寒冷10tick节流，不应重复实现 |
| LETHAL_COMBO、FIRE_SUPPORT | 当前近战门槛不满足 | 有天赋后可接；后者近战暴击触发，玩家20/10tickCD；前者各主命中可派生2/5tick的.25倍率攻击，已有递归隔离但非跨扳机CD |
| HEAVY_CHOP重劈伤害倍率 | 即使true仍不满足 | 额外要求isPlayerMeleeSwing，BOW_ARROW不满足，不能伪造PLAYER_SWING全局放行 |
| 指定刀剑被动/长枪距离/长剑连斩等武器特性 | 不满足 | 还检查MainWeapon实际Item/WeaponType；枪械不自动获得别的武器被动 |
| 藏品71/72/73按武器稀有度加攻 | 不满足 | TreasureRuntime.java734-749要求主手WeaponItem；TACZ枪不是该类型 |

藏品主要证据：compat-source/treasure/TreasureRuntime.java382-518、596-614、673-749；TreasureExpansionCombat.java161-178、202-409；TreasureExpansionSurvival.java170-195；TreasureExpansionMechanics.java287-334；ModTreasureItems.java28-48、257-264。

天赋主要证据：compat-source/profession/ProfessionCombat.java302、327-328、476-479、569-596、678-679；FleshCommonTalents.java62-101；ProfessionElementalCombat.java114-120、269-270、299-331、359-365、440-448；SoldierExpansionTalents.java68-150。

## 职业、天赋获取和主动技能的边界

- ProfessionService.has（72-74）只是读取Talents[id]，不统一限制职业；许多效果只要确实拥有该天赋就能触发。
- TalentRoller.available（56-60）使普通非exclusive天赋可跨职业出现，exclusive还需theme等于当前职业。改伤害标记不会自动给予天赋、进化、其它职业核心或主动技能。
- 当前TaczBridge只有awp枪ID过滤，没有GUNNER职业过滤。因此别的职业拿AWM也被接管。若开启近战语义，原版剑术师持AWM可能消费已经装填的重剑式，并增长主动进度；SwordsmanActive.java200-254有SWORDSMAN职业门槛，GUNNER不会因此拥有该职业核心。其它原版职业拿AWM同理，需要明确产品规则并分别测试。
- DEFENSIVE_OFFENSE/EARTH_SHAKER是主动施放回调路径：ProfessionActive.castInternal成功后会调SwordsmanCombat.activeSkillCast；当前GunnerActive装填经过该框架，持有相应普通天赋时可能已享受该回调。不是把子弹改true才开启。SwordsmanCombat.java208-238记录强攻40%/80%持续60/160tick，震地20tickCD。须游戏内验证装填失败/重复装填是否正确只触发一次。

## 借用弓入口造成的副作用

ImmortalDamageSystem.playerBowShot无条件调用TreasureExpansionMechanics.bowHit（274行）：

- 藏品286：charge>=1额外×1.15，当前枪charge固定1，已满足。
- 藏品288/289：距目标>=10格时×1.35/×1.7，当前false也能满足。
- 改true后藏品287有20%调用returnArrow；它还会遍历背包找CompoundBow，可能变成“开枪给背包弓返箭”。见TreasureExpansionMechanics.java496-537。

这些不能当作通用近战兼容一起带进枪械。建议枪械直接组装DamageContext并通过公开applyContext进入原版事件体系，避开bowHit；如未来要让弓藏品兼容枪，分别显式定义枪械效果。

## 擦伤及派生伤害

当前主弹shot.extra=1，但擦伤dealSplashDamage→PlayerDamage.splash→fromBase→rate→applyAttackerStats会读真实面板extra，并设secondary和继承暴击。这意味着有构筑时，主弹和标称50%的擦伤已存在属性读取不对称。需要主弹与派生伤害一起核对，不能补属性后又手动把所有主弹最终倍率完整复制一遍。

推荐主弹标为普通主命中、近战语义但非PLAYER_SWING；擦伤保留secondary，按原版规则继承暴击/一次性加成；灼烧保留周期伤害。跳弹是多次主命中还是派生命中属于尚待明确的设计，不能本轮预定所有跳弹都能刷新所有近战触发。

## 建议实施顺序

1. 枪械取值前刷新原版属性；主弹读真实EXTRA和已支持的面板属性。旧项目约定禁止新增flat穿防，故IGNORE_DEFENSE/finalAdd是否完整兼容是需要明确的数值规则，不能默默声称全部原样继承。固定值在后期作用小，但不能说机制上绝对无效。
2. 独立构建枪械DamageContext，保留原版Pre/Post、确认伤害、暴击、归因等流程；使用setNonAttack(false)+合适近战来源，避免弓专属钩子。现有BOW_ARROW可用于对照验证，若产品需独立GUN标识再设计，不伪装成PLAYER_SWING。
3. 先测AWM：额外增伤前后比例、暴击是否只结算一次、反击消费、命中回血CD、元素共鸣、主动装填回调、擦伤继承与secondary、不误返箭。
4. 后续机枪/霰弹对高频触发单独做兼容清单；沿用原版已有ICD，只给缺乏节流且确会失控的效果增加扳机级适配。不能把全局伤害按扳机去重，否则会吞霰弹正常弹丸伤害；不能为限频把所有枪弹都设secondary，否则又关闭大量期望效果。
5. 补齐构筑兼容后重新评估300基础攻击和2.7层数成长，避免补回额外乘区后继续沿用旧平衡结论。

## 验证状态

源码条件和确认伤害回调已查明，部分冷却数值来自原版InternalCooldowns缓存；本轮未运行游戏、未给出所有数百效果的全覆盖保证。兼容依据已保存为24份源码/字节码文本快照于compat-source/。
