# Basket Manager RE — Developer & Agent Architectural Guidelines

This document is the definitive engineering contract for all AI coding agents and human contributors working in `basket-manager-re`.

---

## 1. Five Architectural Invariants

### Invariant 1: Pure, Stateless Domain Simulation Engines (`domain/engine/*`)
* **Rule**: All simulation, valuation, scheduling, development, draft, playoff, and synergy engines under `app/src/main/java/top/maary/basketmanager/re/domain/engine/` **MUST** remain pure Kotlin with zero framework dependencies.
* **Prohibitions**:
  - **NEVER** import `android.*`, `androidx.*`, SQLite, `Context`, or Compose types inside `domain/engine/*` or `domain/model/*`.
  - **NEVER** embed business validation or valuation math directly inside Compose UI screens.
* **Standard Pattern**:
  - Engines accept immutable domain models (`Player`, `Team`, `Tactic`, `StandingsItem`, `DraftPick`) and return explicit result/report objects.
  - All engines must be 100% unit-testable on the JVM via `./gradlew testDebugUnitTest`.

### Invariant 2: Single Source of Truth for Valuation, Weights & Timelines
* **Rule**: Each core game mechanic has exactly one authoritative formula or state machine.
* **Prohibitions**:
  - **NEVER** maintain conflicting salary valuation formulas across Free Agency, Renewals, and UI dialogs; all market salary calculations route through `ContractEngine.calculateMarketDemandSalary`.
  - **NEVER** couple rookie prospect generation in `DraftEngine` directly to `Player.getBaseOfPosition`; `Player.getBaseOfPosition` is reserved strictly for OVR calculation and `RuleteEngine` event weighting.
  - **NEVER** let `OffseasonScreen` phase indices diverge from `GameRepositoryImpl.advanceMatchday` (`226` Retirements -> `227..229` Renewals -> `230` Trade Day -> `231..232` Draft R1/R2 -> `233` Free Agency -> `234` Season Kickoff).

### Invariant 3: Multi-Season State Integrity & Reactive Repository Refresh
* **Rule**: Rolling over from Season N to Season N+1 on Day 234 must leave every subsystem in a valid, playable state, and ViewModels must immediately reflect database mutations.
* **Prohibitions**:
  - **NEVER** allow `autoSimulateTo` to cross a season boundary (`current.currentSeason == startSeason` guard).
  - **NEVER** skip recreating fresh Round 1 & Round 2 `DraftPick` rows or re-optimizing `Tactic` slots on Day 234 rollover.
  - **NEVER** cache `allTeams` or `userTeam` in `GameDashboardViewModel` only on `loadGame`; `refreshGameData` MUST reload them so offseason salary cap adjustments propagate immediately.

### Invariant 4: Material 3 Expressive UI, Single-Language Discipline & Unified Trade Machine
* **Rule**: All UI screens must follow Material 3 Expressive container hierarchy, concise English-first copy, and single-language purity.
* **Prohibitions**:
  - **NEVER** hardcode Chinese characters (`[一-龥]`) or bilingual mixed bracket labels (e.g. `"Starters (首发)"`) inside `.kt` files.
  - **NEVER** clutter headers, tabs, or buttons with decorative emojis; use Material 3 semantic icons instead.
  - **NEVER** split `TradeScreen` into separate Shop/Inquiry/Evaluate tabs; it remains a unified smart canvas.
* **Localization Path**:
  - English default strings: `app/src/main/res/values/strings.xml`
  - Chinese localization: `app/src/main/res/values-zh/strings.xml`

### Invariant 5: BM15 Authentic Core vs. Intentional Modernizations Registry
Future changes MUST preserve this explicit boundary between authentic `BasketManager2015-40.apk` mechanics and intentional modernizations:

| Mechanism | Policy | Details |
| :--- | :--- | :--- |
| **Position Weights & Slot Penalties** | **BM15 Authentic** | Exact 8-skill × 5-position `Player.getBaseOfPosition` weights; `0 / -2 / -7` slot penalties applied in `MatchSimulationEngine` & `RuleteEngine`. |
| **Match Bonuses & 2nd-Chance Rebounds** | **BM15 Authentic** | `>= 90` star team bonus, `bonoAverageAge`, `bonoAverageAll`, and trailing `loseManyPoints` second-chance rebound possession (depth-capped). |
| **Trade Core Constraints** | **BM15 Authentic + R2 Picks** | 3%–12% AI surplus window, AI positional depth protection (`> 2` remaining), over-cap salary-dump allowance, dynamic pick valuation; **2nd-round picks remain tradable (By Design)**. |
| **Offseason Timeline (`226..234`)** | **BM15 Authentic** | Retirements (`226`) -> Renewals (`227..229`) -> Trade Day (`230`) -> Draft (`231..232`) -> Free Agency (`233`) -> Kickoff (`234`). |
| **Match Pace & Scoring** | **Modernized (By Design)** | 190 possessions with strict `+1` box-score increments and modern `MatchResult.per`. |
| **Playoffs & Draft Lottery** | **Modernized (By Design)** | `2-2-1-1-1` playoff home-court format; top-14 4-bucket draft lottery. |
| **Market Window & Salary Cap Bounds** | **Modernized (By Design)** | Trade & Free Agency open all season (no Day-88 lock); dynamic salary cap range `[50M, 120M]` (`BRO`/`NYK` start at `85M`). |
| **Retirement & Rookies** | **Modernized (By Design)** | Smooth veteran retirement curve + league overload cleanup (`> 650` pool); decoupled archetype-based rookie generation (`DraftEngine`). |
| **Lineup Synergy** | **Modernized (By Design)** | Bounded modern basketball synergy (`LineupSynergyEngine`: Spacing, Inside-Out Gravity, Playmaking, 4v5 Liability, Rim/POA Defense, Pace). |

---

## 2. Verification & Quality Gates

Every code modification must pass all three gates before committing:
1. **Unit Tests**: `./gradlew testDebugUnitTest --console=plain` (100% pass rate).
2. **Debug APK Build**: `./gradlew assembleDebug --console=plain` (0 compilation/packaging errors).
3. **Single-Language Check**: Zero `[一-龥]` matches in `app/src/main/java/`.

---

## 3. Multi-Agent Dual-Loop Review Policy

For medium-to-large refactorings or simulation/UI feature work:
1. Implementer builds and verifies against the Quality Gates.
2. Launch an independent read-only reviewer subagent (`research`) to audit the diff against all 5 Architectural Invariants, edge cases, and test coverage.
3. Address any `REVISE_REQUIRED` findings and re-verify before opening a PR.

---

## 4. Stage-Gated Atomic Commits & Remote Push Policy

1. Commit cleanly upon completing and verifying each self-contained stage using semantic prefixes (`feat:`, `fix:`, `refactor:`, `docs:`, `test:`).
2. Push each verified branch promptly to `origin` and open focused Pull Requests.
