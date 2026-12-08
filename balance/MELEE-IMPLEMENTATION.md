# 近战构筑兼容实施记录（2026-12-07）

## 当前行为

- 普通AWM直击为PHYSICAL，不自带灼烧/火元素伤害/擦伤。主动技能装填后，下一次有效命中为FIRE，消耗装填、给主目标叠火，并以主目标为中心对**球形半径2格内所有其他存活敌对Mob**各结算50%基础倍率擦伤；所有擦伤成功者各自叠火。无视线遮挡筛选；同一UUID去重，按距离排序但不会截断为单个目标。原版其它天赋/藏品主动转元素或叠火仍按其规则生效。
- 主弹进入原版“近战命中”体系，但不是PLAYER_SWING，不放开要求真实挥刀的效果。当前复用原版MeleeOrigin.BOW_ARROW的远程近战分类，主伤害来源显示“枪械·AWM”；没有走playerBowShot/bowHit，所以不会额外触发弓专属增伤/返箭。
- 新增GunDamage.java：取值前refreshWeaponStates，再补枪攻；通过PlayerDamage.rate读取真实攻击力、额外伤害、元素、玩家已有穿防/最终加值、目标防御和阶级加成。保留原版Pre/Post、确认伤害、归因、暴击溢出、职业暴击因子和伤害统计。
- 暴击只进行一次普通随机判定，近战必暴/其它触发交由原版；爆头保留独立单发倍率。擦伤由原版secondary链继承暴击和一次性加成，不手动重乘所有主弹最终倍率。
- 主命中只有hasConfirmedDamage且未suppressesHitEffects时才触发本mod附加效果，取消/无有效伤害不消费装填。灼烧内部冷却仍为0.5秒。装填状态在命中时快照，沿用原先“下一次有效命中”语义，而非发射瞬间快照。
- 一颗子弹在结算前通过IForgeEntity.getPersistentData写ImmortalGunnerResolved；后续穿透回调只取消，不再结算。TACZ原始onBulletTick的已生成命中列表不会因discard自动终止，因此只discard不足以保证一次结算；不同弹丸不共享标记。
- 仍只接AWM；保留原来没有GUNNER职业过滤的行为，其它职业拿AWM也进入该体系并可能触发自己的职业核心；不自动给予任何天赋/其它职业能力。
- 2026-12-08擦伤已改为半径2格全体敌对目标。最终版90839字节，SHA-256 `DFEC0D52BE42B89CA4BF1A8E1CE807BFCC4ADE91B41629BC3001087E1B09C55D`；隔离实例加载且26项品质回归PASS。本次日志未刻意安排多个敌人同处2格，因此全体目标数量仍待受控实战观察。

## 修改与部署

Java改动：新增GunDamage，修改TaczBridge与GunnerProfessionInstaller职业说明。未改原版jar、Forge/Mixin配置或主动充能算法。项目README和调查文档同步更新。

- 最终产物：dist/immortal_gunner-0.1.0.jar，70337字节。
- 已同步test-instance/mods/immortal_gunner-0.1.0.jar，SHA-256相同：FE2984BA1BE21B7E7287AD7BAC5DE27346BB39F9BF2C1511BF4AE39A711A1B5B。
- 正式玩家实例mods没有本附属jar，本轮未安装进去；测试附属jar经fsutil检查只有自身链接，未通过硬链接写正式目录。
- 旧产物备份：backups/before-melee-compat-20261207/immortal_gunner-0.1.0.jar。

## 已做验证

1. 最终10个Java源文件用实际本机Forge/永生/TACZ依赖编译并打包成功；新增源码UTF-8无BOM，build.ps1未修改。
2. 对实际最终jar运行javap，8项检查全通过：PlayerDamage.rate、applyIndependent、DamageStatistics、单次randomCritical调用、不含playerBowShot入口、PHYSICAL/FIRE两分支、子弹一次性标签、confirmedHit门控。
3. 独立只读复核确认：没有重复阶级增伤、额外乘区/暴击的错误重复应用、弓藏品入口或原版统计遗漏。
4. 最终版隔离实例启动、进入现有测试世界并正常退出（进程exit0）。运行日志确见：

```text
19:39:04 AWM ... attack=300.00 melee=true critical=false element=PHYSICAL armed=false headshot=true
19:39:06 cast ok, charges=4
19:39:07 graze -> ...
19:39:07 AWM ... attack=300.00 melee=true critical=false element=FIRE armed=true headshot=true
19:39:07 主伤害1050.00 / 擦伤525.00
19:39:11 AWM ... attack=300.00 melee=true critical=false element=PHYSICAL armed=false headshot=true
19:39:14 cast ok, charges=3
19:39:15 AWM ... element=FIRE armed=true；主伤害1050.00 / 擦伤525.00
19:39:17 正常保存并退出
```

以上来自实际进程日志；没有通过自动桌面输入生成这些射击，日志不等同于受控逐项测试。首轮近战实现运行还观察到普通/暴击爆头1050/1732.5；最终版已复核相同暴击接线，未声称最终所有暴击组合均实测。

## 仍待游戏内逐项回归

- 固定目标、0暴击和无其它触发下，控制EXTRA属性前后的伤害比值。
- 100%暴击、近战必暴、暴击溢出及相应职业因子；反击/连击/技能消费是否只发生一次。
- Pre取消、闪避、免疫、盾抑制后不叠火不消费装填；伤害统计和擦伤secondary是否符合原版条件。
- 携带弓返箭/满蓄/远距离藏品时枪弹不误触发；源码及字节码已排除入口，但未逐件持有测试。
- 同一子弹重复回调、不同弹丸、友方/召唤物和多职业持枪组合；本轮不宣称所有组合全覆盖。

测试日志仍有整合环境问题：移植枪包配方引用缺失的deceasedcraft/immersiveengineering物品、离线登录profile key获取失败、Oculus/Embeddium兼容警告、训练假人粒子关键帧提示。本轮未修这些独立问题；它们未阻止本次加载和AWM命中，但配方不能据此声称完整可用。
