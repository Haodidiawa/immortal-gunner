# 枪手机制设计：跳弹 + 自瞄（DESIGN-MECHANICS）

> 配套：[DESIGN-NUMBERS.md](DESIGN-NUMBERS.md)（数值安全）
> 目标版本：TACZ 1.1.8 / 永生 公测 V1.3-hotfix1 / Forge 47.4.23

---

## 一、跳弹（Ricochet）

### 1.1 一句话

一发子弹命中敌人后，按概率"弹"向下一个敌人，最多 N 次，每次伤害衰减。

### 1.2 为什么不能直接用 TACZ 的穿透

TACZ 自带的 `pierce` 是**直线穿透**：`findEntitiesOnPath` 把一条线段上的敌人按距离排序逐个打。
跳弹是**折线**（每次换方向），而且带概率，跟穿透是两套东西。

**两者必须互斥**：穿透 × 跳弹 = 指数膨胀（一发子弹打 5 个目标，每个再跳 3 次）。

### 1.3 实现落点（已确认可行）

```
EntityHurtByGunEvent.Pre  （@Cancelable，能拿到 bullet 实体 / 攻击者 / baseAmount / 爆头）
  ├─ 先判是不是玩家开的枪、是不是我们的枪手
  ├─ event.setCanceled(true)      ← 吃掉 TACZ 自己的伤害（也顺带消灭 AP/非 AP 两段的问题）
  ├─ ((Entity) event.getBullet()).discard()   ← 必须，否则子弹继续飞还会再触发 Pre
  └─ RicochetResolver.resolve(player, firstTarget, hitPoint, shot)
```

为什么必须 `discard()`：`onBulletTick` 里 `onHitEntity()` 返回后**外层仍会 `pierce--` 并继续循环**（源码 `EntityKineticBullet.java:343-351`），不销毁子弹就会重复触发。

> 备选方案：反射把 `pierce` 设成 1 并改速度做"物理跳弹"。不推荐——TACZ 的子弹生命周期不可控，跨版本必炸。

### 1.4 链式结算伪代码

```java
void resolve(ServerPlayer player, LivingEntity first, Vec3 hitPos, ShotStats shot) {
    applyHit(player, first, shot, 1.0);          // 第一跳：100% 伤害
    Set<UUID> visited = new HashSet<>();
    visited.add(first.getUUID());

    double scale = 1.0;
    Vec3 from = hitPos;
    for (int i = 1; i <= MAX_BOUNCES; i++) {
        if (player.getRandom().nextDouble() > bounceChance(i)) break;   // 每跳独立 roll
        LivingEntity next = pickNext(from, player, visited);            // 最近 + 排除已命中
        if (next == null) break;

        scale *= DECAY;                                                  // 0.7^n，天然有界
        applyHit(player, next, shot, scale);                             // 每跳独立算暴击
        visited.add(next.getUUID());
        drawTracer(from, next.position());                               // 视觉
        from = next.position();
    }
}
```

`applyHit` 直接调 `ImmortalDamageSystem.playerBowShot(player, target, shotWith(scale), "跳弹", 1.0, false)`：
它内部会 `invulnerableTime = 0` 再打，打完还原，天然支持连击。

### 1.5 目标选择

| 条件 | 建议值 |
| --- | --- |
| 搜索半径 | 10 格（可被天赋加） |
| 视线要求 | 可选；默认**不要求**（跳弹穿墙更有"弹射"感），Boss 除外 |
| 候选过滤 | 活着、非玩家、非友方召唤物、不在 `visited`、非无敌 |
| 优先级 | 距离最近；同距离取与上一跳方向夹角最小 |
| 失败条件 | 没有候选 / 概率没过 / 跳数用完 |

### 1.6 数值初稿

| 参数 | 初值 | 说明 |
| --- | --- | --- |
| 触发概率 | 35% | 每跳独立 roll，天赋可加 |
| 最大跳数 | 3 | 硬上限 6（见 DESIGN-NUMBERS N.4） |
| 每跳衰减 | ×0.75 | 总伤害上界 1 + .75 + .5625 + .4219 ≈ **2.73×** |
| 首次命中 | 100% | 第一跳不衰减，保证"不触发也不亏" |
| 暴击 | 每跳独立 roll | 跳弹可以暴击，但不要再叠"跳弹必暴"类天赋 |

### 1.7 播报问题（必须处理）

永生的 `finalizeDamage` 每次都会发一条「本次造成伤害」。
一跳一条 → 一发子弹刷 4 条，群里/单人聊天都会烦。

**方案**：加一个 ThreadLocal 静默标记，mixin 到 `ImmortalCombatEvents.sendDamageReport`（private static）：

```java
@Inject(method = "sendDamageReport", at = @At("HEAD"), cancellable = true, remap = false)
private static void suppress(CallbackInfo ci) {
    if (RicochetResolver.isSilent()) ci.cancel();
}
```

然后用我们自己的**汇总播报**：「跳弹 ×3 · 合计 1.2 亿」。
（注意：伤害照常结算，只是不刷原版播报。）

---

## 二、自瞄（Auto-Aim）

### 2.1 三档实现，从轻到重

| 档 | 做法 | 玩家感受 | 工作量 | 联网 |
| --- | --- | --- | --- | --- |
| **A. 弹道吸附**（推荐先做） | 服务端在子弹生成后逐 tick 把速度向量往目标转，限制转向速率 | 子弹"拐弯"飞向敌人 | 小 | 服务端权威，联机可用 |
| **B. 准星吸附** | 客户端 mixin TACZ 的开火调用，把 pitch/yaw 换成目标方向（限制 ±6°） | 准星"被吸"过去 | 中 | 需要客户端装 |
| **C. 完全锁定（主动技能）** | 持续 N 秒：开火直接朝锁定目标，无视准星角度（甚至无视掩体） | 按住左键自动打 | 中 | 服务端校验 |

TACZ 的 `IGunOperator.shoot(Supplier<Float> pitch, Supplier<Float> yaw)` 就是把方向作为参数传进去的，
所以 B 档在客户端是"改两个数"的事，不用碰 TACZ 内部。

### 2.2 A 档实现要点

- 监听 `EntityJoinLevelEvent`，抓 `EntityKineticBullet`，登记到 `Map<UUID, HomingState>`；
- 每个 server tick：取目标（锁定的那个 / 最近敌人），计算期望速度向量；
- 用**最大转向角**限制每 tick 的修正量（例如 12°/tick），避免子弹瞬间拐 180°；
- 命中或超时后移除登记；
- 视觉上 TACZ 的子弹有曳光，拐弯是看得见的。

### 2.3 和跳弹的关系

两者都"找下一个目标"，容易叠加成自动清场：

- 自瞄决定**第一发打谁**；
- 跳弹决定**打完弹谁**；
- 建议：自瞄锁定的目标优先作为跳弹的第一跳，之后按最近原则跳——这样手感是"锁一个、弹一串"。

### 2.4 数值初稿

| 参数 | 初值 |
| --- | --- |
| 吸附最大转角 | 12°/tick（约 240°/秒） |
| 吸附距离 | 32 格 |
| 吸附生效条件 | 目标在准星 ±25° 锥内（A 档） |
| 锁定持续（C 档） | 6 秒 |
| 锁定冷却 | 25 秒 |

---

## 三、元素联动（比跳弹更划算，建议先做）

### 3.1 为什么可行：永生把元素做成了公开 API

`DamageElement` 枚举里每种元素自带两个属性：

```java
FIRE("fire", ModAttributes.IMMORTAL_PLAYER_ELEMENT_MDAMAGE_FIRE,
              ModAttributes.IMMORTAL_ELEMENT_RESISTANCE_FIRE)
```

- `playerMultiplier(entity)` → 玩家元素增伤（乘区）
- `resistance(entity)` → 目标元素抗性（减伤）
- `isElemental()` → 是否吃抗性

而 `BowShot` 本来就有 `element` / `elementMultiplier` 字段，`playerBowShot` 会把它一路带进 `DamageContext`，
所以**只要传对 element，L1（伤害元素化）是零成本**。

状态联动也是公开的 —— `DebuffApplicator` 全是 public：

```java
stackOne(Mob, DebuffType, int[, Entity source])   // 叠层（带归因）
cause(Mob, DebuffType, int[, Entity source])      // 直接施加
causeTicks(...)                                   // 按 tick 施加上限
```

`DebuffType` 有 20 种：BURNING / CHILL / FROZEN / CURSE / BLEEDING / EXPOSED / FRAGILITY /
SILENCE / WEAKNESS / IMPLODED… 基本覆盖了永生的状态体系。

### 3.2 三档联动深度

| 档 | 做法 | 效果 | 成本 |
| --- | --- | --- | --- |
| **L1 伤害元素化** | 命中时把 `element` 塞进 `playerBowShot` | 吃玩家元素增伤、目标抗性、正确的伤害类型 | 极低 |
| **L2 状态联动** | 命中后 `DebuffApplicator.stackOne(...)` | 火→灼烧（接爆燃）、水→寒冷（接冻结）、暗→诅咒… | 低 |
| **L3 视觉** | TACZ 有 `TRACER_COLOR_OVERRIDER_KEY` / `getTracerColorOverride()`，可给子弹设曳光色 | 火焰弹红光、寒冰弹蓝光 | 低 |

### 3.3 元素 → 状态映射（初稿，可改）

| 元素 | 伤害类型 | 附带状态 | 理由 |
| --- | --- | --- | --- |
| PHYSICAL | 物理 | 无 | 默认 |
| FIRE | 火 | BURNING ×1 | 直接接上「灼烧/爆燃」体系 |
| WATER | 水 | CHILL ×1 | 接「寒冷/冻结」 |
| AIR | 气 | EXPOSED 或 WEAKNESS | 风=破防 |
| EARTH | 土 | FRAGILITY 或 SLOW | 土=易碎/沉重 |
| LIGHT | 光 | EXPOSED | 光=标记弱点 |
| DARKNESS | 暗 | CURSE | 暗=诅咒 |

### 3.4 数值注意（很关键）

**射速高的枪不能每发都叠层。** 600 RPM = 10 发/秒，如果每发都 `stackOne`，一秒 10 层灼烧，
`爆燃(8.5%×层数)` 会直接爆表。

规则（沿用"限频不限次数"的老原则）：

- 每个目标、每种状态，独立 **内部冷却 0.5 秒**（可天赋缩短）；
- 单次只叠 1 层，不做"每发多叠"；
- 叠层上限用永生自己的 `DebuffStackLimits`（不要绕过它）；
- 元素伤害本身**不额外乘**，避免和元素增伤属性重复计算。

### 3.5 元素从哪来

三种可选（可组合）：

1. **按枪**：`gunId` → element 的映射表（放我们自己的 config JSON）；
2. **按弹药**：`ammoId` → element（燃烧弹/冰冻弹这种，更符合直觉）；
3. **按枪包命名空间**：整个包一套主题元素（比如某个科幻包全是电/光）。

推荐：**弹药优先，枪兜底**，最灵活。

---

## 四、已定方向（2026-12-07）

- 自瞄：**天赋 = 被动吸附（A 档，不做强锁）；主动技能 = 完全锁定（C 档）**
- 跳弹：仍要做，但排到元素联动之后（钩子已验证，见第一节）
- 元素：优先做（比跳弹便宜），火→灼烧、水→寒冷、暗→诅咒…
- 狙击：**击杀必弹** + 默认**火**（打群），暗留给"暗蚀弹"
- 配件：**只在安全区/局间换**，全免费，倍镜用**可变倍率**

## 六、枪械差异化（只做 5 把）

### 6.1 先解决"从哪来"

你点名的 5 把里，**4 把在官方默认包 `tacz_default_gun`**：

| 你要的 | 默认包里的 id |
| --- | --- |
| AWM | `tacz:ai_awp` |
| M249 | `tacz:m249` |
| HK416 | `tacz:hk416d` |
| Glock 18 | 只有 `tacz:glock_17`（半自动，没有全自动 18） |
| Saiga-12K | **没有**；默认包的霰弹是 `aa12` / `spas_12` / `m1014` / `m870` |

两条路：

1. **软依赖（推荐）**：mod 只按 `gunId` 认枪，玩家自己装枪包。零美术、零版权风险。
2. **自建精简枪包**：只放 5 把，但模型/动画/贴图要自己做（不能直接搬别人的，版权）。

### 6.2 差异化原则：用"动词"区分，不用数值区分

如果 5 把枪只是伤害/射速不同，玩家只会用 DPS 最高的那把。每把枪要回答三个问题：

1. 它让玩家做的**动作**是什么？
2. 它的**签名机制**是什么（只给一个）？
3. 它的**代价**是什么（没有代价就没有取舍）？

### 6.3 五把枪的定位草案

| 枪 | 动词 | 签名机制 | 代价 | 元素 | 状态 | 跳弹/穿透 | 自瞄 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **AWM** | 处决 | 屏息：静止/开镜 0.8s 后首发 +80% 伤害、+30% 穿甲；击杀重置 | 换弹 3.5s、移速 -15%、射速极低 | 光 | EXPOSED | 穿透 2 / 无跳弹 | 弱 |
| **M249** | 压制 | 连续命中叠"压制"（每层目标受伤 +2%，最多 20 层），换弹清空 | 移速 -20%、换弹 6s、持续射击精度下降 | 火 | BURNING（限频） | 无跳弹 | 强 |
| **HK416** | 游走 | 移动射击无精度惩罚；换弹 +30%；击杀后 3s 射速 +15% | 单发伤害平庸 | 气 | EXPOSED | 跳弹 20% | 中 |
| **Saiga / AA-12** | 贴脸 | 3 格内每颗弹丸 +15%；命中带击退；一次扳机只叠 1 层元素 | 远距离伤害骤降 | 土 | FRAGILITY | 无 | 中 |
| **Glock 18/17** | 补刀 | 对 <30% 血目标 +50%；切枪 0.25s；跳弹率翻倍 | 单发低、弹匣小 | 暗 | CURSE | 跳弹 40% | 强 |

### 6.4 三个必须注意的实现细节

**① 霰弹的多弹丸**
`bullet_amount > 1` 时一次扳机 = N 颗子弹 = N 次 `Pre`。元素/压制如果按弹丸叠，会 ×N。
规则：**按"扳机"计一次**，用 `(player, tick, gunId)` 做去重键。

**② 自瞄强度要跟枪绑定**
狙击弱、机枪强——这样"自瞄"不会变成"所有枪都无脑锁"。
实现上用**吸附转向速率**区分，而不是开关。

**③ 签名机制做成配置表**
`gunId → {mechanic, params}` 放 JSON，不要在代码里写 5 个 if。
以后加第 6 把枪只需要加一行配置。

### 6.5 肉鸽深度：枪是底板，词条是构筑

5 把枪 × 随机词条（元素/跳弹率/暴击/穿甲/射速）= 足够的构筑空间，不用堆枪的数量。
建议：**每把枪固定"签名机制"，词条只调参数**，避免签名机制被随机覆盖。

### 6.6 狙击枪：跳弹是它的"群体化"手段

狙击 RPM 低，单体伤害再高也清不动肉鸽的怪群。**跳弹应该成为狙击的 AoE 答案**，而且要和手枪/步枪的跳弹做出区别：

| 枪 | 跳弹规则 | 手感 |
| --- | --- | --- |
| **AWM** | **击杀必弹**（不是概率）：击杀后自动跳向下一个目标，最多 3 跳；屏息首发不衰减 | "处决链"：一枪一个，串着杀 |
| Glock | 概率跳（40%），跳数少 | 补刀时偶尔连击 |
| HK416 | 概率跳（20%） | 锦上添花 |

**为什么击杀必弹而不是概率**：狙击的爽点是"一枪一个"，概率跳会让它变成"抽奖"；
击杀必弹则把"精准"转化成"清场效率"，正好补上 RPM 低的短板。

### 6.7 狙击的元素：火 > 暗（有代码依据）

| | 火（BURNING） | 暗（CURSE） |
| --- | --- | --- |
| 机制 | 分层 DOT，`dealPeriodicDamage` 用**持有者攻击力 × 倍率**结算 | 易伤/增伤类，偏"放大单体伤害" |
| 上限 | 80 层 | 40 层 |
| 打群 | ✅ 每个被跳到的目标都烧，真群伤 | ❌ 只是让单个目标更疼 |
| 数值安全 | 百分比式（攻击力×倍率），天然跟得上京级 | 同上 |

结论：**AWM 默认火**，跳弹每跳叠 1 层灼烧 → 多目标同时燃烧 → 爆燃收尾。
暗留给**弹药切换**（"暗蚀弹"），作为打 Boss 的单体选项——这样"火/暗"不是二选一，而是两套构筑。

### 6.8 配件（满改）的两个硬要求

1. **必须读"改后"属性，不能读基础值。**
   TACZ 的配件通过 `modifyProperty(...)` / `GunProperties` 改伤害、后坐、精度、换弹、弹匣、穿透；
   `EntityKineticBullet.getDamage()` 就是这么取值的。我们接管伤害时要用同一套 API，
   否则"满改"在永生管线里等于没装。
2. **配件不能推翻签名机制。**
   "屏息"不能被某个枪管词条变成常驻；跳弹率、元素也不能被配件改到失控。
   配件只调**参数**（伤害/射速/精度/弹匣/后坐），签名机制是**规则**。

### 6.9 配件方案（已定，2026-12-07）

- **只在安全区 / 局间换配件**；战斗中不换配件，只切倍率。
- 配件**全部免费自由选装**（方案 A：开局发"配件箱"，用 TACZ 原生改装界面装）。
- 倍镜优先用**可变倍率**的（`zoom: [1.25, 6]` 这类），一个键切"打群 / 打单体"。
- 全免费 ⇒ 配件必须是**取舍**而不是升级（见 6.8 的 tradeoff 表），否则人人都装最优解。
- 签名机制读**改后**属性；倍镜倍率放大"屏息"收益。

---


## 七、需要拍板的点

1. **跳弹和穿透**：确定互斥？还是"穿透的每一段都能再触发跳弹"（会很炸）？
2. **跳弹是否穿墙**：不要求视线（爽）还是要求视线（合理）？
3. **元素来源**：按弹药 / 按枪 / 按枪包命名空间？（我建议"弹药优先，枪兜底"）
4. **元素→状态映射**：3.3 那张表要不要改？（尤其 AIR / EARTH / LIGHT 三个）
5. **状态触发频率**：0.5 秒一次够不够？高射速武器要不要再放宽？
6. **播报**：跳弹汇总成一条，还是干脆不播（只跳伤害数字）？
