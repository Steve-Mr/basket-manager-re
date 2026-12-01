# Basket Manager 2015 (`BasketManager2015-40.apk`) 全新逆向分析报告

> 本文档为基于 `BasketManager2015-40.apk`（`jadx v1.5.7` 全新反编译产物）的从零独立技术分析，完整记录原始 APK 的架构、数据模型、核心数值公式、赛季状态机及 UI 内嵌业务规则。

---

## 1. 应用基础信息与技术栈

- **包名**: `com.blank.bm15pro`
- **版本**: `versionCode = 40`, `versionName = "40"`
- **SDK**: `minSdkVersion = 16`, `targetSdkVersion = 21` (`platformBuildVersionName = 5.0.1-1624448`)
- **应用名称**: `BM15 PRO`（简体中文资源为 `Basket Manager 2015`）
- **权限**: `WRITE_EXTERNAL_STORAGE`（含隐含 `READ_EXTERNAL_STORAGE`）、`INTERNET`、`ACCESS_NETWORK_STATE`
- **Activity 架构**:
  - `com.blank.bm15.activity.MainActivity`（主菜单/存档管理，启动页）
  - `com.blank.bm15.activity.SelectTeamActivity`（新存档选队）
  - `com.blank.bm15.activity.HomeActivity`（主游戏界面，基于 `DrawerLayout` + Fragment 导航栈）
- **多语言支持**: 默认英文（`values/strings.xml`）、完整中文（`values-zh/strings.xml`）、完整西班牙文（`values-es/strings.xml`），其余约 45 个语言目录仅包含 Google Play Services 公共字符串。
- **Pro vs Free 差异**: `BaseActivity` 声明了未初始化/未展示的 `InterstitialAd` 字段，UI 与核心逻辑中**不存在**任何 Pro/Free 功能限制或广告拦截；主菜单 `onClickBM15PRO()` 仅跳转至 `com.blank.bm16pro` 商店页。

---

## 2. 初始名册数据（`res/raw/rosters.csv`）

- **格式**: 35,002 字节，使用纯 `\r`（CR）换行、分号 `;` 分隔。
- **数据量**: 共 571 行（1 行表头 + **570 名球员**）：
  - **30 支球队**: 共 464 名球员（各队 12～20 人不等，如 `UTA` 12 人，`HOU`/`PHI` 20 人）。
  - **自由球员（`team = "0"`）**: 共 **106 人**。
- **17 列字段**（按字母序对应 `Roster` 字段）：
  `age`, `name`, `positionFirst` (1–5), `positionSecond` (0–5, 0 为无第二位置), `potential` (2–10), `salary` (0–26,000,000), `skillBlock`, `skillPass`, `skillPhysique`, `skillRebound`, `skillShotExterior`, `skillShotFree`, `skillShotInterior`, `skillSteal` (均在 40–99), `team` (3 字母代码或 `"0"`), `yearsContract` (0–5), `yearsExperience` (0–11)。

---

## 3. 持久化与数据模型（`dao/` & `model/object/`）

### 3.1 自研反射 ORM（`BlankDao` / `BlankDatabaseManagement`）
- **数据库名**: `BM15 PRO.db` (`DATABASE_VERSION = 1`)。
- **14 张表**: `Challenge`, `Navigation`, `Game`, `Team`, `Tactic`, `Player`, `League`, `DraftRound`, `News`, `Match`, `MatchResult`, `Offer`, `Trade`, `Playoffs`。
- **映射规则**:
  - 继承自 `BlankBase`（提供 `Integer id` 主键）。
  - 通过 `BlankOrderFieldsByName` 按字段名字母序映射列；凡以 `temp` 开头的字段均为瞬态字段，不写入 SQLite。
  - 外键列类型为 `INTEGER`，存储关联对象的 `id`；`Boolean` 存储为 `0/1`。
  - 支持将 `Team`/`Match`/`MatchResult`/`Player`/`Playoffs` 导出为 `;` 分隔的 CSV。

### 3.2 14 个核心 CRUD 实体字段摘要
1. **`Game`**: `currentMatchday`(1), `currentSeason`(1), `name`, `userTeam`
2. **`League`**: `game`, `team`, `gamesWon`(0), `gamesLost`(0), `pointsScored`(0), `pointsAllowed`(0)
3. **`Team`**: `game`, `name` (3字母缩写), `fullName`, `conference`(1=East, 2=West), `division`(1–6), `color`, `salaryCap`（setter 强制钳位 `[55,000,000, 85,000,000]`）
4. **`Player`**: `game`, `team`, `name`, `age`, `positionFirst`(1–5), `positionSecond`(0–5), `potential`(`[1, 10]`), `loyalty`(1–5), `salary`(0), `yearsContract`(0), `yearsExperience`, 8 项技能（均钳位 `[40, 99]`）, `stateForm`(`[20, 99]`), `stateEnergy`(`[20, 99]`), `stateInjury`(0=健康, -1=轻伤/酸痛, >0=伤停天数)
5. **`Tactic`**: `game`, `team`, `lineupTitularPointGuard..Center`(5 名首发 ID), `lineupReservePointGuard..Center`(5 名替补 ID), `tacticBenchImportance`(默认 3, 范围 1–5), `tacticGameType`(默认 0, 范围 -2..+2), `tacticShotIntPercent`(默认 40, 范围 35–45), `tacticShotTriplePercent`(默认 40, 范围 35–45), `tacticStarOne`, `tacticStarTwo`, `tacticStarThree`
6. **`Match`**: `game`, `matchday`, `name`, `teamLocal`, `teamVisitor`, `localQuarterFirst..Fourth`(0), `localExtension`(0), `visitorQuarterFirst..Fourth`(0), `visitorExtension`(0)
7. **`MatchResult`**: `game`, `match`, `player`, `matchday`, `name`, `minutesPlayed`, `blocks`, `foulsMade`, `passesKo`, `passesOk`, `rebounds`, `steals`, `shotsInteriorOk/Ko`, `shotsExteriorDoubleOk/Ko`, `shotsExteriorTripleOk/Ko`, `shotsFreeOk/Ko`（统计字段均为 `Double`，累加带随机小数抖动，显示时四舍五入）
8. **`Playoffs`**: `game`, `team`, `conference`, `position`(1–8), `gamesWon`, `pointsScored`, `pointsDiff`, `seriesGamesWon`(累计胜场: 4=半决赛, 8=分区决赛, 12=总决赛, 16=总冠军)
9. **`DraftRound`**: `game`, `round`(1 或 2), `position`(默认 100), `marketValue`, `teamOwner`(原始归属), `teamUser`(当前持有)
10. **`Offer`**: `game`, `team`, `player`, `matchday`, `salary`（拒绝后复用存储冷却到期日 `currentMatchday + rand(10, 20)`）, `years`, `answer`(Boolean)
11. **`Trade`**: `game`, `teamA`, `teamB`, `playerA1..A3`, `playerB1..B3`, `draftRoundA1..A3`, `draftRoundB1..B3`, `answer`
12. **`News`**: `game`, `matchday`, `type`, `title`, `body`, `team1..2`, `player1..4`
13. **`Challenge`**: `teamName`, `acquired`(false), `season`（跨存档全局表，记录各队夺冠年份）
14. **`Navigation`**: `idFragment`, `idObject`（SQLite 持久化页面返回栈）

---

## 4. 赛季状态机与每日循环（`Play.java` & `ManageSeasons.java`）

整个赛季严格以 `game.currentMatchday`（`1`～`234`）驱动：

| 比赛日区间 | 阶段名称 | 核心执行逻辑 |
| :--- | :--- | :--- |
| `1..87` | 常规赛前半程（交易/自由市场开放） | 模拟当日所有比赛 -> `ManageOffers.manage` -> `ManageDevelopment.manage` |
| `88..90` | 全明星周末（无比赛） | `88` 日起交易与自由市场界面在 `HomeActivity` 提示关闭；`92` 日前仍处理未决 Offer |
| `91..166` | 常规赛后半程（`93..166` 停止处理 Offer） | 模拟当日所有比赛 -> (`<=92` 执行 `ManageOffers`) -> `ManageDevelopment.manage` |
| `167` | 常规赛结束 / 季后赛首轮生成 | `ManagePlayoffs` 生成东西部 1v8/2v7/3v6/4v5 对阵；发布 MVP 与最佳新秀新闻 |
| `168..181` | 季后赛首轮（Bo7，2-3-2 主场） | 模拟当日季后赛 -> `ManagePlayoffs.removeUnnecessaryPlayoffsMatches` |
| `182..196` | 分区半决赛（182 日生成，183..196 开打） | 同上 |
| `197..211` | 分区决赛（197 日生成，198..211 开打） | 同上 |
| `212..225` | 总决赛（212 日生成，213..225 奇数日开打） | 夺冠（`seriesGamesWon == 16`）触发新闻与 `Challenge` 解锁 |
| `226` | 赛季结算日（`MATCHDAY_PLAYOFFS_FINISH`） | `ManageSeasons.updatingPlayers`：球员退役、年龄/球龄 `+1`、合同年数 `-1`、体力重置 `99`、状态随机 `30..70`、伤病清零；清空旧新闻 |
| `227` | 续约第一轮（`MATCHDAY_RENEWAL_ROUND_ONE`） | `ManageRenewals.manage`：AI 续约或放人；更新各队新赛季工资帽 |
| `228..229` | 续约第二、三轮 | `ManageOffers.manage` 处理用户续约报价（含 +20% 伯德条款空间） |
| `230` | 交易日（`MATCHDAY_TRADE_ROUND`） | `ManageOffers` -> `ManageRenewals.finishRenewals`（未续约到期球员变为自由人并清空战术阵容）-> `Create.updateDraftRoundValues` |
| `231` | 选秀第一轮（`MATCHDAY_DRAFT_ROUND_ONE`） | `ManageDraft.manageRound1`（抽签排序 + 生成 90 名新秀 + 首轮选秀推进至用户顺位） |
| `232` | 选秀第二轮（`MATCHDAY_DRAFT_ROUND_TWO`） | `ManageDraft.manageRound2` |
| `233` | 选秀结束（`MATCHDAY_FREE_AGENTS`） | `ManageDraft.finishDraft`（落选秀前 75 名转为自由人，末尾 15 人保留未分配/丢弃） |
| `234` | 自由市场与新赛季初始化（`MATCHDAY_SEASON_FINISH`） | AI 球队通过 `ManageFreeAgency.manage` 补齐阵容 -> `currentSeason += 1`, `currentMatchday` 归 0 后 `+1` 重置为 `1` -> `deletingOldSeason` -> `creatingNewSeason` |

> **注**：UI 侧（`HomeActivity` / `DrawerItem`）在显示 `Renewals`/`Draft`/`Playoffs` 时存在 `+1` 偏移逻辑（例如 `Draft` 徽章在 `currentMatchday == 232` 显示第 1 轮、`233` 显示第 2 轮，`Playoffs` 入口在 `>= 168` 显示）。

---

## 5. 核心数学模型与游戏规则

### 5.1 建队、球队配置与赛程（`Create.java`, `SeasonCalendar.java`）
- **30 支球队与初始工资帽**（`[55M, 85M]`）：
  - **East**: Div1(`BOS` 80M, `BRO` 85M, `NYK` 85M, `PHI` 55M, `TOR` 75M), Div2(`CHI` 80M, `CLE` 70M, `DET` 60M, `IND` 75M, `MIL` 55M), Div3(`ATL` 65M, `CHA` 65M, `MIA` 80M, `ORL` 70M, `WAS` 70M)
  - **West**: Div4(`DAL` 80M, `HOU` 80M, `MEM` 55M, `NOR` 70M, `SAN` 85M), Div5(`DEN` 65M, `MIN` 60M, `POR` 70M, `OKC` 75M, `UTA` 60M), Div6(`GSW` 75M, `LAC` 85M, `LAL` 85M, `PHO` 60M, `SAC` 70M)
- **球队加权平均战力**（`Team.getTeamAverageValue` 等）：按球员排序后，第 1–3 名权重 `10`，第 4–6 名权重 `5`，第 7–10 名权重 `2`，第 11 名及以后权重 `0`。
- **赛程**: `SeasonCalendar` 硬编码 24 周共 **1,230 场**比赛，每队精确 **82 场**（41 主 41 客），分布在 `1..166` 日（其中 `88, 89, 90` 三天为全明星休赛日）。新赛季复用常规赛赛程框架，仅清空比分与季后赛赛程。

### 5.2 球员评分、位置权重与阵容优化（`Player.java`, `Lineup.java`, `Setting.java`）
- **8 项技能位置权重（`BASE_<POS>_<SKILL>`）**:
  - `PG`: PHY 25, BLK 10, STL 30, REB 20, PAS 35, INT 15, EXT 30, FRE 30
  - `SG`: PHY 25, BLK 15, STL 27, REB 20, PAS 30, INT 25, EXT 35, FRE 30
  - `SF`: PHY 27, BLK 27, STL 27, REB 27, PAS 27, INT 28, EXT 28, FRE 28
  - `PF`: PHY 31, BLK 31, STL 15, REB 31, PAS 18, INT 33, EXT 25, FRE 20
  - `C`:  PHY 31, BLK 31, STL 10, REB 35, PAS 18, INT 35, EXT 15, FRE 20
- **位置战力计算 (`getAverageForPosition`)**: 按上述权重加权求平均后执行 `(avg / 1.5) - 19`（攻防合计）或 `(avg / 0.75) - 19`（单侧攻/防），并钳位到 `[40.0, 99.0]`。
- **综合价值 (`Player.getValue`)**: `averageSkillAll + potential * 2 - age / 2`。
- **位置与状态惩罚 (`Player.getPenalty(pos)`)**:
  - 位置匹配：主位置 `0`，第二位置 `-2`，其他位置 `-7`。
  - 状态/体力惩罚（`stateForm` 与 `stateEnergy` 各自独立计算）：`>=80: 0`, `>=60: -1`, `>=40: -2`, `>=20: -4`, `<20: -8`。
- **AI 自动排阵 (`Lineup.setBetterLineup`)**:
  - 首发体力门槛 `rand(45, 55)`，替补体力门槛 `rand(25, 35)`，按 `getMatchValue(pos)` 优先主位置、再双位置替补最优替换、最后兜底任意健康球员；自动将阵容中 `value` 最高的 3 人设为 `Star 1/2/3`。

### 5.3 比赛模拟与轮盘赌模型（`Simulate.java` & `Rulete.java`）
- **上场时间 (`calculateMinutes`)**: 每组对位替补 `reserveMinutes = benchImportance + rand((benchImportance - 1)*4, benchImportance*4)`，首发 `titularMinutes = 48 - reserveMinutes`。
- **回合与加时**:
  - 常规时间固定 **120 回合**（主客交替各 60 回合）。若平局每次追加 `5` 回合（`POSSESIONS_EXTRA = 5`），并将常规赛末比分记录到 `localExtension`/`visitorExtension` 作为基准。
  - **四节比分拆分**: 从 3 组预设前三节百分比（`[21,24,29]` / `[17,24,28]` / `[22,26,33]`）随机选一组打乱，Q1-Q3 按百分比乘常规得分取整，Q4 为余数；若有加时，`extension = totalPoints - regPoints`。
- **赛前攻防修正 (`createMatchResultsAndBonus`)**:
  - 主场基础加成：`localBaseMod = (matchday >= 167) ? 2 : 1`；全队每多 1 名上场且对应位置总评 `>= 90` 的球员，`baseMod +1`。
  - 年龄差加成 `bonoAverageAge = (matchday < 167) ? (localAgeAvg - visitorAgeAvg) / 2 : 0`；战力差加成 `bonoAverageAll = (localAllAvg - visitorAllAvg) / 2`。
  - 战术倾向 `tacticGameType`（`-2..+2`）直接加到进攻修正、取反加到防守修正。
- **轮盘赌选人 (`Rulete.java`)**:
  - 首发 vs 替补概率：`benchImportance = 6 - tacticBenchImportance`，`rand(0, benchImportance) < benchImportance` 选首发，否则选替补。
  - 个体权重：伤病 `> 0` 或犯规 `>= 6` 权重为 `0`；否则为 `(skill + mod) * baseOfPosition * minutesPlayed`；对于投篮类（6/7/8），`Star1/2/3` 额外给 `minutesPlayed` 加上 `+9 / +6 / +3`。
- **单回合事件链 (`playPossession`)**:
  1. **伤病**（4% 触发且健康人数 `> 12`）：未通过体能检定则 `0 -> -1`（轻伤），`-1` 再伤则按 `0..80`（2–7天）、`81..99`（8–49天）、`100`（50–180天）重伤。
  2. **抢断**（14% 尝试，成功率 `0.5 * (Steal + DefMod)`）：成功则回合结束。
  3. **传球失误**（17% 尝试，成功率 `0.6 * (Pass + AttMod)`）：失败则回合结束。
  4. **无球犯规**（10% 触发）。
  5. **助攻**（34% 尝试，成功率 `1.0 * (Pass + AttMod)`）：成功则投篮能力 `+5%`。
  6. **出手选择**：`tacticShotIntPercent`% 选内线（倍率 `0.65`，被帽率 `11%`）；否则按 `tacticShotTriplePercent`% 选三分（倍率 `0.45`，被帽率 `9%`）或中投（倍率 `0.55`，被帽率 `9%`）。
  7. **盖帽**（9%/11% 尝试，高斯随机对抗）：成功则回合结束。
  8. **投篮犯规**（15% 尝试，高斯随机对抗）：成功则投篮值 `-10`，若打进加罚 1 球，未进罚 2/3 球。
  9. **投篮命中判定** -> 未进且无罚球时 **76%** 概率争抢篮板；若抢到篮板的球队落后分差大于阈值（`loseManyPoints`），**递归触发二次进攻回合**。
  10. **罚球**（成功率 `1.0 * (Free + AttMod)`）。
  - **注**：`MatchResult.add*()` 每次累加使用 `Util.getRandomSimulate`（3 次随机取中位数，非零时 `+1.5..2.5`，为零时 `+1.0..2.0`），因此单次事件可能记 1～3 分/次。
- **PER 与 MVP**:
  - `PER = (STL*54 + 3PM*52 + 2PM*85 + FTM*47 + BLK*39 + AST*35 + REB*27 - PF*17 - FTMiss*20 - 2PMiss*39 - 3PMiss*39 - TO*54) / MIN`
  - 单场 MVP 为胜方出场 `>= 24` 分钟且 `PER` 最高者。
- **赛后体能与状态演进**:
  - 出场球员按 `benchImportance` 增减 `stateForm` 与消耗 `stateEnergy`；未出场球员略微恢复体力。
  - 每日全局更新：伤停天数 `-1`（轻伤 `-1` 归零），`stateForm` 每日波动 `rand(-17, 15) + rand(0, (100-form)/20)`，`stateEnergy` 每日恢复 `rand(-3, 8) + rand(0, (100-energy)/20)`，均钳位 `[20, 99]`。

### 5.4 球员发展、老化与退役（`ManageDevelopment.java` & `ManageSeasons.java`）
- **分批演进**: 每日仅处理 `player.id % 10 == currentMatchday % 10` 的球员（每名球员每 10 天评估一次，参考过去 10 天平均上场时间与 `PER`）。
- **循环次数 `loops`**: 默认 3；`< 30` 岁时按潜力分档（`<=4 -> 0`, `<=6 -> 1`, `<=8 -> 2`, `<=9 -> 4`, `<=10 -> 5`），若总评 `> 90` 则 `-1`；`< 21` 岁再 `+1`。
- **成长与衰退**:
  - 成长（`age < 30` 或 `rand(1,10) < potential - 4`）：若 `perAvg + rand(potential*(30-age)+minAvg, 150) > 138` 且（`rand(1,10)>=6` 或 `avg<76`），通过位置权重轮盘赌 `+1` 某项技能。
  - 衰退（`age > 30`）：若 `rand(potential + minAvg, 140) < 55`，通过轮盘赌 `-1` 某项技能。
  - 潜力突变（1/200 概率 `±1`）；伤停 `> 100` 天或极度疲劳时额外 `-1` 技能。
- **退役（第 226 日）**:
  - 按联盟总人数动态调整概率 `1..5`（`>=650` 人时为 `5`，自由人且 `>25` 岁额外 `+3`）。
  - 满足 `(age > 40 || (age > 22 && age + 40 + prob + extra > avgSkill)) && (rand(1,5) <= prob || age > 40)` 即退役并从数据库删除。

### 5.5 季后赛与挑战（`ManagePlayoffs.java` & `ClassificationTotalFragment.java`）
- **晋级规则**: 分区 3 个赛区第一名（`positionInDivision == 1`）优先锁定，其余按战绩（`gamesWon DESC, gamesLost ASC, pointsScored DESC, pointsAllowed ASC`）补足前 8。
- **赛制**: 4 轮全部为 **Bo7**，采用 **2-3-2** 主场制（`TRUE, TRUE, FALSE, FALSE, FALSE, TRUE, TRUE`）。
- **无 Finals MVP**: 仅在常规赛结束时评选联赛 MVP 与最佳新秀（`Top100StatisticsFragment` / `RookiesStatisticsFragment`）。

### 5.6 选秀系统（`ManageDraft.java`）
- **抽签规则**: 按常规赛战绩倒序，**前 16 顺位分 4 档（1–4, 5–8, 9–12, 13–16）组内随机打乱**，17–30 顺位严格按战绩倒序。
- **新秀池**: 90 人，`potential` 为 7 次 `1..8` 中位数 `+2`（3–10）。前 2 名有 `1/50` 概率触发 20 位历史传奇球星彩蛋（`potential=10`, `age=18`, 属性 `+2`）。
- **新秀合同**: 首轮固定 4 年，第 1 顺位 `6,000,000` 递减至第 30 顺位 `400,000`；次轮 `2..3` 年，薪资 `305,000 - pick * 5,000`。

### 5.7 经济、合同、自由市场与交易（`Util.java`, `ManageRenewals.java`, `ManageOffers.java`, `ManageFreeAgency.java`, `TradeFragment.java`）
- **球员估值薪资 (`Util.getSalary`)**:
  - `((avg - 40)^4 / 400) * ((40 - age) + potential * 2 + 75) * 1.2`（有第二位置再 `* 1.1`），乘 `10` 后向 `1,000` 取整，最低 `100,000`。
- **工资帽动态演进**: 无奢侈税！工资帽范围 `[55M, 85M]`，步长 `1M`：进季后赛 `+2M`（赛区第一/半决/分决/总决/总冠军各再 `+1M`）；未进季后赛 `-3M`（赛区垫底/分区第 15 各再 `-1M`）。
- **续约与伯德条款**: 续约期（228–230 日）允许超出工资帽 **+20%**（`ManageOffers`）。
- **自由市场**: 球队人数上限 `20`，下限 `13`；薪资 `< 1,000,000` 可无视工资帽签约；赛季中（非 234 日）签约享 **80%** 薪资折扣；AI 竞价按 `(salaryCap/1M - 70)%` 修正报价吸引力。
- **交易系统（完全内嵌在 `TradeFragment`）**:
  - **市场价值 (`Player.getMarketValue`)**: 基于 `(value - 70) * |value - 70| / 4` 扣除薪资与年龄惩罚，叠加年轻高潜与 `>79` 球星加成；**仅首轮选秀权可交易**（非 230 日按战绩 `1..88` 递增，230 日按顺位 `130..14` 递减）。
  - **双模式**: 选己方（1–3 资产）时随机匹配 AI 球队，AI 要求 `3%～12%` 价值盈余（最小宽度 `7.0`）；选 AI 方（1–3 资产）时用户需多付 `3%～12%` 价值。
  - **硬性校验**:
    - 交易后双方人数必须在 `[13, 20]`（第 231 日允许低至 `7`）；
    - 薪资匹配：接收薪资大于送出薪资的一方，交易后总薪资必须严格 `< salaryCap`；
    - AI 位置深度保护：AI 送出球员后，该球员主/副位置剩余人数必须均 `> 2`。
