# 双线协作接口约定（我 × GPT）

> 目的：两个智能体同时改同一个 mod 工程，靠"文件所有权 + 固定签名"避免冲突。
> 双方都改完后由 lead（我）统一接线、构建、进游戏验证。

## 1. 文件所有权（硬规矩）

| 文件 | 所有者 | 说明 |
| --- | --- | --- |
| `TaczBridge.java` | **lead** | TACZ 命中 → 永生管线、元素、擦伤 |
| `GunAttackBonus.java` | **lead** | 开枪时补攻击力（层数缩放） |
| `GunnerActive.java` | **lead** | 主动技能充能/装填 |
| `mixin/*` | **lead** | 职业注入、技能框架、HUD |
| `GunnerTalents.java` | **GPT** | 6 个枪械天赋（注册 + 效果计算） |
| `GunTreasures.java` | **GPT** | 4 个枪械藏品（注册 + 拥有状态 + 效果） |
| `GunTreasureItems.java` | **GPT** | 藏品物品注册（如需） |
| `INTERFACE.md` / `README.md` / `DESIGN-*.md` | 谁改谁说明 | 改前先看有没有人正在改 |

**双方都不要改对方的文件。** 需要新增调用点时，由 lead 在自己的文件里接。

## 2. 天赋侧（GPT 实现，lead 调用）

文件：`src/main/java/com/bluefish/immortalgunner/GunnerTalents.java`

必须提供这些 **public static** 方法（lead 会在桥接里调用）：

```java
/** 在 mod 构造时调用一次：把 Talent 记录反射加进 Talent.ALL（theme = GUNNER）。 */
public static void register();

/** 这颗子弹的最终伤害倍率（1.0 = 不变）。 */
public static double damageMultiplier(ServerPlayer player, String gunId, boolean headshot);

/** 擦伤参数覆盖（没有天赋影响时返回默认值）。 */
public static double grazeRate(ServerPlayer player);
public static double grazeRadius(ServerPlayer player);
public static int    grazeMaxTargets(ServerPlayer player);   // 默认 1

/** 可选：命中后的额外效果（灼烧层数之类）。 */
public static void onGunHit(ServerPlayer player, LivingEntity target, String gunId, boolean headshot, double damage);
```

约束：
- 只读取 `ProfessionService.has(player, Talent)` 之类的公开 API，不碰 `TaczBridge` 内部状态
- 数值只做**乘区/百分比**，不做固定值（见 `DESIGN-NUMBERS.md`）
- 天赋 id 用 `gunner_` 前缀，例如 `gunner_steady_breath`

## 3. 藏品侧（GPT 实现，lead 调用）

文件：`GunTreasures.java`（拥有状态 + 效果）、`GunTreasureItems.java`（物品注册）

```java
public static double attackMultiplier(ServerPlayer player);   // 枪械攻击力乘区
public static double critChanceBonus(ServerPlayer player);    // 暴击率加成（百分点）
public static double critDamageBonus(ServerPlayer player);    // 暴击伤害加成（倍率部分）
public static double burningDamageBonus(ServerPlayer player); // 灼烧 DOT 加成
public static boolean forceCrit(ServerPlayer player, int shotIndex); // 每 N 发必暴
```

约束：
- 物品注册用 `DeferredRegister<Item>`，在 mod 构造里通过
  `FMLJavaModLoadingContext.get().getModEventBus()` 拿到总线后 `register(bus)`（**不要改 `ImmortalGunnerMod` 的构造签名**）
- 拥有状态写进 `ProfessionService.data(player)`（和剑术师/枪手技能一致，会随存档走）
- 稀有度颜色/提示可以复用永生的 `ImmortalRarity` 与 `TreasureItem`，但**不要往 immortal 的 DeferredRegister 里塞**

## 4. 构建与验证

- 构建命令（两边通用）：
  ```
  powershell.exe -NoProfile -ExecutionPolicy Bypass -File D:\dsh-main\immortal-tacz\build.ps1
  ```
  `build.ps1` 会编译整个 `src/main/java`，新增文件自动包含。
- **改完必须能编译**；编译不过不要提交给对面。
- 进游戏验证由 lead 做（测试实例 `tools\run-poc.ps1`）。

## 5. 两个编码红线（重复三遍）

1. Java 源码 **UTF-8 无 BOM**；不要用 `Set-Content -Encoding UTF8`（PS 5.1 会加 BOM，javac 直接报错）
2. `build.ps1` 保持**纯 ASCII**；MC 的方法名保持 `m_xxxxx_`（SRG），不要"美化"
