# 枪械品质、升阶和锻造接入（2026-12-07）

本轮在保留TACZ真实Item的前提下接入永生原版养成API；原版mod jar未修改，正式实例未安装。最新dist产物已同步隔离test-instance。

当前最终jar（移除自动层数补攻后）为90489字节，dist与隔离test-instance mods SHA-256均为`B15926A2C0B50EEE0D02C74367DEE5C06A8B663F4E19622708CBB5FE1F9EA0E2`。已结束本轮启动的隔离测试进程。

## 玩家可用的流程

- 没有养成数据的旧枪默认普通品质。每把枪独立保存升阶次数、突破/自我突破进度、锻造词条，升级不替换枪型。枪基础攻击固定按型号给定，不自动随主层增长；平衡与压力表见 [层数成长记录](GUN-LAYER-GROWTH.md)。
- 升阶券：继续走原版WeaponUpgradeMenu的owner、券真伪、输入数量、已使用券标记、消费和输出校验。
- 铸冶之迹：武器升阶和锻造输入槽接受枪；分解接受枪；残渣费用、次数、词条roll/refine/reroll沿用原版流程。
- 仅装填弹有效命中后消耗装填、给主目标叠火，并对主目标周围**球形半径2格**内所有其他存活敌对Mob各结算主命中基础倍率的50%擦伤；所有擦伤目标都沿原版secondary链结算。
- 其它交换策略（安全/风险/普通升阶突破等）服务器明确拒绝枪，不消耗投入。原版这些策略会从刀剑池重新生成产物，会丢枪型/配件，不作为本轮支持流程；客户端这些按钮仍可能显示可点，点击会收到枪械专用提示。
- 提示增加永生实际品质、升阶次数、基础攻击倍率、突破进度、锻造信息。快斩只改变MC近战攻速，不改变TACZ RPM；先发保留玩家挥刀限制，不对枪弹放行。

## 伤害成长

```text
临时枪基础攻击
 = 原枪基础值（AWM300 / M24960 / HK41645 / Glock30 / 霰弹35）
 × 原版同武器升阶倍率(1.5^升阶次数)
 × 锻造锋锐/断裂攻击倍率

主弹上下文.weaponBreakthroughMultiplier
 = 原版突破进度乘区 × 顶阶继续强化乘区

**自动按主层给予的2.7^(主层-1)枪攻已移除**；品质、突破、锻造与玩家构筑决定枪伤，见 [层数成长与枪攻平衡记录](GUN-LAYER-GROWTH.md)。
```

升阶和锋锐进入枪攻一次，突破作为独立乘区设置一次；擦伤走原版inheritSourceScaling赋值继承，不再次平方。MC主手属性事件只加锻造攻速/暴击/移速/连击等附加属性，不再添加锋锐攻击倍率。

子弹生成时保存这把枪的升阶/锻造攻击倍率和突破倍率，命中不读取切出武器的品质。主手变更会清掉临时枪攻，每tick对非持枪再兜底；非匹配型号/倍率的在途子弹结算后finally清理。异常和早退也在清理作用域内。仍非完整所有属性的“发射时快照”：玩家当前通用增益与技能装填遵循原有命中时规则，物理/主动火焰规则不变。

原按层×2.7补攻已移除。此版本仍只把AWM接入永生枪伤；其它枪虽可参与养成，尚未进入TaczBridge命中结算。

## 数据协议

- ImmortalGunBaseRarity：可选基础品质字符串，使用原版序列化名Common/Uncommon/...；缺省Common。不是通过顶层rare反推，避免升级后把有效品质重复当基础。
- ImmortalSelfBreakthroughStars / ImmortalSelfBreakthroughProgress / ImmortalWeaponBreakthroughProgress / ImmortalForge：沿用原版键与上限。
- rare：原版apply/setStars写入的显示字段；ImmortalRarity.fromStack对枪直接读取实际有效品质。
- 升级结果由原版core.copy()生成，保留任意TACZ配件、弹药、枪型、皮肤及附加NBT，不使用代理武器替换物理槽。
- 最高非SPECIAL且enabled品质按原版枚举动态确定；最高阶后继续强化按原版规则处理，不越过品质上限。

## 代码分工

GunProgression：识别、基础品质、攻击成长；GunProgressionEvents：锻造属性和tooltip；GunSelfBreakthroughMixin/GunBreakthroughMixin：原版养成资格/倍率；GunForgingMixin/GunForgeSlotMixin：原版锻造和输入槽；GunSelfBreakthroughRulesMixin/GunExchangeMixin：房间与材料；GunRarityMixin：品质显示；ForgeAffixEffectsMixin：原版词条效果识别真实枪；TaczBridge/GunDamage：发射快照与伤害。

build.ps1增加本机MC已有Guava和Brigadier编译classpath，不下载依赖。源码UTF-8无BOM，构建脚本保持ASCII。

## 验证

移除层数补攻后的21个Java源最终构建通过，Forge隔离世界加载成功；真实养成自测日志2026-12-08 12:49:22再次为`progression selftest PASS checks=26`。随后AWM日志普通物理攻击为300且星级0时不再随层数自动改变，主动火焰弹/擦伤行为仍在工作。

```text
[immortal-gunner] progression selftest PASS checks=26

[immortal-gunner] AWM hit tacz:ai_awp attack=300.00 ... element=PHYSICAL armed=false
[immortal-gunner] AWM hit tacz:ai_awp attack=300.00 ... element=FIRE armed=true
```

该检查通过显式系统参数开启，在ServerStartedEvent里使用真实TACZ内存ItemStack，不给玩家物品、不花玩家材料、不往存档塞测试枪。已覆盖：资格/品级、升级副本仍是TACZ枪、gunId/弹药/任意NBT保留、不修改输入、1阶×1.5、突破2500点×1.25、锋锐精确只乘一次、属性事件、同型号保底、不同型号与不同基础品质不误保底、失败累积及数据保留、顶阶继续强化、非永生普通物品资格保持。

复现（从项目根，指定隔离测试存档名）：

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File tools\run-poc.ps1 -ProgressionSelfTest -QuickPlayWorld '永生·零'
```

不带参数时不会运行自测。最终同一jar已复制到测试mods；旧近战版备份在backups/before-progression-20261207/。

尚未逐项人工完成所有GUI槽拖放/升阶券消费/锻造refine的端到端操作，也未做独立专服或无TACZ启动验证。原版事务代码被保留，测试验证了其核心API与物品数据，不把它表述为全流程人工验收。整合环境仍有枪包引用缺失模组物品的配方错误和Oculus兼容警告，与前版相同，未阻止本轮自测。
