# 数值安全设计（DESIGN-NUMBERS）

> 适用：永生 × TACZ「枪手」附属 mod。
> 背景：肉鸽后期伤害到 亿(1e8) / 兆(1e12) / 京(1e16) 是常态，而 Minecraft 的伤害入口是 `float`。

---

## 1. 三个硬事实（来自源码，不是猜测）

### 1.1 永生的伤害最终转 `float`

```java
public static float damageAmount(double value) {
   return value > 0.0 ? (float)Math.min(Float.MAX_VALUE, value) : 0.0F;
}
```

- 上限 3.4e38（京 1e16 离上限很远，**不会溢出**）；
- 但 float 只有 24 位尾数：

| 量级 | float 最小步进 |
| --- | --- |
| 1e8（亿） | 8 |
| 1e12（兆） | 65,536 |
| 1e16（京） | **1,073,741,824（≈10.7 亿）** |

- 聊天播报用的是 `context.getCalculatedDamage()`（double），**所以「显示」和「实际打进血条」后期会对不上**。

### 1.2 防御是比例式 + 80% 上限

```java
double reduction = def / (def + 1555.0);
return defenseCapped() ? Math.min(reduction, 0.8) : reduction;   // Mob 吃 80% cap，玩家不吃
double effectiveDefense = Math.max(0, defense * (1 - ignoredDefenseFraction) - ignoredDefense);
```

- 比值式 → **不会因为伤害到京而失效**（这点作者做得对）；
- 但常数 1555 把防御的"有效区间"钉在 0~1e4：**防御词条后期退化成固定 20% 减伤**；
- flat 穿透（`ignoredDefense`）到 1555 就把防御清空，**再往上全是溢出** → 穿甲必须做百分比。

### 1.3 TACZ 一发子弹最多两次伤害

```java
parts.hitPart().hurt(source1, damage * (1 - armorIgnore));  // 两段
parts.hitPart().hurt(source2, damage * armorIgnore);
```

每段前都 `invulnerableTime = 0`，所以都会真的打进去。两次 float 取整 = 两次误差。

---

## 2. 硬性约束（写代码时逐条对照）

| # | 约束 | 原因 |
| --- | --- | --- |
| N1 | 伤害计算全程 `double`，**只在最后一次 `hurt()` 前转 float** | 避免多次取整累积 |
| N2 | 转 float 前：`Double.isFinite(v)` + `clamp(0, 1e18)` | 防 Inf/NaN 传播 |
| N3 | 不许把多个目标伤害"先加总再结算" | 京级 double 加法会丢低位 |
| N4 | 穿甲只做**百分比**（`ignoredDefenseFraction`），不做 flat | 1555 常数会让 flat 变成废物 |
| N5 | 天赋/装备数值一律**百分比或乘区**，禁止固定值进后期 | 1e16 面前 +5000 = 0 |
| N6 | 治疗/吸血一律按**最大生命百分比** | HP 也是 float，固定治疗后期无效 |
| N7 | 成长用 `pow` 时必须带层数上限或软上限 | `pow` 溢出 → Inf → `Inf*0` = NaN |
| N8 | 每个乘区外面包 `isFinite` 检查 | 同上 |
| N9 | 显示层与计算层分离（万/亿/兆/京 只在 UI 格式化） | 显示不参与战斗 |
| N10 | 一发子弹只结算**一次**（不保留 TACZ 的 AP/非 AP 两段） | 减少取整与双播报 |

---

## 3. 会出问题的写法（反面清单）

```java
// ✗ 固定值进后期
damage += 5000;
// ✗ 在 float 里累加
float total = 0; for (...) total += hit;
// ✗ 防御做减法
damage = damage - defense;              // 可以变负 / 也可以毫无意义
// ✗ 乘区无保护
damage *= Math.pow(10, level);          // level 大了直接 Inf
// ✗ 直接信 TACZ 的 float 字段做运算
double x = event.getBaseAmount() * 1e10; // 基数是 float，精度已经丢了
```

---

## 4. 枪手专属的附加规则

1. **跳弹每跳独立计算**，不把整条链的总伤害加起来再分摊；
2. 跳弹衰减用乘法（0.75^n），天然有界，但**跳数上限必须硬编码**（建议 ≤ 6）；
3. 自喵/吸附只改方向，不改伤害；
4. 所有"每层 +x%"类天赋，层数上限写死（建议 ≤ 20）；
5. 与 TACZ 的 `pierce` 互斥：跳弹触发时吞掉穿透，否则 `pierce × 跳弹` 会指数膨胀。

---

## 5. 自检清单（每个伤害相关 PR 过一遍）

- [ ] 所有中间变量是 `double`？
- [ ] 只有一次 `(float)` 转换，且在 `hurt()` 前？
- [ ] 有 `isFinite` / `clamp`？
- [ ] 没有 flat 穿甲、没有 `damage - defense`？
- [ ] 多目标没有先加总？
- [ ] 测试过 1e8 / 1e12 / 1e16 三个量级？
- [ ] 聊天显示数字与实际掉血一致（允许 float 取整误差，但要在 UI 上体现为同一个数）？
