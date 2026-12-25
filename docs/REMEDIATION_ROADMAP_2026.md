# Basket Manager RE — 整体修复与演进规划文档（2026）

> 本文档是后续所有修复、重构与数值校准阶段的**唯一权威执行清单与验收基线**，用于在多轮对话或上下文压缩后保持目标不漂移，并杜绝未达量化指标的过早收工。

---

## 0. 基线、参考与防漂移协议

- **Git 基线**：`256daed`（分支：`feat/authentic-bm15-compose-ui`）
- **独立审计基线**：
  - 审计报告：[BM15-audit-256daed.md](./audit/BM15-audit-256daed.md)
  - 复核探针包：[BM15-probes-256daed.zip](./audit/BM15-probes-256daed.zip)
- **架构契约**：[AGENTS.md](../AGENTS.md)（5 大架构不变量、3 项质量门禁、双环评审策略、阶段原子提交）

### 防漂移与防过早返回硬规则

1. **严格按阶段顺序执行**：`Stage 1 → Stage 2 → Stage 3 → Stage 4`，禁止跨阶段提前铺开未完成的前置工作。
2. **禁止口头宣称完成**：每一阶段只有在以下三项**全部满足**时才允许标记为完成：
   - 本阶段表中的**每一项可量化验收指标**均有自动化测试或命令输出实证；
   - `AGENTS.md` 三项质量门禁全部通过：
     1. `./gradlew testDebugUnitTest --console=plain`（100% 通过）
     2. `./gradlew assembleDebug --console=plain`（0 编译/打包错误）
     3. `grep -rnP '[\x{4e00}-\x{9fff}]' app/src/main/java/`（0 匹配）
   - 独立只读评审子代理（`research`）核对 diff，确认零 `REVISE_REQUIRED` 结论。
3. **每次收尾必须回写本文档**：在下方「4. 总进度追踪表」填入实测数值与 Commit Hash，再进入下一阶段。

---

## 1. 产品与架构决策（预先锁定，避免反复摇摆）

| 决策项 | 选定策略 | 依据与影响范围 |
| :--- | :--- | :--- |
| **OVR 浮点精度 vs 原版整除**（`Player.kt:112-136`） | **保留现代浮点精度**（不退回 DEX 整除截断） | 原版整数除法造成 340/570 人四舍五入差异且均值偏低 0.627；阶段 4 统一验证 `>= 90` 巨星数量与薪资分布，并在 `AGENTS.md` Invariant 5 明确标注。 |
| **续约 120% 伯德条款上限** | **改为硬性约束**（与 `RenewalsScreen.kt` 展示口径一致） | 排除当前谈判球员本人原薪资后，承诺总薪资 + 新报价 ≤ `floor(salaryCap * 1.20)`；保留 `< $1,000,000` 底薪例外。UI 与仓储层双重校验。 |
| **已验证的现代演进**（`AGENTS.md` Invariant 5） | **全部保留** | 动态赛程、二轮签可交易、全年开放市场、190 回合整数统计、阵容协同、2-2-1-1-1 季后赛顺序、独立新秀原型、平滑退役曲线、动态工资帽 `[50M, 120M]`。 |
| **数据库无损迁移**（`BasketManagerDatabaseHelper.kt:234-247`） | **禁止 `DROP TABLE` 清档** | 当前 `onUpgrade` 直接删表重建会清空旧存档。阶段 2 升级 `DATABASE_VERSION` 时必须改为增量 `ALTER TABLE` 无损迁移，并对既有球员回填显式身份字段。 |

---

## 2. 根因诊断：「季中展示的本季末参选新秀名单人数极少 / 不完整」

针对季中打开选秀球探看板（`DraftScreen`，`currentDay < 231`，标题为 `Season X Draft Class` / `第 X 賽季選秀新秀名單`）时名单人数极少的问题，其精确调用链为：

`DraftScreen` (`currentDay < 231`) → `viewModel.ensureSeasonProspects()` → `GameRepositoryImpl.ensureSeasonProspects`（`L702-710`）→ `if (existing.isNotEmpty()) return@withContext`

经排查代码与 `app/src/main/res/raw/rosters.csv`，共确认 **4 项相互叠加的根因**：

1. **`Sarid Bhullar`（及旧存档/上季未签落选新秀）骗过 `ensureSeasonProspects` 的 `isEmpty()` 保底**
   - `app/src/main/res/raw/rosters.csv` 第 1 条球员记录为 `21;Sarid Bhullar;5;0;7;0;...;team=0;yearsContract=0;yearsExperience=0`，直接命中 `getDraftProspects` 的启发式 SQL（`teamId IS NULL AND yearsContract = 0 AND yearsExperience = 0 AND age <= 23`）。
   - 三处保底生成逻辑——尤其是季中打开看板时调用的 `GameRepositoryImpl.ensureSeasonProspects`（`L702-710`），以及 Day `230 → 231`（`L1494-1497`）、`ensureDraftInitialized`（`L768-771`）——全部仅以 `isEmpty()` 作为是否生成 90 人的唯一条件。
   - **因此会出现「季中名单极少」的典型现象**：
     - 在第 1 赛季（特别是 `0e11c4d` 之前创建的旧存档，未在建档时预生成 90 人），仅靠 `Sarid Bhullar` 1 人就会让 `ensureSeasonProspects()` 直接 `return`，季中看板只显示 **1 人**；
     - 在第 2 赛季及之后，只要上季未签走的落选新秀仍留在自由池中，`ensureSeasonProspects()` 也会跳过补齐，导致季中看板只显示约 **5–15 人**。
2. **五处新秀身份启发式年龄阈值互相冲突**
   - `GameRepositoryImpl.kt:640,778` 使用 `age <= 23`
   - `GameRepositoryImpl.kt:1019` 使用 `age <= 21`
   - `PlayerDevelopmentEngine.kt:166-170` 使用 `age <= 21`
   - `TopPlayersScreen.kt:61-63` 使用 `age <= 22`
   - `GameRepositoryImpl.kt:296` 自由球员过滤使用 `age > 23`
   - 跨季老化后，22 岁落选者会被当成自由人/老将，而 18–21 岁落选者却继续滞留选秀池。
3. **Day `232 → 233` 裁员与 Day `233–234` 展示口径错乱**
   - `GameRepositoryImpl.kt:1517-1523` 对排序后的 `undrafted` 执行 `if (undrafted.size > 15) undrafted.takeLast(15)` 并删除——若剩余 20 人会删掉 15 人只留 **5 人**，而非稳定保留前 15 人的 `drop(15)`。
   - Day `233–234`（选秀已结束、新季未开始）`DraftScreen` 仍展示 `draftProspects`，用户看到的只是残余落选者而非完整的下届参选名单。
4. **选秀进度公式硬编码 `90 - prospects.size`**
   - `DraftScreen.kt:57` 与 `AppNavigation.kt:206` 硬编码 `90 - prospects.size`。一旦混入 `Sarid Bhullar`（91 人）或上季残留（100+ 人），`totalPicked` 会算出 0 或负数，破坏选秀顺位推进与未选提醒。

---

## 3. 四阶段修复与演进计划

### Stage 1：P0 比赛模拟守恒、每日状态一致性与续约帽硬约束（`fix:`）

**目标**：彻底清零已实测和静态路径明确的 P0 逻辑 Bug。

**涉及文件与精确改动**：
- **1.1 上场时间守恒 + 加时真实得分快照**（`MatchSimulationEngine.kt:165-249, 694-731`、`MatchResultBuilder.kt`）
  - `assignMinutes` 按位置配对（每位置 1 首发 + 1 替补）：替补抽 `m = (benchImportance + Random.nextInt((benchImportance - 1) * 4, benchImportance * 4 + 1)).coerceIn(4, 24)`，对应位置首发严格设为 `48 - m`（若某位置缺替补则首发 `48`；若轮换不足 10 人按比例归一化，确保全队常规时间严格等于 `240`）。
  - 记录加时次数 `otPeriods`（每额外 `+8` 回合记 1 次 OT）；每次 OT 给参与轮换的 5 名首发（或按位置分摊）合计精确增加 `25` 人分钟（每队总分钟 `= 240 + 25 * otPeriods`）。
  - 在 `posIdx == 189`（常规时间结束）记录 `regLocalPts` / `regVisitorPts`（触发 OT 时二者必相等）。Q1–Q4 由 `regLocalPts` / `regVisitorPts` 拆分且 `Q1+Q2+Q3+Q4 == regPts`；`localOt = localTotalPts - regLocalPts`、`visitorOt = visitorTotalPts - regVisitorPts`。未触发 OT 时 `localOt == 0 && visitorOt == 0`；消除绝杀罚球导致常规/加时不一致的边界（绝杀分计入对应 OT 得分）。
- **1.2 场内伤病即时生效 & 轮盘安全回退**（`MatchSimulationEngine.kt:140-165`、`RuleteEngine.kt:28-85`）
  - 将 `injuryMap: Map<Long, Int>` 传入 `RuleteEngine`，`getTotalRulete` 检查 `(injuryMap[player.id] ?: player.stateInjury) > 0 || box == null || box.fouls >= 6`。
  - 当首选组（首发或替补）总权重 `<= 0` 时，先尝试另一组的健康未六犯球员；仅当全队 10 人全部伤退/六犯的极端情况才按“最少犯规的未伤球员”兜底。
- **1.3 修复每日状态被成长逻辑回写覆盖**（`GameRepositoryImpl.kt:990-1035`）
  - Step 1 更新 `stateInjury / stateForm / stateEnergy` 后同步生成更新后的内存列表 `evolvedPlayers`，同时为 Step 2 成长新增专用 `updatePlayerSkillsDirect(db, player)`（仅 `UPDATE` 8 项技能列，绝不整行覆盖状态列）。
  - 休赛期（`currentDay >= 226`）不执行常规赛 10 日成长。
- **1.4 统一续约 120% 伯德帽硬约束**（`ContractEngine.kt`、`RenewalsScreen.kt`、`ContractNegotiationDialog.kt`、`GameRepositoryImpl.kt:880-887`）
  - 在 `ContractEngine` 新增纯函数：
    - `calculateRenewalCapAvailable(salaryCap: Int, roster: List<Player>, targetPlayerId: Long): Int`（`= (salaryCap * 1.20).toInt() - roster.filter { it.id != targetPlayerId && it.yearsContract > 1 }.sumOf { it.salary }`）
    - `canAffordRenewal(salary: Int, renewalCapAvailable: Int): Boolean`（`salary < 1_000_000 || salary <= renewalCapAvailable`）
  - `RenewalsScreen`、`ContractNegotiationDialog`（移除 `if (isHomeTeamRenewal) true`）与 `GameRepositoryImpl.extendContract` 全部路由到该单一真源（遵循 Invariant 2）。

**可量化验收指标（必须全部达标）**：

| 指标 | 基线（修复前） | 目标值 |
| :--- | :---: | :---: |
| 1,000 场模拟（覆盖 `benchImportance = 1..5`）常规时间总分钟 `!= 240` 队次 | 1,844 / 1,846 | **`0`** |
| 加时赛总分钟 `!= 240 + 25 * otPeriods` 队次 | 未计入 OT | **`0`** |
| 加时赛 `local(Q1..Q4) != visitor(Q1..Q4)` 场次 | 75 / 77 | **`0`** |
| 任意场次 `Q1+Q2+Q3+Q4+OT != totalScore` 或个人得分和 `!= totalScore` | 需持续保障 | **`0`** |
| 球员场内受伤或满 6 犯后继续被 `RuleteEngine` 选中次数（仍有健康替补时） | > 0 | **`0`** |
| `id % 10 == day % 10` 且当日伤愈（`stateInjury: 1→0`）被回滚次数 | 100% 复现 | **`0`** |
| 续约超 120% 伯德帽边界测试（70M 帽、已承诺 80M：4M 通过 / 5M 拒绝 / 950K 例外通过） | 5M 可提交 | **100% 符合** |

**验证命令**：
- `./gradlew testDebugUnitTest --console=plain`
- `./gradlew assembleDebug --console=plain`
- `grep -rnP '[\x{4e00}-\x{9fff}]' app/src/main/java/`

**防过早返回检查清单**：
- [x] 以上 7 项量化指标全部有新增单测覆盖并通过（1,000 场实测：`otGames=67`, `non240RegTeamGames=0`, `invalidOtMinutesTeamGames=0`, `otRegulationMismatchGames=0`, `quarterSumMismatchGames=0`, `playerScoreSumMismatchGames=0`, `avgTeamPoints=104.62`）
- [x] 3 项质量门禁全部通过
- [x] 只读评审子代理（`research`）零 `REVISE_REQUIRED`（结论：`APPROVE`）
- [x] 已更新本文档进度表并原子提交 `fix:`

---

### Stage 2：显式球员身份、完整 90 人选秀名单与季后赛赛制修复（`fix:` / `feat:`）

**目标**：彻底根治参选名单不完整、跨季落选者身份污染、数据库删表升级风险、以及季后赛主场分配与赛前赛程缺失。

**涉及文件与精确改动**：
- **2.1 SQLite 无损迁移与显式球员身份**（`BasketManagerDatabaseHelper.kt`、`PlayerEntity.kt`、`Player.kt`、`GameRepositoryImpl.kt`）
  - 新增枚举 `PlayerStatus`（`ACTIVE`, `FREE_AGENT`, `DRAFT_PROSPECT`, `UNDRAFTED_FA`）与可空 `draftClassSeason: Int?`。
  - `DATABASE_VERSION` 升至 `2`，重写 `onUpgrade` 为增量 `ALTER TABLE player ADD COLUMN ...` 无损迁移，并对旧存档回填：有队球员 → `ACTIVE`；无队且 `yearsExperience == 0 && yearsContract == 0 && age <= 21` 且不在初始 CSV 自由人名单 → `DRAFT_PROSPECT (draftClassSeason = currentSeason)`；其余无队球员（含 `Sarid Bhullar`）→ `FREE_AGENT`。
  - `createNewGame` 导入 CSV 时将无队球员明确标为 `FREE_AGENT`。
- **2.2 根治「季中球探看板与赛季末参选名单不完整」**（`GameRepositoryImpl.kt`、`DraftEngine.kt`、`PlayerDevelopmentEngine.kt`、`DraftScreen.kt`、`TopPlayersScreen.kt`、`AppNavigation.kt`）
  - 统一替换全部 5 处启发式 SQL/过滤条件为 `playerStatus == DRAFT_PROSPECT && draftClassSeason == targetSeason`。
  - `getDraftProspects(gameId)` 仅查当前届（`draftClassSeason == currentSeason && playerStatus == DRAFT_PROSPECT`）。
  - `ensureSeasonProspects`、Day `230 → 231`、`ensureDraftInitialized`：统计本季未选 + 本季已选新秀总数；若不足 90 人且尚未开选，补齐生成至 **精确 90 人**（`draftClassSeason = currentSeason`）。
  - Day `232 → 233`：使用 `undrafted.drop(15)` 稳定保留前 15 名落选者，删除其余；留下的 15 人显式转为 `UNDRAFTED_FA`（立即对自由市场可见，次季绝不重回选秀池）。
  - Day `233–234` 在 `DraftScreen` 明确显示「本季选秀已完成（已选 60 人 / 进入自由市场 15 人）」及下届选秀提示，不再误展残余落选者。
  - `DraftScreen.kt:57` 与 `AppNavigation.kt:206` 废弃 `90 - prospects.size`，改为基于 `draft_pick` 表剩余签位（`60 - remainingPicks.size` 或当前轮次最小未用 `position`）计算当前顺位与未选提醒。
  - `PlayerDevelopmentEngine.handleSeasonRetirements` 按 `player.playerStatus == PlayerStatus.DRAFT_PROSPECT` 识别待选新秀（仅加 1 岁、不增职业经验、不退役）。
- **2.3 季后赛按战绩定主场 + 预建赛程**（`PlayoffsEngine.kt`、`GameRepositoryImpl.kt:1090-1275`）
  - `generateConferenceSemifinals`、`generateConferenceFinals`、`generateNbaFinals` 接收常规赛 `standings`（按 `gamesWon DESC, pointDiff DESC, pointsScored DESC` 比较），战绩更好者设为 `team1Id`（保留正确种子号与 `2-2-1-1-1` 主场顺序）。
  - 每轮系列赛创建时（Day `166/182/197/212`）预写入待打场次（前 4 场 + 随胜负动态插入 G5–G7 或结束后清理多余未打场次），打通赛前 `CalendarScreen` 与对手预览。

**可量化验收指标（必须全部达标）**：

| 指标 | 基线（修复前） | 目标值 |
| :--- | :---: | :---: |
| 新建存档（含 `Sarid Bhullar`）在 Day 1 / 季中 / Day 226 / 230 / 231 开选前 `getDraftProspects` 数量 | 可能 91 或被骗跳过 | **严格 `90`** |
| `Sarid Bhullar` 在 Day 1 `getFreeAgents` 中可见性 | 被过滤 | **可见（100%）** |
| 季中（`currentDay in 1..225`）打开 `DraftScreen`（存档仅含 `Sarid Bhullar` 或 1–15 名上季落选者）迁移 + `ensureSeasonProspects` 后数量 | `1` 或 `5–15` | **严格 `90`（`DRAFT_PROSPECT && draftClassSeason == currentSeason`）** |
| Day 232 选完 60 人后留存 `UNDRAFTED_FA` 人数 | `takeLast(15)` 易错留 5 人 | **严格 `15`** |
| 15 名落选者全未签跨入 Season 2 Day 1 后，待选新秀数 / 自由市场可见数 | 105 / 0 | **`90` / `15`** |
| 60 签逐一推进与 `sim_to_my_pick` 错位次数 | 依赖 `90 - size` | **`0`** |
| 8 号种子爆冷（42 胜）对 4 号种子（50 胜）次轮 `team1Id` 主场归属 | 错给 8 号种子 | **4 号种子（G1/G2/G5/G7）** |
| 总决赛西部冠军（60 胜）vs 东部冠军（52 胜）`team1Id` 主场归属 | 固定东部 | **西部冠军（G1/G2/G5/G7）** |
| 开赛前 1 天（Day 167/182/197/212）`matches` 表预建对阵 / 横扫后残留 G5–G7 | 0 预建 | **存在 / `0` 残留** |

**防过早返回检查清单**：
- [x] DB v1→v2 无损迁移、新秀身份与季后赛单测全部通过（`Stage2IntegrityTest` + 扩展 `PlayoffsEngineTest`）
- [x] 3 项质量门禁全部通过
- [x] 只读评审子代理（`research`）零 `REVISE_REQUIRED`（结论：`APPROVE`）
- [x] 已更新本文档进度表并原子提交

---

### Stage 3：自由市场竞争报价生命周期与 CPU 阵容兜底（`feat:`）

**目标**：恢复原版最具张力的经理决策压力（延迟响应、多队竞价、拒绝冷却），并彻底消除长档 CPU 球队缺编死锁风险。

**涉及文件与精确改动**：
- **3.1 持久化待决报价表 `pending_offer`（DB v3 无损迁移）**（`BasketManagerDatabaseHelper.kt`、`DomainModels`、`ContractEngine.kt`、`FreeAgencyEngine.kt`、`GameRepositoryImpl.kt`）
  - 新增 `TABLE_PENDING_OFFER (id, gameId, playerId, teamId, salary, years, isRenewal, createdMatchday, resolveMatchday, status)`。
  - 提交报价进入 `PENDING`（1–3 日内响应；休赛期自由市场 Day `233–234` 支持末日集中竞价裁决）。
  - 同一球员收到多队报价时，按 `offerScore = salary * (1.0 + (salaryCapMillions - 70) / 100.0)` 结合忠诚度/年限裁决胜出者，落选报价标为 `REJECTED` 并生成新闻通知。
  - 被拒后施加冷却期（如 5 天内或本休赛期阶段不可对同一球员重复报价刷概率）。
  - 保留与「全年开放自由市场」兼容。
- **3.2 CPU 缺人兜底生成机制**（`FreeAgencyEngine.kt`、`GameRepositoryImpl.kt`）
  - 在 Day 234 换季补员及赛季中极端缺人场景下，当自由池耗尽或无匹配薪资/位置候选人导致球队 `< 13` 人（或位置断层）时，按位置生成临时底薪替补（OVR `58–66`、1 年底薪 `500K`）补齐。
- **3.3 UI 适配**（`FreeAgentsScreen.kt`、`RenewalsScreen.kt`、`ContractNegotiationDialog.kt`、`strings.xml`、`values-zh/strings.xml`）
  - 展示待决报价列表/徽章、撤回报价入口、以及冷却提示（严格遵守 Invariant 4：零硬编码中文、零装饰 emoji、双语同步）。

**可量化验收指标（必须全部达标）**：

| 指标 | 目标值 |
| :--- | :---: |
| 竞价裁决：85M 帽队 `9.0M`（评分 `10.35M`）vs 70M 帽队 `10.0M` | **85M 帽队胜出** |
| 延迟结算：提交报价当日即刻签约数 / `resolveMatchday` 自动结算率 | **`0` / 100%** |
| 冷却拦截：被拒后冷却期内重复提交被拒率 | **100%** |
| 空自由池 + 10 人残阵 CPU 执行 `evaluateCpuSignings` 后最低人数与合法 10 人轮换率 | **`>= 13` 人 / 100%** |

**防过早返回检查清单**：
- [x] DB v2→v3 无损迁移、竞价/冷却/兜底单测全部通过（`Stage3IntegrityTest`）
- [x] 双语 `strings.xml` 完整同步，3 项质量门禁全部通过
- [x] 只读评审子代理（`research`）零 `REVISE_REQUIRED`（结论：`APPROVE`）
- [x] 已更新本文档进度表并原子提交

---

### Stage 4：可复现 5–10 季无头仿真与长期数值校准（`test:` / `refactor:`）

**目标**：用可复现的 10 季 JVM 连续仿真数据验证经济、人口、天赋、位置与比赛平衡，避免凭感觉调参数。

**涉及文件与精确改动**：
- **4.1 确定性随机源注入**（`MatchSimulationEngine`、`DraftEngine`、`PlayerDevelopmentEngine`、`SeasonCalendarEngine`、`FreeAgencyEngine`、`ContractEngine`）
  - 核心引擎入口新增默认参数 `random: Random = Random.Default`（完全向后兼容）。
- **4.2 10 季纯 JVM 联跑仿真测试**（`app/src/test/java/top/maary/basketmanager/re/engine/MultiSeasonBalanceTest.kt`）
  - 串联 30 队 × 82 场常规赛 + 4 轮季后赛 + 退役老化 + 工资帽调整 + 续约 + 90 人选秀 + 自由市场/竞价 + 换季重置，连续运行 **10 个完整赛季**。
  - 输出结构化年度指标报表并执行硬性健康断言（若越界须先诊断根因再校准参数，禁止放宽断言）。

**可量化验收指标（10 季健康走廊）**：

| 指标 | 健康区间 / 硬性要求 |
| :--- | :---: |
| 运行时异常 / 无法排出合法 10 人轮换队次 | **`0` / `0`** |
| 联盟总人数（不含待选新秀） | **`[480, 680]`** |
| 每届选秀开选前待选新秀数 / 跨季残留混入数 | **严格 `90` / `0`** |
| 第 10 季相对第 1 季联盟平均 OVR 漂移 | **`±3.0` 以内** |
| `OVR >= 90` 巨星人数 | **`[2, 18]`** |
| 五大主位置各自占全联盟比例 | **`[14%, 26%]`** |
| 常规赛场均每队得分 | **`[92.0, 118.0]`** |
| 每场常规时间每队分钟数 | **严格 `240`** |
| 球队平均薪资占工资帽比例 | **`[75%, 118%]`** |
| 同一随机种子跑 2 次结果一致性 | **100% 比特级一致** |

**防过早返回检查清单**：
- [x] 10 季仿真测试全部健康走廊通过 + 确定性校验通过（`MultiSeasonBalanceTest` 实测：`pool=605–642`、`draft=90(leak=0)`、`avgOvr=71.34→72.75(+1.41)`、`90+=4–7`、`ppg=97.43–99.49`、`capUse=80.9%–92.9%`、`posShares=15.6%–23.9%`、`minRoster=14`、`non240=0`、`illegal=0`、`emerg=0`）
- [x] 3 项质量门禁全部通过（49/49 单测通过、`assembleDebug` 成功、零硬编码中文）
- [x] 只读评审子代理（`research`）零 `REVISE_REQUIRED`（结论：`APPROVE`）
- [x] 已更新本文档进度表并原子提交

---

## 4. 总进度追踪表

| 阶段 | 状态 | 核心量化门禁 | Commit | 备注 |
| :--- | :---: | :--- | :---: | :--- |
| 审计归档 & 整体规划 | `[x] Done` | 归档 2 份审计文件并落地本规划 | — | 基线 `256daed` |
| Stage 1：P0 守恒、状态与续约帽 | `[x] Done` | 1,000 场 0 异常（67 OT）、成长 0 回滚、120% 帽硬校验 | `e64be9f` | 3 门禁通过 + `research` 评审 `APPROVE` |
| Stage 2：球员身份、90 人选秀与季后赛 | `[x] Done` | 90 新秀严格守恒、15 落选隔离、DB v2 无损、主场按战绩 | `fd4fd1e` | 含 `Sarid Bhullar` 根治 + `research` 评审 `APPROVE` |
| Stage 3：竞争报价与 CPU 兜底 | `[x] Done` | 延迟竞价、5 日冷却、空池仍 `>= 13` 人、OVR `55–68` | `394b8cb` | DB v3 无损迁移 + `research` 评审 `APPROVE` |
| Stage 4：10 季无头仿真与校准 | `[x] Done` | 10 季 0 崩溃、`pool=605–642`、`90+=4–7`、漂移 `+1.41`、100% 可复现 | 本次提交 | 9 引擎 `Random` 注入 + 成长/退役校准 + `APPROVE` |
