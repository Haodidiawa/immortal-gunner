# immortal-tacz 新会话交接（2026-12-08 21:42）

## 最新生效修改（优先于下方历史记录）

- 22:03:44 Forge隔离世界中四组真实AttributeInstance + 核心DamageContext公式模拟通过：固定枪基础94.5、防御1000、无爆头无暴击；无加成panel94.5→伤害57.513699；普通KEEN_BLADE等效+20和MULTIPLY_BASE15%后panel131.675→80.138796；收藏品72 +16后panel110.5→67.251468；两者叠加panel150.075→91.337231。这是按原版天赋参数注入真实属性的公式对照，不是实际选卡/授予藏品/射击的端到端测试。最终自测PASS checks=159，JAR624977 bytes。

- 21:58继续复核：子弹生成时保存 `ImmortalGunPanelAttack` 和完整枪栈 `ImmortalGunShotStack`；命中通过作用域ThreadLocal读取开枪面板与该枪锻造，避免飞行中切高攻刀剑混入旧弹基础攻击/锻造。普通额外增伤、元素/目标防御仍按原版命中时结算（并非冻结所有buff）。修复四狙漏用treasureHeadshot增量。此项构建成功，最终回归见后续结果。
- 21:52伤害波动排查：修复GunAttackBonus.sync仅按UUID/APPLIED缓存跳过实际modifier检查的问题。核心重置/死亡clone若移除实际基础攻击，同额下次命中现在能重新补回；重复sync不叠加。增加属性清空恢复/同UUID新AttributeInstance测试，实际Forge自测PASS checks=157。
- GunDamage每发新增 `[immortal-gunner:damage]` 诊断记录：gun/target实体类型与ID、panel、枪基攻、养成、rate、突破、暴击倍率、extra/元素、防御/固定与百分比穿甲/抗性、extension、calculated、目标hp前后。未记录玩家名称/背包。没有朋友旧版日志，无法认定此问题就是6000→几十唯一根因。
- 核对核心DeathResolve：同一战斗内死亡次数n令伤害独立乘2^n（Incoming事件）；换战斗作用域重置。爆头与暴击和目标防御/抗性仍正常参与倍率，不应一律抹平。

- 依据Downloads两份官方文档与实际核心JAR核对：TACZ物品无法直接通过 `ModWeaponItems.register` 注册成WeaponItem（继承链不兼容）。新增 `GunHeldTreasureMixin`，对枪械扩展 TreasureRuntime 的 heldWeaponAttackBonus 与 collectRarity 两处判定，使用枪栈有效品质；+4/+16/+50继续交给原版属性modifier处理，不在子弹上重复补攻。规则在 `GunWeaponCompatibility`；当前只覆盖这些已核实入口，不意味着所有具体武器被动均开放给枪。
- 已确认原版+16分支对应收藏品72，RARE优质或DIVINE稀有；不是普通/优质。收藏品71在COMMON劣质或UNCOMMON普通时+4；73在有效品质≥LEGENDARY史诗时+50（优先且不叠）。
- 枪手常驻移速现为真正的百分比+20%（MULTIPLY_TOTAL）；旧代码误用了固定加数，已纠正且会替换已有同UUID modifier。防御仍+500，开局Kar98与弹药箱保持。
- 保命现在为活着且生命严格低于50%时自动检测：回血20%最大生命、加速100%持续3秒、CD60秒。移除了旧的“低于20%且将受致命伤害”与伤害截断机制。换职业/死亡时清除临时加速。基础擦伤4格、扩散6格/75%保留。
- 穿甲核对：GunDamage→PlayerDamage.rate自动读取面板固定穿甲；原版收藏品167重楔在ImmortalDamageEvent.Pre自动追加10%穿甲，不应手动重复（否则19%）。白血刃50%属于具体武器专属被动，不复制给枪。
- 修复主动icon/title映射：icon=gunner_active，title=擦伤子弹。同步职业与技能文本。
- 最终构建49源成功，JAR `dist/immortal_gunner-0.1.0.jar` 620400 bytes；2026-12-08 21:41:20隔离实际Forge世界内回归 `progression selftest PASS checks=155`。包括持枪品质bonus规则、保命阈值/CD边界和核心穿甲组合公式；未进行新一轮用户面板+16与保命实战A/B，勿将纯规则测试当成面板端到端已验证。
- 官方资料已解压到 `reference-official-20261208/`，原包位于Downloads。正式mods目录未部署；前一次发朋友的JAR仍为旧版，需以此版替换。


工作区：`D:\\dsh-main\\immortal-tacz`。构建：`powershell.exe -NoProfile -ExecutionPolicy Bypass -File build.ps1`。隔离测试：`tools\\run-poc.ps1 -ProgressionSelfTest -QuickPlayWorld '<隔离存档名>'`。不要修改 `test-instance/tacz/tacz_default_gun`：它是junction，指向DeceasedCraft用户枪包。

## 已完成且验证过的主要底盘

- 四狙Kar98K/M700/AWP/M95接入永生奖励池、商店池、品质、枪手射击和轻重差异；2026-12-08用户要求伤害大幅削弱，当前基础攻击18/22/30/42，枪械爆头统一2倍；自动按层2.7补攻已移除。
- 用户明确要求难度五开局Kar98大致普通僵尸两枪/爆头一枪。计算文档 `balance/SNIPER-NERF-20261208.md`，该值按Common无升阶、单人援助难度5初层；旧枪若已有星级不会回退。
- 三枚GUNNER专属天赋已注册并在GUI显示（用户已确认）：精准回收、扩散弹头、引力坍缩。126? 具体参数见 `GunnerTalents.java`。
- 开局枪手Kar98+全类型创造弹药盒，通过原版`StartingLoadoutService.registerModifier`。
- 获取保障：个人战斗武器奖励40%四枪池、60%原版武器池；连续三次miss则第四次武器奖励保枪；runId重置。枪手在线时共享商店强行补狙击枪商品。首次本局领取Boss模板奖励时额外发一次专属卡（是任意Boss模板首次，不是严格“主线第一Boss”）。
- 26项回归养成，47项四狙、53项开局装备、59项奖励/Tooltip历史回归曾通过；现最新统计/道具还未完整build。
- 近战效果：普通弹物理、主动火焰+擦伤；半径2全体敌对Mob，各50%；扩散天赋4格/75%。

## 当前主任务（用户授权）：实现12个通用枪械收藏品

文件：[balance/GUN-TREASURES-DESIGN.md](balance/GUN-TREASURES-DESIGN.md)写了六维及数值。ID 21001-21012、独立namespace `immortal_gunner`。品质名真实映射：UNCOMMON普通2、RARE优质3、DIVINE稀有4、LEGENDARY史诗5、EPIC传说6、MYTHIC神话7。原版收藏品`TreasureService`是世界团队共享ID拥有态、重复同ID不叠；这12道具是枪械通用，决不全局修改`IMMORTAL_ATTACK_DAMAGE`，否则刀剑也会获得。

### 已存在的收藏品物品/catalog文件

- `src/main/java/com/bluefish/immortalgunner/GunTreasureItems.java`：独立DeferredRegister IDs 21001-21012。
- `GunTreasureItem.java`：extends原版TreasureItem，null全局effect，noExchange。
- `mixin/GunTreasureCatalogMixin.java`：合并原版ModTreasureItems all/byId/registrationEntries，进原版掉落池。
- 12模型/lang/暂时复用的小纹理：`assets/immortal_gunner/`。Agent写的交接`art/GUN-TREASURE-ICONS-HANDOFF.md`。
- `ImmortalGunnerMod`已注册枪械DeferredRegister。
- `balance/GUN-TREASURES-DESIGN.md`详细12件设计、叠加上限：爆头+.75、reload+.50、弹容+.40、伤害+.40、bolt+.50、RPM+.30。

### 收藏品当前实现状态（2026-12-08 18:xx）

- 服务端 `GunTreasureStats.forHeldGun(player, stack)` 已限定：必须为TACZ枪并且与主手栈相同；使用 `TreasureService.acquiredIds(player)` 并过滤21001-21012。`TaczBridge`的通用枪伤害/爆头读取子弹spawn时快照，避免射击后换枪改变弹丸伤害；四把自定义枪路径仍只乘一次。注意基础 Immortal Treasure API 的具体底层数据仍来自团队共享 `TreasureSavedData`，`acquiredIds(player)`接口形态不代表个人拥有，项目设计仍按团队共享接受。
- RPM重复hook问题已处理：从 `mixins.immortalgunner.json`移除不存在的 `GunDataTreasureMixin`，只保留 `SniperRpmMixin` 一个 `GunData.getShootInterval` hook；保留原生 interval，持枪时四狙用profile周期、所有枪叠加射速bonus，周期不低于50ms。客户端通过 `ClientTreasureCache`读取动画/RPM显示。
- reload/bolt 脚本加成仅主手玩家栈应用；容量由既有 `GunScriptCapacityMixin` 和 `GunCanReloadCapacityMixin`使用配件后基础容量加收藏品cap；技能爆头返弹按容量限制。
- selftest新增容量+40%封顶与12件bonus合计断言。隔离构建通过（45个Java源，`dist/immortal_gunner-0.1.0.jar`）。隔离客户端最近一次输出 `progression selftest PASS checks=132`，但该轮启动早于最后一轮RPM客户端兼容编辑，最后产物尚未用全新启动完整复测；需下轮复跑。
- 纹理路径、收藏品存取档/掉落名单实际GUI确认、容量reload端到端，以及其它任意TACZ武器的爆头原生倍率交互尚需实际游戏验证。不要宣称全完成。


### 构建/测试情况

- 2026-12-08 已移除失效Mixin descriptor，隔离Build成功输出JAR（855,958 bytes，最终源码）。
- 2026-12-08 18:02 隔离测试日志 `logs/latest.log` 记录 `progression selftest PASS checks=132`（上一版收藏品/rpm修复）。
- 2026-12-08 18:14 后将全部TACZ枪械切入Immortal近战伤害管线；通用枪保留TACZ事件原生单发伤害，通过 `nativeDamageRate = TACZ base damage / gun base attack` 映射到Immortal攻击率，再走PlayerDamage.rate。所有枪械均标记 `MeleeOrigin.BOW_ARROW`。通用分支保留TACZ子弹生命周期、仅更改其Pre事件取消并改由永生结算；只有定制狙击继续丢弃原弹，避免普通枪穿透事件重复命中。
- 最终源码构建通过，JAR 856,222 bytes。12/08 最终游戏自测客户端启动停在进入世界之前，未见 PASS/FAIL 标记，已停止；因此这些改动尚未完成游戏内回归。新测试中加入generic damage normalization数学断言，但 PASS待复跑。
- 通用枪使用此DamageContext也会让 `ForgeAffixEffects` 等检查近战/攻击的通用命中效果有机会生效；那些依赖当前永生WeaponItem的特定锻造词缀不会因此自动等同装备永生近战武器。
- Mixin准备与游戏world启动曾成功；客户端后续测试脚本会持续打开用于人工游戏，因此以日志PASS标记为准，不要求脚本退出码。
- 测试启动器会进入交互单人游戏流程；检查日志中PASS标记，完成后正常关闭实例，勿误改junction `test-instance/tacz/tacz_default_gun`。
- 编译仍有 ImmortalGunnerMod 调用已弃用 Forge API 的提示，不影响当前build。

## 图标工作完成（2026-12-08 18:xx）

- 21001—21012 全部替换为独立生成的128×128 PNG，在 `assets/immortal_gunner/textures/item/treasures/`，物品模型仍指向对应 `immortal_gunner:item/treasures/<ID>`。
- 2026-12-08 后续补齐职业3个专属天赋图标 `gunner_precision/diffusion/collapse.png`，主动技能 `gunner_active.png`，路径位于 `assets/immortal/textures/gui/profession/icons/`；主动技能icon改为 `gunner_active`。
- 按用户反馈“0难度前期换弹/射速过慢”，已加快四狙RPM：Kar98 320、M700 285、AWP 205、M95 180；目标拉栓/换弹参数也优化（见 `SniperProfiles.java`）。换弹收藏品21002/7/9/11/12分别加到8/12/16/20/20%，射速类21006/9/11/12改为6/8/10/10%，具体见平衡表。最终隔离build通过；需用户下局确认手感是否合适。
- 修正 `ProfessionActive.displayDescription`/`description` 的GUNNER分支，主动详情页说明不再复用其他职业；同步更新职业核心描述。
- 重新build通过（请读当前构建状态）；最终jar发布前仍需可选启动核对UI真实渲染。
- 隔离Build通过，JAR 672,931 bytes。视觉展示仍需用户完整一局时确认。
- 生成提示/主题记录在 `art/GUN-TREASURE-ICONS-HANDOFF.md`；原始生成图留在 `art/ark-img-*.jpg`。

## 枪手职业特色调整（2026-12-08 19:xx）

- 用户提出：选择狙击手时移速+30%、防御+500、开局98K与弹药箱、擦伤范围4格、低血保命并移速+100%。
- 已接入 `GunnerCoreBonuses`：枪手职业持续加原版移动速度+30%与Immortal defense+500；低血保命中回复20%最大生命作为立即恢复（未额外永久加生命上限）。开局98K/全类型创造弹药箱此前已存在。基础擦伤范围GunnerActive.GRAZE_RADIUS=4，扩散弹头天赋当前加强至6格/75%。
- `GunnerActive` 添加低血≤20%且下一次伤害将致死时触发，冷却60秒；将该次伤害削减到最多1血，再回复20%最大生命并加速3秒×2。开局/简述已同步。隔离build通过，jar 616,286 bytes；未完成新版本游戏内验证。
- 狙击枪 ADS/换弹减速现分profile参数：轻枪 Kar98 .06/.04，M700 .09/.06；重枪 AWP .15/.09，M95 .18/.12；持枪减速保留。较上回文档记载的数据为最新源值。

## 燃烧机制核查（2026-12-09 15:xx）

- 主动擦伤弹有效命中后主目标与有效擦伤目标各调用一次 `DebuffApplicator.stackOne(BURNING,5秒)`；相同目标再叠层间隔500ms。原版 DebuffApplicator 取 max(当前剩余时间, 5秒)，连续命中会刷新回至少5秒但不累加时间。DebuffType.BURNING周期80 tick，即4秒一次；燃烧层数×0.03读取当前归属玩家的永生攻击属性。因此停火后约5秒自然消失；持续射击、多个敌人各自刷新、原本无限时长烧伤可让状态看起来一直存在；燃烧跳伤本身并无枪手独立间隔计时器。

## 当前封包（2026-12-08 20:17）

- 最终隔离构建通过，产物 `dist/immortal_gunner-0.1.0.jar`，616,286 bytes。Jar已核对含 `GunnerCoreBonuses`、`GunnerActive`、更新图标资源和 mixin配置。仍未替换正式游戏目录。
- 已查“苍穹落幕太刀”这轮日志：19:57—20:08枪手拿M95命中，基线attack=63.00；20:07:38之后attack=126.50，提升63.50。用户确认理论该道具给 `32 × 当前区域数(1)`，所以可归因+32已反应；另有+16没有体现在玩家面板/待单独查。日志中仍有正式武器当前手持条件疑问。
- 本轮枪手核心职业、低血保命、范围4格、图标均已包含于最终Jar；仍需在真正跑的实例中验证低血保命和基础移速/防御。

## 下轮待办

1. 用户完成一局后读 `logs/latest.log` 验证最终新增的枪手机制、图标实际渲染。
2. 单独调查“苍穹落幕太刀”的+16：其实际持有条件、攻击修正是否只用于永生近战；在持M95时玩家面板不显示加值，枪械最终伤害是否另接属性需确认。
2. 用最终JAR复跑 `tools\\run-poc.ps1 -ProgressionSelfTest -QuickPlayWorld '<新隔离存档名>'`，采集PASS与退出结果；修复当前运行后需重建再测。
2. 实测三人/两人环境确认 `TreasureService.acquiredIds(player)` 是否依然团队共享（设计目前明确接受共享，但测试验证不能误称个人所有）。
3. 收藏品3D模型/真实纹理映射、保存读档/抽取/交换锁定在GUI与掉落中确认。
4. 检查所有TACZ枪的原生爆头倍率与Treasure delta组合是否预期；弹匣容量attachments→满弹canReload→弹药返还完整端到端验证。
5. 可选兼容性：无TACZ客户端/专服启动验证；警告中的旧Forge API可后续升级。
6. 正式游戏目录尚未替换JAR；只有隔离dist产物。
