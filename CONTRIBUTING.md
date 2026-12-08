# 贡献指南（CONTRIBUTING）

感谢参与 **Immortal Gunner（烈焰狙击手）**。

这是一个给 Minecraft 模组《永生·零 溯忆》做的附属 mod：新增第 13 个职业「烈焰狙击手」，并把 TACZ 的枪械接进永生的伤害/养成系统。

---

## 1. 先决条件

| 依赖 | 说明 |
| --- | --- |
| Minecraft **1.20.1** + **Forge 47.4.23** | 运行环境 |
| 《永生》模组（immortal） | **不随本仓库分发**（All Rights Reserved），需自行安装 |
| TACZ（Timeless & Classics Guns: Zero）1.1.8 | 枪械本体，同样需自行安装 |
| JDK 17 | 构建用，不需要 Gradle |

> 本仓库**只包含附属 mod 的源码**，不包含、也不分发《永生》本体或其资源。

---

## 2. 本地构建

`build.ps1` 默认写死了作者本机的路径。**第一次构建前，请改这两行**：

```powershell
$immortal = (Get-ChildItem 'D:\000\.minecraft\versions\1.20.1-Forge_47.4.23\mods' -Filter 'immortal-*.jar' | Select-Object -First 1).FullName
$tacz     = (Get-ChildItem 'D:\DeceasedCraft_CB-5.11.17\.minecraft\versions\DeceasedCraft_CB\mods' -Filter 'tacz-1.20.1-*.jar' | Select-Object -First 1).FullName
```

改成你自己整合包里的对应 jar 路径，然后：

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

产物在 `dist/immortal_gunner-0.1.0.jar`。

> 构建不依赖 Gradle、不联网：classpath 用本机已有的 Forge 库
> （`libraries\net\minecraft\client\...\client-*-srg.jar`、`forge`、`mixin` 等）。

---

## 3. 目录结构

```
src/main/java/com/bluefish/immortalgunner/
  ImmortalGunnerMod.java       mod 入口（无参构造，FML 要求）
  TaczBridge.java              TACZ 命中 → 永生伤害管线
  GunDamage.java               自建 DamageContext（文案/命中规则）
  GunProgression*.java         枪械品质/升阶/锻造接入
  GunnerActive.java            主动技能「擦伤子弹」充能
  GunnerTalents.java           枪手专属天赋
  mixin/                       对《永生》内部类的注入
src/main/resources/            mods.toml / mixin 配置 / 贴图 / 语言
balance/                       数值表与设计文档（CSV + MD）
tools/                         构建辅助脚本（不含游戏本体）
```

设计文档：`README.md`、`DESIGN-*.md`、`INTERFACE.md`、`balance/*.md`。

---

## 4. 编码规范（血泪教训）

1. **Java 源码必须是 UTF-8 无 BOM**。
   用别的工具写时注意：PowerShell 5.1 的 `Set-Content -Encoding UTF8` 会加 BOM，javac 会直接报错。
2. **`build.ps1` 保持纯 ASCII**。PS 5.1 会把无 BOM 的 `.ps1` 按 ANSI 读，中文注释会让路径变乱码、找不到 jar。
3. **MC 方法名保持 SRG（`m_xxxxx_`）**。我们不经过 ForgeGradle 的 reobf，直接对 SRG 类编译，改成可读名字会在运行时 `NoSuchMethodError`。
4. **Mixin 的 `@Inject(method = ...)` 遇到重载必须写完整描述符**，否则会注入到错误的重载上（例如 `cooldownSeconds(I)` 与 `(Profession,int)`）。
5. **不要在 mod 构造器里修改 `Talent.ALL`**：永生会在自己的 `<clinit>` 里遍历它，并发修改会抛 `ConcurrentModificationException`，导致整个 mod 加载失败。要加天赋请通过 `ProfessionItemsMixin`（挂在 `ProfessionItems.<clinit>` HEAD）。
6. **数值只用乘区/百分比**，不要写固定值；后期伤害到「京」级时固定值等于 0（见 `DESIGN-NUMBERS.md`）。

---

## 5. 提交与 PR

1. Fork 本仓库，从 `main` 拉分支：`feat/xxx` 或 `fix/xxx`
2. 改完确保 **`build.ps1` 能编译通过**
3. 提 PR，描述里写清楚：
   - 改了什么、为什么
   - 有没有跑过游戏内验证（截图/日志更好）
   - 是否触碰了《永生》的 mixin 注入点（这类改动最容易随版本失效）
4. 我会 review 后合并；不确定的设计可以先开 Issue 讨论

### 不要提交

- 《永生》或 TACZ 的 jar、资源、反编译产物
- 游戏日志、存档、`test-instance/`、`dist/`
- 任何个人密钥、token、服务器地址

---

## 6. 测试

仓库里的 `tools/run-poc.ps1` 会用一个隔离的 `gameDir` 启动测试实例（mods 用硬链接，不碰你正式存档）。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\run-poc.ps1
```

进游戏后：选择「烈焰狙击手」→ 拿 AWM → 按技能键（默认 **V**）装填擦伤子弹 → 开枪验证。

---

## 7. 沟通

- 功能建议 / Bug：开 **Issue**
- 涉及《永生》内部注入的改动：PR 里请注明你验证过的《永生》版本（当前：公测 V1.3-hotfix1）
