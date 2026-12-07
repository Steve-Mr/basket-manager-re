# Basket Manager 2015 (`BasketManager2015-40.apk`) 完整 UI 逆向参考蓝图

> 本文档基于 `BasketManager2015-40.apk`（`aapt2` + `dexdump` 实测提取）整理，记录原版 3 个 Activity、26 个 Fragment、20 个 Adapter、35 个 XML 布局以及图标/色彩/交互规则，作为 Jetpack Compose + M3E 全面还原的唯一 UI 施工蓝图。

---

## 1. 整体导航架构（`HomeActivity` + `activity_home.xml`）

原版**没有底部导航栏（Bottom Navigation Bar）**，采用经典的 **单层抽屉（`DrawerLayout`）+ 顶部 `TopAppBar` + Fragment 返回栈**：

### 1.1 抽屉菜单结构（`HomeActivity.getDrawerAdapter`，5 个分组）

| 分组 | ID | 标题资源 (`strings.xml`) | 图标 (`res/drawable/`) | 右侧徽章 | 显示条件（对齐当前引擎） | 点击行为 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Next game** | `1` | `home_drawer_game_play_1` | `drawer_play` | - | 始终显示 | 模拟 1 天（赛前校验阵容/休赛期提示） |
| **Next game** | `2` | `home_drawer_game_play_7` | `drawer_play` | - | `matchday < 226` | 模拟 1 周（弹出 `Auto / Manual` 确认） |
| **Next game** | `3` | `home_drawer_game_play_30` | `drawer_play` | - | `matchday < 226` | 模拟 1 月（弹出 `Auto / Manual` 确认） |
| **Next game** | `4` | `home_drawer_game_analize` | `drawer_analize` | 对手队名 / `@ OPP` | 当日有用户球队比赛 | 打开对手 `TeamScreen` |
| **Management** | `10` | `home_drawer_management_team` | `drawer_team` | - | 始终显示 | 打开用户 `TeamScreen` |
| **Management** | `12` | `home_drawer_management_playoffs` | `drawer_playoffs` | - | `matchday >= 167` 或已有季后赛对阵 | 打开 `PlayoffsScreen` |
| **Management** | `13` | `home_drawer_management_classification` | `drawer_classification` | - | 始终显示 | 打开 `ClassificationScreen` |
| **Management** | `14` | `home_drawer_management_calendar` | `drawer_calendar` | - | 始终显示 | 打开 `CalendarScreen` |
| **Management** | `15` | `home_drawer_management_news` | `drawer_news` | 当日新闻条数 | 始终显示 | 打开 `NewsScreen`（默认首页） |
| **Market** | `20` | `home_drawer_market_renewals` | `drawer_renewals` | - | `matchday in 227..229` | 打开 `RenewalsScreen` |
| **Market** | `21` | `home_drawer_market_draft` | `drawer_draft` | `"1"`(231) / `"2"`(232) | `matchday in 231..232` | 打开 `DraftScreen` |
| **Market** | `22` | `home_drawer_market_trades` | `drawer_trade` | - | 始终显示（现代版全年开放） | 打开 `TradeScreen` |
| **Market** | `23` | `home_drawer_market_free_agents` | `drawer_free_agents` | - | 始终显示（现代版全年开放） | 打开 `FreeAgentsScreen` |
| **Market** | `24` | `home_drawer_market_finances` | `drawer_finances` | - | 始终显示 | 打开 `FinancesScreen` |
| **Top** | `30` | `home_drawer_top_100` | `drawer_all_players` | - | 始终显示 | 打开 `TopPlayersScreen(Top100)` |
| **Top** | `31` | `home_drawer_top_rookies` | `drawer_all_players` | - | `matchday !in 231..232` | 打开 `TopPlayersScreen(Rookies)` |
| **Other** | `41` | `home_drawer_other_challenges` | `drawer_challenges` | - | 始终显示 | 打开 `ChallengesScreen` |
| **Other** | `42` | `home_drawer_other_guide` | `drawer_guide` | - | 始终显示 | 打开 `GuideScreen` |
| **Other** | `40` | `home_drawer_other_exit` | `drawer_exit` | - | 始终显示 | 返回主菜单（带确认） |

---

## 2. 核心素材与数值视觉映射规则

### 2.1 星级图标映射（`star1`..`star6` & `news_injured`）
* **球员 (`AdapterPlayerList` / `layout_player`)**：
  * `stateInjury > 0` → `R.drawable.news_injured`
  * `potential >= 9` → `R.drawable.star6`
  * `potential >= 7` → `R.drawable.star5`
  * `potential >= 5` → `R.drawable.star4`
  * `potential >= 3` → `R.drawable.star3`
  * `potential >= 1` → `R.drawable.star2`
  * 其他 → `R.drawable.star1`
* **球队 (`TeamAllFragments` / `AdapterSelectTeamList`)**：
  * 平均潜力 `>= 9` → `star5`，`>= 7` → `star4`，`>= 5` → `star3`，`>= 3` → `star2`，否则 `star1`（选队页最高到 `star6`）。

### 2.2 选秀球探模糊区间（`AdapterDraftList`）
* **潜力 (`POT`)**：`> 7 -> "A"`，`> 4 -> "B"`，其他 `-> "C"`
* **进攻/防守评分 (`ATT` / `DEF`)**：按 5 分一档向下取整（`40, 45, 50, ..., 90`）。

### 2.3 新闻图标映射（13 种 `NewsType` -> `news_*.png`）
`ADVICE -> news_advice`, `INFO -> news_info`, `WON -> news_won`, `LOST -> news_lost`, `MVP -> news_mvp`, `INJURED -> news_injured`, `RECOVERY -> news_recovery`, `TRADE -> news_trade`, `TROPHY -> news_trophy`, `PLAYOFFS -> news_playoffs`, `WORLD_FINAL -> news_world_final`, `IMPROVE -> news_improve`, `DECLINE -> news_decline`.

---

## 3. 全量页面与原始布局映射表

| 页面 | 原版 Fragment / Activity | 原版 XML 布局 & Adapter | 核心信息密度与交互要点 |
| :--- | :--- | :--- | :--- |
| **MainMenu** | `MainActivity` | `activity_main.xml`, `spinner_game.xml`, `dialog_new_game_default.xml` | 顶部标题 + `New game` / `Custom game`（支持本地 `.csv` 导入）+ 存档列表（左队色条、存档名/队名、右赛季/比赛日；点击进入、长按删除） |
| **SelectTeam** | `SelectTeamActivity` | `activity_select_team.xml`, `spinner_team.xml` | 30 队列表：星级 + 队名/工资帽 + 右侧 `AGE \| ATT \| DEF \| RAT`，点击确认开档 |
| **News** | `NewsFragment` | `fragment_list.xml`, `spinner_news.xml` | 左侧 `news_*` 图标 + 标题 + 右上角比赛日 + 正文；点击比赛新闻跳转当日 BoxScore，点击球员/球队新闻跳转详情 |
| **Team (4 Tab)** | `TeamAllFragments` | `layout_team.xml` + 4 子页 | 共享顶部球队头（星级、队名、分区、右侧 `Starters / Substitutes / Rest` 均分 + 队色底线） |
| ↳ **Squad** | `TeamSquadFragment` | `fragment_team_squad.xml`, `spinner_player.xml` | `Starters / Substitutes / Rest` 三段紧凑列表；点击进球员详情，长按指定阵容位置；底部 `Auto lineup` + `Draft Rounds` |
| ↳ **Lineup** | `TeamLineupFragment` | `fragment_team_lineup.xml`, `dialog_team_players.xml` | `PG..C` 五组双按钮（左蓝首发 / 右绿替补）；点击弹窗按「第一位置 / 第二位置 / 其他位置」分组选人；底部 `Auto lineup` + `Remove lineup`；保留现代 `LineupSynergyEngine` 摘要 |
| ↳ **Tactics** | `TeamTacticFragment` | `fragment_team_tactic.xml` | 4 组 3 档滑块（`Game Type`, `Bench Importance`, `Interior Shot`, `3PT`）+ 3 个球星按钮（`+3`, `+2`, `+1`） |
| ↳ **Statistics** | `TeamStatisticsFragment` | `fragment_team_statistics.xml`, `spinner_match_result.xml` | 紧凑表格：`Name \| Pla \| Min \| Pts \| Reb \| Ast \| Blk \| Stl \| Per` + `Total Team` 汇总行 + 常规赛/季后赛切换 |
| **Player (2 Tab)** | `PlayerAllFragments` | `layout_player.xml` + 2 子页 | 共享顶部球员头（星级/伤病、姓名、位置、右侧 `AGE \| FOR \| ENE \| RAT` + 队色底线） |
| ↳ **Skills** | `PlayerSkillsFragment` | `fragment_player_skills.xml` | `Attack Skills`（Pass / Inside / Exterior / Free）+ `Defense Skills`（Body / Blocks / Rebounds / Steals）进度条 + 合同信息 + `Exchange positions` 按钮 |
| ↳ **Statistics** | `PlayerStatisticsFragment` | `fragment_player_statistics.xml` | `Games` + `PER` + `Average minutes` + 3×3 数据九宫格（场均大字 + 总计小字） |
| **Calendar (2 Tab)** | `CalendarAllFragments` | `fragment_calendar.xml`, `spinner_calendar.xml`, `spinner_match.xml`, `spinner_game_result.xml` | **Tab 0**：左侧 `92dp` 比赛日条（日号 + 主客图标 + 对手，长按快进）+ 右侧当日赛果列表（点击进 Tab 1）+ 底部 `Play`；**Tab 1**：四节比分表 + 主客两队 BoxScore |
| **Classification** | `ClassificationAllFragments` | `spinner_team.xml` | 3 Tab（`Total / East / West`），`# \| Team \| WON \| LOS \| SCO \| CON`，第 8 名后画季后赛分界线，点击进球队 |
| **Playoffs** | `PlayoffsFragment` | `spinner_playoffs.xml` | 按轮次分组对阵列表（支持切换保留现代可视化对阵树） |
| **Top 100 / Rookies** | `Top100AllFragments` / `RookiesAllFragments` | `fragment_top_100.xml`, `spinner_player.xml`, `spinner_match_result.xml` | 2 Tab（`Players / Statistics`）+ 右上角 `Filter` 按钮（按位置筛选 / 按单项数据排序） |
| **Trade** | `TradeFragment` | `fragment_trade.xml`, `dialog_team_players.xml` | 统一单画布：选队按钮（选己方=兜售，选对方=询价）+ 3 个资产槽位（球员/选秀权）+ `Find offers` → 报价确认弹窗（`Accept / Try other / Cancel`） |
| **Free agents** | `FreeAgentsFragment` | `fragment_top_100.xml`, `spinner_player.xml` | 顶部可用空间 + `Filter` + 紧凑合同模式列表（`AGE \| YRS \| SAL \| RAT`），点击弹出 `ContractNegotiationDialog` |
| **Renewals** | `RenewalsFragment` | `fragment_list.xml`, `spinner_player.xml` | 到期球员列表 + 忠诚度态度提示，点击弹出 `ContractNegotiationDialog` |
| **Draft** | `DraftFragment` | `spinner_draft.xml` | 轮次/顺位栏（支持 `Sim to my pick` / `Auto pick`）+ 球探评分列表（`POT(A/B/C) \| AGE \| ATT \| DEF`），点击确认选中 |
| **Finances** | `FinancesFragment` | `fragment_team_statistics.xml`, `spinner_finance.xml` | `Bm15TeamHeader` + 多年度薪资表格（`Name \| Year 1..4/5`）+ `Total / Salary Cap / Salary available` |
| **Challenges** | `ChallengesFragment` | `fragment_list.xml` | 30 队夺冠成就列表（进度 `X / 30` + 最早夺冠赛季） |
| **Guide** | `HomeActivity` Guide | `strings.xml` (`news_*`) | 内置游玩指南列表 |
