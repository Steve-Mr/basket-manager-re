# UX、球探报告、合同年限与即时谈判整改方案（2026）

## 1. 基线与边界

- **分支**：`fix/bm15-audit-remediation-2026`（对应 PR #25，目标 `feat/authentic-bm15-compose-ui`）
- **基线提交**：`49f3593`（Stage 1–4 全部完成，49/49 单元测试通过，`assembleDebug` 通过，零硬编码中文）
- **数据库版本**：保持 `DATABASE_VERSION = 3` **不变**（复用 `pending_offer` 表及 `status == OfferStatus.REJECTED` 持久化谈判尝试次数，零 Schema 迁移风险）
- **架构约束**：严格遵守 `AGENTS.md` 全部 5 条架构不变量（纯 Kotlin 领域引擎、单一公式源、多赛季状态完整性、M3 简洁英文默认 + EN/ZH 资源同步、BM15 核心边界）

## 2. 已锁定的设计决策

| 需求项 | 决策 | 说明 |
| :--- | :--- | :--- |
| 1. 选队阵容预览 | 确认弹窗升级为宽幅 `Dialog` | 展示队标/星级、薪资帽/总薪资/剩余空间、AGE/ATT/DEF/OVR 及按 OVR 降序排列的完整球员名单 |
| 2. 新秀球探报告与季中波动 | 半透明球探报告 + 双向能力波动 | 行内补齐星级图标；常规赛与选秀夜均支持点击弹出球探报告（模板、评级、准确度、随赛季收窄的确定性能力区间）；季中预览初始能力偏移 `-2`，在 Day `25/50/75/100/125/150` 执行 6 次双向波动，选秀日均值收敛 |
| 3. 合同年限影响 | 统一纳入年限偏好与竞争评分 | `ContractEngine` 为唯一公式源，按年龄/潜力段计算偏好年限、接受度修正与 `FreeAgencyEngine` 竞价倍率（`0.96..1.04`）；`ContractNegotiationDialog` 复用 `estimateAcceptanceChancePct` 并展示偏好区间 |
| 4. 续约分组、窗口与耐心制 | **仅 Day `227..229` 开放** + 即时反馈 + 耐心次数制 | 按 `yearsContract == 0`（到期必决）与 `yearsContract == 1`（提前续约可选，明确提示覆盖下季薪资）分组；修正 `AppNavigation` 警告仅针对有剩余次数的到期球员；取消 5 天冷却锁死，改为 loyalty `4..5` -> 3 次、`1..3` -> 2 次，**不强制加价** |
| 5. 自由球员即时谈判 | 提交即结算 CPU 竞价 | 消除 Day 233 `< 13` 软锁及 Day 234 无备选方案缺陷；立即生成 CPU 竞价并结算（中标/被 CPU 截胡立即签约/拒绝扣 1 次耐心，**不强制加价**） |

## 3. 涉及文件与核心符号

### 领域层（纯 Kotlin，零 Android 依赖）
- `app/src/main/java/top/maary/basketmanager/re/domain/engine/ContractEngine.kt`
  - `calculatePreferredTermRange(player)`
  - `calculateTermAcceptanceBonusPct(player, offeredYears)`
  - `calculateCompetitiveTermMultiplier(player, offeredYears)`
  - `estimateAcceptanceChancePct(player, offeredSalary, offeredYears, isHomeTeamRenewal)`
  - `evaluateContractOffer(...)`（接入统一概率与年限提示）
  - `maxNegotiationAttempts(player)` / `rejectedAttemptsInCurrentWindow(...)` / `remainingNegotiationAttempts(...)`
- `app/src/main/java/top/maary/basketmanager/re/domain/engine/FreeAgencyEngine.kt`
  - `calculateCompetitiveOfferScore(..., player: Player? = null)`（`player != null` 时叠加年限倍率，默认 `null` 保持向后兼容）
  - `InstantFaNegotiationResult`
  - `resolveInstantFreeAgentOffer(...)`
- `app/src/main/java/top/maary/basketmanager/re/domain/engine/DraftEngine.kt`
  - `MID_SEASON_SCOUTING_DAYS = setOf(25, 50, 75, 100, 125, 150)`、`PRE_SEASON_SKILL_OFFSET = -2`
  - `generateDraftProspects(...)`（`isPreSeasonPreview = true` 偏移 `-2`）
  - `evolveDraftProspectsMidSeason(prospects, random)`（双向涨跌 + 3% 罕见潜力波动 `±1`）
  - `reconcileDraftClassProspects(...)`（补齐的新秀同步补跑已过观察日波动）
  - `ProspectScoutingReport`、`inferArchetype(player)`、`buildScoutingReport(player, currentMatchday)`

### 数据与状态层
- `app/src/main/java/top/maary/basketmanager/re/data/repository/GameRepositoryImpl.kt`
  - `updatePlayerSkillsAndPotentialDirect(db, p)` + `advanceMatchday` 在 `MID_SEASON_SCOUTING_DAYS` 演化当前新秀池
  - `submitContractOffer` 改为即时结算 + 耐心持久化（保留 `resolveDueOffersDirect` 兼容既有 `PENDING` 行）
- `app/src/main/java/top/maary/basketmanager/re/ui/viewmodel/ViewModels.kt`
  - `submitContractOffer` 无论成功/失败均执行 `refreshGameData`

### UI 与多语言资源
- `SelectTeamScreen.kt`：保留完整 `roster`，宽幅确认 `Dialog` 展示球队薪资与完整名单
- `DraftScreen.kt` & `AppNavigation.kt`：新秀星级图标 + 常规赛/选秀夜统一球探报告弹窗 + `AppNavigation` 警告修复（仅 `yearsContract == 0` 且有剩余次数）
- `RenewalsScreen.kt`：移除 pending 横幅，按到期/提前续约分组，展示剩余谈判次数或已结束提示
- `FreeAgentsScreen.kt`：移除 pending 横幅与 `pendingReservedSalary` 预扣，展示剩余谈判次数/冷却状态
- `ContractNegotiationDialog.kt`：复用 `ContractEngine.estimateAcceptanceChancePct`，展示偏好年限、提前续约覆盖说明与剩余次数
- `app/src/main/res/values/strings.xml` & `app/src/main/res/values-zh/strings.xml`：同步补充 EN/ZH 文案键

### 测试
- `app/src/test/java/top/maary/basketmanager/re/engine/MultiSeasonBalanceTest.kt`：在 `day in 1..166` 内对 `MID_SEASON_SCOUTING_DAYS` 同步执行新秀季中演化
- `app/src/test/java/top/maary/basketmanager/re/engine/UxNegotiationScoutingTest.kt`：覆盖年限偏好、耐心次数制无强制加价、自由球员即时竞价结算、季中波动双向性与球探报告收敛不变量

## 4. 可量化验收指标

| 指标 | 目标 |
| :--- | :--- |
| `ContractEngine` 年限偏好 | 巅峰球员 4 年 > 1 年；年轻高潜 2–3 年 > 4 年；37 岁老将 1–2 年 > 4 年；竞价倍率 ∈ `[0.96, 1.04]` |
| 续约耐心制 | loyalty `4..5` -> 3 次，loyalty `1..3` -> 2 次；Day 227 拒绝后同日剩余 > 0；不强制加价；归零后禁止继续报价 |
| 自由球员即时结算 | 提交即返回中标（含被击败 CPU 列表）/ 被截胡并立即签约 CPU / 拒绝保持自由身 |
| 新秀季中波动 | `isPreSeasonPreview=true` 初始值低于选秀版；6 次演化后同时存在上涨与下降球员 |
| 球探报告区间 | 始终包含真实值；同输入确定性一致；半宽随赛季从 `4`（60%）-> `3`（75%）-> `2`（88%/92%）收窄 |
| 10 赛季平衡回归 | `MultiSeasonBalanceTest` 全部既有走廊 100% 通过（不放宽断言） |
| 质量门禁 | `./gradlew testDebugUnitTest` 100% 通过、`assembleDebug` 0 错误、`app/src/main/java/` 零 `[一-龥]` |

## 5. 进度与退出清单

- [x] 创建并提交本规划文档 `docs/UX_NEGOTIATION_SCOUTING_PLAN_2026.md`（`2d147b1`）
- [x] 完成领域层修改（`ContractEngine`、`FreeAgencyEngine`、`DraftEngine`）
- [x] 完成仓库与 ViewModel 修改（`GameRepositoryImpl`、`ViewModels`）
- [x] 完成 UI 与 EN/ZH 资源修改（19 对新增 EN/ZH 文案键 1:1 匹配）
- [x] 添加 `UxNegotiationScoutingTest` 并更新 `MultiSeasonBalanceTest`
- [x] 全部质量门禁通过（`testDebugUnitTest` 53/53 通过、`assembleDebug` 0 错误、`app/src/main/java/` 零 `[一-龥]`）且 10 赛季走廊全部达标：
  - `pool=609–653`、`draft=90(leak=0)`、`avgOvr=71.35→72.67`、`90+=4–8`、`ppg=97.30–101.23`、`capUse=82.2%–92.4%`、`minRoster=14`、`emerg=0`、`non240=0`、`illegal=0`、`posShares=16.5%–25.6%`
- [x] 独立只读 `research` 审查通过（`APPROVE`，零 `BLOCKING`；已修复选秀日均值收敛、`formatPotentialGrade` 单一源、无偏区间中点、5 年延长合同惩罚与默认年限、`Surface` 半透明及 Day 233 冷却提示对齐）
- [x] 更新本清单实测数据、提交并推送至 `origin fix/bm15-audit-remediation-2026`（更新 PR #25）
