# Basket Manager 2015 原始 APK 与当前实现全面对比报告

> 本文档将全新反编译分析得到的原始 APK（`com.blank.bm15pro` v40，详见 [FRESH_APK_ANALYSIS.md](./FRESH_APK_ANALYSIS.md)）与当前仓库 `app/src/main/` 中的 Kotlin + Jetpack Compose 重构实现进行逐模块对比。

---

## 1. 总体还原度总览表

| 子系统 | 还原度评级 | 核心结论 |
| :--- | :--- | :--- |
| **名册数据 (`rosters.csv`)** | **Exact (100%)** | `app/src/main/res/raw/rosters.csv` 与原始 APK 字节级完全一致（35,002 字节，570 名球员）。 |
| **球队与初始工资帽** | **High** | 30 支球队划分与绝大多数工资帽一致，仅 `NYK` 与 `BRO` 初始工资帽由 `85M` 变为 `80M`。 |
| **比赛模拟与轮盘赌 (`Rulete`)** | **Partial** | 沿用了事件链与 `Rulete` 思路，但回合数（`120`→`190`）、部分概率/倍率、小数累加机制、加时与四节拆分、球星加成位置均发生改动。 |
| **球员评分、位置权重与排阵** | **Partial** | `calculateAverageSkill` 缩放公式一致，但 8 项位置权重表多处微调，`LineupOptimizer` 门槛与替换逻辑简化，PER 公式被完全重写。 |
| **赛季状态机与休赛期流程** | **Divergent** | 第 1～225 日与 226/234 日基本对齐，但 **227～233 日（续约、交易日、选秀、自由市场）的比赛日编号与顺序发生错位**，且缺少交易截止日/自由市场关闭校验。 |
| **季后赛赛制与赛程** | **Partial** | 同为 4 轮 Bo7，但主场制由原版 **2-3-2** 改为 **2-2-1-1-1**；晋级与次轮主场判定、赛程生成方式（硬编码 24 周 vs 动态生成）不同。 |
| **球员发展与退役** | **High / Divergent** | 10 天一轮的成长/衰退公式几乎 1:1 还原；但第 226 日退役模型被重写为按年龄+总评阶梯概率，与原版人数动态调控公式不同。 |
| **选秀系统** | **Partial** | 新秀池 90 人与首轮/次轮薪资阶梯高度还原；但乐透区间由前 **16** 顺位（4 组×4 队）改为前 **14** 顺位，且新秀生成公式与潜力分布不同。 |
| **经济、合同与自由市场** | **Partial** | `ContractEngine` 保留了原版四次方薪资公式并新增忠诚度折扣，但 `FreeAgencyEngine`（AI 签约）使用了全新分段式估值，与 `ContractEngine` 脱节；工资帽上限从 `85M` 放宽至 `120M`。 |
| **交易系统 (`Trade`)** | **Divergent** | `Player.marketValue` 公式一致，但原版 `TradeFragment` 的「3%–12% 盈余窗口」「AI 位置深度保护」「选秀权动态估值」「第 231 日最小 7 人」等核心规则均未完全还原。 |
| **数据持久化与 UI/UX** | **Modernized** | 从自研反射 ORM + Drawer/Fragment 全面重构为 SQLite Helper + Compose M3 + 底部/侧边导航，体验大幅现代化，但 `Challenges` 与多语言尚未接入，且存在少量 UI 逻辑 Bug。 |

---

## 2. 逐模块深度对比

### 2.1 名册数据与球队配置
- **名册文件**: `diff -u` 确认 `app/src/main/res/raw/rosters.csv` 与 APK 完全一致（570 名球员：30 队 464 人 + 自由球员 106 人）。
- **解析差异**:
  - 原版 `Create.createPlayersByFile` 通过反射按表头动态映射 `Roster` 字段，默认 `stateForm = rand(30, 70)`；
  - 当前 `RosterParser.kt`（L1–95）按固定列序解析，默认 `stateForm = Random.nextInt(45, 75)`。
- **球队工资帽差异**:
  - 原版 `Constant.java` 中 `BRO` 与 `NYK` 为 `85,000,000`；当前 `Team.getDefaultSalaryCap`（`Team.kt` L14–24）将二者归入 `80,000,000`。

### 2.2 赛程生成 (`SeasonCalendar` vs `SeasonCalendarEngine`)
- **原版 (`SeasonCalendar.java`)**: 硬编码 24 周共 **1,230 场**比赛，严格保证每队 41 主 41 客，第 `88, 89, 90` 日固定为全明星休赛日（0 场比赛）；新赛季复用常规赛赛程框架。
- **当前 (`SeasonCalendarEngine.kt` L1–135)**: 动态生成 82 场（同赛区 4 场 + 同分区非赛区 3/4 场 + 跨分区 2 场）共 1,230 场，分布于 `1..166` 日（全明星日不再固定无比赛），每年重新随机生成。

### 2.3 球员评分、位置权重与阵容优化 (`Player` / `Lineup`)
- **位置权重表 (`getBaseOfPosition`)**:
  - 原版（`Setting.java`）与当前（`Player.kt` L137–197）在 `calculateAverageSkill` 的 `(sum / 1.5) - 19` 缩放和 `[40, 99]` 钳位上一致，但权重表存在明显差异。例如：
    - `PG`：原版 `INT=15, REB=20`，当前 `INT=25, REB=14`；
    - `SG`：原版 `INT=25, EXT=35, PAS=30`，当前 `INT=27, EXT=33, PAS=28`；
    - `C`：原版 `INT=35, EXT=15, PHY=31, PAS=18`，当前 `INT=35, EXT=14(EXT), PHY=34, PAS=16`。
  - **影响**: 同一名球员在原版与当前实现中的 `overallRating`、`attackRating`、`defenseRating` 会出现 1～3 点的偏差。
- **比赛估值 (`getMatchValue`)**:
  - 原版 `Player.getMatchValue` 使用 `age / rand(2, 3)`；当前 `Player.kt`（L98–104）固定为 `age / 2.5`。
- **AI 排阵 (`Lineup` vs `LineupOptimizer`)**:
  - 原版先以 `rand(45, 55)` / `rand(25, 35)` 体力门槛筛选主位置，再执行**双位置球员跨位最优替换**；当前 `LineupOptimizer.kt`（L1–102）使用固定门槛 `40/30`（首发）与 `20`（替补），取消了双位置置换步骤。

### 2.4 比赛模拟与轮盘赌 (`Simulate` + `Rulete` vs `MatchSimulationEngine` + `RuleteEngine`)
- **核心参数对比**:
  | 机制 | 原始 APK (`Simulate.java`) | 当前实现 (`MatchSimulationEngine.kt`) |
  | :--- | :--- | :--- |
  | 常规回合数 | `120` 回合（主客各 60） | `190` 回合 |
  | 加时机制 | 每次 `+5` 回合；记录常规赛末比分差 | 每次 `+8` 回合；若仍平局随机主队 `+1` 罚球 |
  | 四节比分拆分 | 随机 3 组百分比分配常规得分，加时单独计算 | 按总得分分配（有加时时强制从 Q4 扣除 `max(2, total*8%)` 作为 OT） |
  | 统计增量 (`add*`) | `Util.getRandomSimulate` 每次事件累加 `1.0～2.5`（含小数），总分偏高 | 每次事件严格 `+1`，更接近真实单回合计数（但回合数提高到 190 补偿总分） |
  | 球星加成位置 | 在 `Rulete` 投篮权重中增加 `+9/+6/+3` 等效出场时间 | 除 `RuleteEngine` 增加 `+9/+6/+3` 外，还在 `modAttack/modDefense` 额外加 `+3/+2/+1` |
  | 主客场年龄/战力差 | 主队附加 `bonoAverageAge` 与 `bonoAverageAll` | **未实现** `bonoAverageAge` 与 `bonoAverageAll` |
  | 落后二次进攻 | 抢到篮板且落后较多时触发递归二次进攻 (`loseManyPoints`) | **未实现** |
  | 伤病概率与天数 | 4% 触发；轻伤后重伤 `2..7` (80%) / `8..49` (19%) / `50..180` (1%) | 3% 触发；重伤 `2..5` (85%) / `7..20` (13%) / `22..59` (2%) |
  | 出手命中倍率 | 内线 `0.65f`、三分 `0.45f`、中投 `0.55f` | 内线 `0.68f`、三分 `0.48f`、中投 `0.58f` |
  | 传球失误 / 抢断 | 失误 17%；抢断不额外扣进攻方 `passesKo` | 失误 16%；抢断成功额外给进攻方记 `+1 passesKo` |
  | 赛后状态 (`stateForm`) | 仅按轮换/出场调整 | 额外叠加胜负奖惩（胜 `+2` / 负 `-2`） |
- **PER 公式完全不同**:
  - 原版 `MatchResult.getPer()`: `(STL*54 + 3PM*52 + 2PM*85 + FTM*47 + BLK*39 + AST*35 + REB*27 - PF*17 - FTmiss*20 - 2Pmiss*39 - 3Pmiss*39 - TO*54) / MIN`；
  - 当前 `MatchResult.kt`（L42–52）: `((PTS + 1.2*REB + 1.5*AST + 2*STL + 2*BLK - 1.5*TO - 0.5*PF - 0.8*FTmiss - 0.7*FGmiss) / MIN) * 24.0`（钳位 `[-10, 99]`）。

### 2.5 赛季状态机与休赛期时间线 (`Play.java` vs `GameRepositoryImpl.kt`)
这是两者差异最显著的结构性部分之一：

| 比赛日 | 原始 APK (`Play.java`) | 当前实现 (`GameRepositoryImpl.kt`) |
| :--- | :--- | :--- |
| `1..87` | 常规赛 + 交易/自由市场开放 | 常规赛 + 交易/自由市场开放 |
| `88..90` | 全明星休赛日；**88 日起 UI 禁用交易与自由市场**（Offer 处理至 92 日） | 全明星日仍有比赛；**UI 未禁用交易与自由市场** |
| `166 / 167` | 第 167 日生成季后赛首轮 + MVP/ROY 新闻 | 第 **166** 日赛后即生成季后赛首轮 + MVP/ROY 新闻 |
| `226` | 球员退役 + 年龄/球龄 `+1` + 合同 `-1` + 清空旧新闻 | 球员退役 + 年龄/球龄 `+1` + 合同 `-1` + 工资帽调整（不清空新闻） |
| `227` | 续约第一轮 + 工资帽调整 | 续约期（227–229 日统一由用户/AI 续约） |
| `228..229` | 续约第二、三轮（处理 Offer） | 同上 |
| `230` | **交易日**（结束续约、到期变自由人、更新选秀权估值） | **选秀日**（生成 90 名新秀并完成选秀） |
| `231` | **选秀第一轮** | **自由市场开启**（释放到期未续约球员） |
| `232` | **选秀第二轮** | 自由市场窗口 |
| `233` | **选秀结束**（落选秀转自由人） | 自由市场窗口 |
| `234` | **自由市场最终日** -> AI 补齐阵容 -> 新赛季重置 | AI 补齐阵容 -> 新赛季重置（重置 `matches`/`news`/`standings`） |

### 2.6 季后赛与选秀 (`ManagePlayoffs` / `ManageDraft` vs `PlayoffsEngine` / `DraftEngine`)
- **季后赛**:
  - 原版：`ManagePlayoffs` 严格实行 **2-3-2** 主场制（`H, H, A, A, A, H, H`），且分区赛区头名（`positionInDivision == 1`）优先锁定前 8 名额；
  - 当前：`PlayoffsEngine.kt` 实行 **2-2-1-1-1** 主场制（`0, 1, 4, 6` 主场），按分区胜场前 8 晋级（未强制锁死赛区头名）。
- **选秀**:
  - 顺位抽签：原版前 **16** 顺位按 4 组×4 队组内打乱；当前 `DraftEngine.calculateDraftOrder` 前 **14** 顺位按 `4+4+4+2` 打乱。
  - 传奇新秀：原版 `ManageDraft` 前 2 名新秀有 `1/50` 概率触发，属性额外 `+2`、年龄 `18`；当前 `DraftEngine` 前 2 名有 `1/20` 概率触发，年龄 `19`。
  - 选秀权交易估值：原版随战绩动态变化（常规赛 `1..88`、第 230 日 `130..14`）；当前 `TradeEvaluationEngine.kt` 固定为首轮 `25.0`、次轮 `8.0`（且次轮也可交易，原版仅首轮可交易）。

### 2.7 经济、合同与交易 (`ContractEngine` / `FreeAgencyEngine` / `TradeEvaluationEngine`)
- **薪资估值分裂**:
  - 原版统一调用 `Util.getSalary(player)`（四次方公式，最低 `100,000`）。
  - 当前实现中，`ContractEngine.kt` 沿用了四次方公式（取整至 `50,000`，范围 `[500K, 42M]`，本队续约按忠诚度打 `0.72～0.90` 折），但 `FreeAgencyEngine.kt`（CPU 签约）却使用了一套完全不同的分段线性公式，导致用户与 AI 对同一名自由球员的期望薪资认知不一致。
- **工资帽上限与无奢侈税**:
  - 两者均无奢侈税惩罚。原版工资帽钳位 `[55M, 85M]`；当前 `FinanceEngine.kt` 放宽至 `[50M, 120M]`。
- **交易核心规则差异 (`TradeFragment.java` vs `TradeEvaluationEngine.kt`)**:
  - 原版强制要求 AI 获得 **3%–12% 市场价值盈余**（窗口最小宽度 `7.0`），而当前 `evaluateTrade` 允许 `valueA / valueB >= 0.85`（用户可占 15% 便宜），`findTradeOffersForAssets` 甚至允许 `0.75..1.25`；
  - 原版有 **AI 位置深度保护**（送出球员后主/副位置均需保留 `> 2` 人），当前未实现；
  - 原版允许「接收薪资 < 送出薪资」的球队在超帽情况下完成交易（仅要求接盘方不超帽），当前硬性要求交易后双方总薪资均 `<= salaryCap`。

---

## 3. 原始 APK 中存在但当前实现缺失或未完整还原的功能清单

1. **交易截止日与自由市场关闭限制**：原版第 `88` 日后关闭交易（仅 231 日开放一天）与自由市场（234 日前关闭）；当前随时可交易和签约。
2. **交易中的 AI 位置深度保护与动态选秀权估值**：当前缺少 AI 位置人数底线校验，且选秀权价值固定（`25.0` / `8.0`）。
3. **挑战系统 (`Challenges`) 实质功能**：原版夺冠时解锁对应球队挑战并记录最早夺冠赛季；当前 `ChallengesScreen.kt` 仅展示硬编码 `"0 / 30"` 与 `"LOCKED"`，未读写数据库 `challenge` 表。
4. **自定义/在线名册导入与 CSV 导出**：原版 `MainActivity` 支持从外部存储 `.csv` 或 URL 创建自定义存档，并支持导出 `Team`/`Player`/`Match`/`MatchResult`/`Playoffs` CSV。
5. **比赛日 88～90 全明星休赛期 & 常规赛赛程跨赛季复用**。
6. **单场落后二次进攻递归回合 (`loseManyPoints`) & 赛前年龄/战力差加成 (`bonoAverageAge` / `bonoAverageAll`)**。
7. **多语言资源接入**：当前 `values-zh/strings.xml` 与 `values/strings.xml` 未接入 Compose UI（所有界面文本均为硬编码英文）。

---

## 4. 当前实现相对原始 APK 的新增/现代化改动清单

### 纯 UI/UX 现代化增强（不影响核心数值规则）
- **Jetpack Compose + Material 3 Expressive 架构**：替代原版 Drawer + XML Fragment，新增底部导航与嵌套子标签。
- **可视化季后赛对阵树 (`PlayoffBracketTreeComponent`)** 与系列赛历史比分弹窗。
- **高光交互式选秀仪式 (`LiveDraftCeremonyScreen`)**：支持自动选秀、模拟至用户顺位、选秀日志切换。
- **统一智能交易画布 (`TradeScreen`)**：将「兜售己方」「询价对方」「双方互换」整合为单一界面。
- **多年度薪资账本 (`FinancesScreen`)**：可视化展示未来 4 年薪资空间与逐年合同明细，并支持在赛季中对即将到期球员发起提前续约。
- **交互式合同谈判弹窗 (`ContractNegotiationDialog`)**：实时显示接受概率条与报价快捷档位。
- **常规赛 / 季后赛数据分离统计 (`TeamStatsScreen` / `LeagueStatsScreen`)**：新增 `Leaders` 联盟数据王榜单（10 项数据 + 出手次数门槛）。
- **赛程快速跳转与跨日快进弹窗 (`DashboardScreen` / `ScheduleScreen`)**。

### 影响玩法与平衡的机制改动
- 回合数从 `120` 增至 `190`、取消 `getRandomSimulate` 小数累加、重写 `PER` 计算公式。
- 季后赛主场制由 `2-3-2` 改为 `2-2-1-1-1`。
- 工资帽区间由 `[55M, 85M]` 扩大至 `[50M, 120M]`。
- `TradeEvaluationEngine` 放宽交易估值比（允许用户以 0.85 价值换取 1.0 价值）且允许交易次轮签。
- `PlayerDevelopmentEngine` 重写退役公式（按年龄+总评阶梯概率，不再受联盟总人数阈值控制）。

---

## 5. 当前实现发现的潜在 Bug 与逻辑隐患

1. **提前续约合同年数翻倍 Bug（高危）**：
   - `ContractNegotiationDialog.kt`（L40, L350）在回调时已计算 `totalContractYears = player.yearsContract + selectedYears`。
   - `OffseasonScreen.kt`（L649）直接将该值传给 `viewModel.extendContract(player.id, years, salary)`，但 `FinancesScreen.kt`（L381）**再次执行** `val totalYears = player.yearsContract + years`，导致在财务页面续约时原剩余合同年数被重复累加一次！
2. **伤病暂停提示弹窗未渲染**：
   - `DashboardScreen.kt`（L72, L427–429）在检测到首发伤病时设置了 `injuredStartersAlert` 状态，但界面中未编写消费该状态的 `AlertDialog`，导致关闭自动排阵且首发受伤时点击「Simulate Day」无任何反应。
3. **休赛期退役名单展示失真**：
   - `OffseasonScreen.kt`（L85–87）仅用 `allPlayers.filter { it.age >= 36 && it.overallRating <= 72 }` 近似筛选退役球员，而实际退役球员已在第 226 日从数据库删除。
4. **`ChallengesScreen.kt` 状态未联动**：
   - 夺冠时 `GameRepositoryImpl` 会更新 `TABLE_CHALLENGE`，但 `ChallengesScreen.kt`（L70–74, L130–141）未读取数据库，始终显示 `"0 / 30"` 与 `"LOCKED"`。
5. **代码注释与废弃文件残留**：
   - `PlayoffsScreen.kt` 与 `TacticsScreen` Composable 未在 `AppNavigation.kt` 中使用；`AppNavigation.kt`（L94–95）注释与实际子标签索引不一致。

---

## 6. 分优先级改进建议

### P0（严重 Bug 与核心逻辑一致性修复）
1. 修复 `FinancesScreen.kt` L381 合同年数重复累加 Bug（直接使用回调传入的 `years`）。
2. 在 `DashboardScreen.kt` 补全 `injuredStartersAlert` 对应的 `AlertDialog`，提示用户调整受伤首发或一键自动优化。
3. 将 `ChallengesScreen.kt` 接入数据库 `challenge` 表，真实展示各队夺冠解锁状态与赛季年份。

### P1（原版核心玩法规则与数值还原）
1. 补齐 **交易截止日（第 88 日后关闭）** 与 **自由市场开放窗口** 校验，恢复赛季节奏感。
2. 在 `TradeEvaluationEngine.kt` 中引入 **AI 位置深度保护** 与更合理的估值盈余门槛，防止用户低价套利 AI 球星。
3. 统一 `ContractEngine` 与 `FreeAgencyEngine` 的薪资估值公式，避免用户与 AI 报价体系割裂。
4. 在 `OffseasonScreen.kt` 中通过退役新闻或临时存档记录展示真实退役名单，而非静态年龄/能力猜测。

### P2（体验完善与工程清理）
1. 将硬编码 UI 文本迁移至 `strings.xml` / `values-zh/strings.xml`，完成中英文国际化。
2. 清理未使用的 `PlayoffsScreen.kt` 与过时注释，保持代码库整洁。
3. 视需要决定是否将位置权重表、PER 公式及季后赛 `2-3-2` 主场制对齐原版（或保留当前更现代的平衡设定并更新文档说明）。
