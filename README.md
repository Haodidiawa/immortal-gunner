# Immortal Gunner（永生 × TACZ · 烈焰狙击手）

给《永生·零 溯忆》(immortal, MC 1.20.1 / Forge 47.4.23) 做的附属 mod：
新增第13个职业 **烈焰狙击手（内部枚举名GUNNER）**，将TACZ的Kar98K、M700、AWP和M95接入永生伤害、品质、战斗奖励与商店武器池。轻重狙差异参数见 [四狙接入记录](balance/FOUR-SNIPERS.md)。

当前状态：**可玩（PoC 阶段）**，职业卡、AWM、爆头、擦伤主动技能已跑通。2026-12-07新增近战构筑兼容：普通开火为物理伤害，主动装填后下一次有效命中才附火与擦伤；枪械品质/升阶/锻造接入原版规则，见 [枪械养成](balance/GUN-PROGRESSION.md)。2026-12-08按用户决定移除自动层数补攻，见 [层数成长平衡](balance/GUN-LAYER-GROWTH.md)。

最新伤害基准已大幅削弱为Kar98K18 / M70022 / AWP30 / M9542，爆头统一2倍，旧300/3.5表格不可用于当前版，见 [削弱对照](balance/SNIPER-NERF-20261208.md)。

三枚枪手专属天赋已实现并注册（精准回收、扩散弹头、引力坍缩），GUI已由用户确认可见；受控实战验证和最新回归边界见 [枪手专属天赋](balance/GUNNER-TALENTS.md)。

---

## 1. 快速开始

| 事项 | 路径 / 命令 |
| --- | --- |
| 工程根目录 | `D:\dsh-main\immortal-tacz` |
| 产物 jar | `D:\dsh-main\immortal-tacz\dist\immortal_gunner-0.1.0.jar` |
| 构建 | `powershell.exe -NoProfile -ExecutionPolicy Bypass -File D:\dsh-main\immortal-tacz\build.ps1` |
| 启动测试实例 | `powershell.exe -NoProfile -ExecutionPolicy Bypass -File D:\dsh-main\immortal-tacz\tools\run-poc.ps1` |
| 测试实例 gameDir | `D:\dsh-main\immortal-tacz\test-instance`（mods 用硬链接，不碰玩家原实例） |
| 装进正式实例 | 把 jar 复制到 `D:\000\.minecraft\versions\1.20.1-Forge_47.4.23\mods\` |

**构建不依赖 Gradle / 不联网**：直接 `javac` + `jar`，classpath 用本机已有的 Forge 库。

### 依赖（构建脚本里硬编码）

- 永生：`D:\000\.minecraft\versions\1.20.1-Forge_47.4.23\mods\immortal-公测V1.3-hotfix1.jar`
- TACZ：`D:\DeceasedCraft_CB-5.11.17\.minecraft\versions\DeceasedCraft_CB\mods\tacz-1.20.1-1.1.8-hotfix.jar`
- MC 类（SRG）：`D:\000\.minecraft\libraries\net\minecraft\client\1.20.1-20230612.114412\client-1.20.1-20230612.114412-srg.jar`
- Forge：`libraries\net\minecraftforge\{forge,javafmllanguage,fmlcore,fmlloader,eventbus}`
- Mixin：`libraries\org\spongepowered\mixin\0.8.5\mixin-0.8.5.jar`

> ⚠️ **代码里的 `m_xxxxx_` 是 SRG 方法名，不要"美化"成可读名字**。
> 我们是直接对着 SRG 版 MC 类编译的，没有 ForgeGradle 的 reobf 步骤。

---

## 2. 代码结构

```
src/main/java/com/bluefish/immortalgunner/
  ImmortalGunnerMod.java          @Mod 入口（无参构造！FML 要求）
  GunnerProfessionInstaller.java  Unsafe 注入第 13 个职业 + 核心词条
  GunAttackBonus.java             按枪型基础值挂临时攻击；无自动层数倍率，切枪时清理
  GunnerActive.java               主动技能「擦伤子弹」：5 充能 / 8 秒回 1 层
  GunDamage.java                 独立枪弹上下文：读取面板、近战命中、暴击与统计（绕开弓藏品）
  TaczBridge.java                 TACZ 命中 → 取消原伤害 → 普通物理 / 主动火焰+擦伤
  mixin/
    ProfessionMixin.java          Profession.<clinit> 注入 + core() 返回枪手词条
    ProfessionActiveMixin.java    接职业主动技能框架（supported/icon/title/冷却/施放）
    ProfessionServiceMixin.java   把充能写进同步给客户端的 snapshot
    ProfessionClientMixin.java    客户端 HUD/按键放行条件（5 格 / 真实层数 / 冷却）
```

### 各模块做的事

**GunnerProfessionInstaller**
`Profession` 是写死的枚举（12 项），JDK 17 禁止反射构造枚举，所以用 `Unsafe.allocateInstance`
+ 字段写入 + 替换 `$VALUES` 注入第 13 项。标题「烈焰狙击手」，图标 `gunner`（mod 自带 PNG）。

**TaczBridge**
监听 `EntityHurtByGunEvent.Pre`（可取消）：

1. `setCanceled(true)` 吃掉 TACZ 伤害（顺带消灭它的 AP/非AP 两段）
2. 给子弹写一次性接管标记并 `bullet.discard()`；TACZ 已找到的穿透列表继续回调时只取消，不再结算
3. `GunDamage` 刷新原版状态、补枪攻并读取额外伤害等面板属性；普通弹 **PHYSICAL**，已装填技能弹 **FIRE**
4. `PlayerDamage.rate(...)` 创建独立上下文，直击视为近战命中而非玩家挥刀，通过原版事件结算；不调用弓专属 `bowHit`
5. 仅技能弹有效命中后消耗装填并叠 1 层灼烧（0.5 秒内部冷却）；无效命中保留装填
6. 技能弹再对主目标周围半径2格内所有其它存活敌对Mob各造成50%基础倍率擦伤；保持secondary与原版暴击继承。每个目标分别结算自己的防御等，擦伤成功才叠火

**GunAttackBonus**
永生的攻击力来自武器属性，TACZ 枪不是永生武器 → attack 为 0。
所以命中时给 `immortal:attack_damage` 挂临时修正：基础值按枪型固定，再乘品质升阶和锋锐/断裂锻造。**已移除自动 `2.7^(层-1)` 层数补攻**；切换主手即清理，避免枪攻带给刀剑。后期伤害由枪械品质、突破及玩家的元素/天赋/藏品构筑承担，详见 [层数成长与枪攻平衡](balance/GUN-LAYER-GROWTH.md)。

**GunnerActive**
照抄剑术师（`SwordsmanActive`）的充能模型：状态写进 `ProfessionService.data(player)`，
键为 `GunnerCharges` / `GunnerRecharge` / `GunnerArmed`；技能键默认 **V**。

---

## 3. 早期版本已验证（历史游戏内实测）

以下为本轮改动前记录；最新近战兼容与主动火焰门槛的验证状态见 [实施记录](balance/MELEE-IMPLEMENTATION.md)。

- 职业选择界面出现「烈焰狙击手」卡，可选中
- AWM 命中 → 聊天栏出现永生的 `本次造成伤害`，数字走永生管线
- 火元素：命中叠灼烧，DOT 正常跳字
- 爆头：按 TACZ 的 `head_shot_multiplier`（AWM 3.5×）乘进伤害
- 主动技能：按 V 装填（扣 1 层），开枪触发擦伤，可连续装填（5→4→3…），8 秒回 1 层

---

## 4. 已知问题 / 待办

| # | 问题 | 说明 |
| --- | --- | --- |
| 1 | 擦伤范围 | **已实现**：主动弹命中后，以主目标为中心，球形半径2格内所有其他存活敌对Mob各受50%基础倍率；多目标数量的受控实战观测待补 |
| 2 | TACZ 的 `armor_ignore: 0.8` 尚未映射 | 已继承永生面板穿防；TACZ伤害分段不等同于忽略80%防御，映射仍待设计 |
| 3 | 近战兼容回归 | 伤害来源已改为「枪械·AWM」；各种天赋/藏品组合仍需逐项游戏验证 |
| 4 | 距离衰减 | TACZ 80 格外 60→55，未接管，影响小 |
| 5 | 枪械天赋 / 藏品 | 未开始（设计见 `DESIGN-MECHANICS.md` 与对话记录） |

---

## 5. 文档

- [DESIGN-NUMBERS.md](DESIGN-NUMBERS.md) —— 数值硬约束（float 精度、防御公式、京级风险）
- [DESIGN-MECHANICS.md](DESIGN-MECHANICS.md) —— 擦伤/跳弹/自瞄/元素/五把枪的设计
- [DESIGN-BALANCE.md](DESIGN-BALANCE.md) —— 怪物成长公式与枪械数值推导
- [ART-README.md](ART-README.md) —— 美术需求（职业图标已出 B 版）

---

## 6. 交接注意（给并行开发的人）

1. **构建脚本 `build.ps1` 必须是纯 ASCII**：Windows PowerShell 5.1 会把无 BOM 的 `.ps1` 按 ANSI 读，中文路径/注释会乱码导致找不到 jar。
2. **Java 源码用 UTF-8（无 BOM）保存**：用 `write` 工具/编辑器写，别用 `Set-Content -Encoding UTF8`（会加 BOM，javac 报错）。
3. **改 Mixin 目标方法时注意重载**：`cooldownSeconds` / `mana` / `remaining` 都有多个重载，`@Inject(method=...)` 必须写完整描述符，否则会注入到错误的重载上（踩过）。
4. **`ProfessionService.data(player)` 是持久化的**，往里写键就是存档；`snapshot` 里写的键才会同步到客户端。
5. **测试实例是隔离的**：`test-instance/` 里的 mods 是硬链接，改了 `dist` 里的 jar 后直接重跑 `run-poc.ps1` 即可（脚本会覆盖拷贝）。
