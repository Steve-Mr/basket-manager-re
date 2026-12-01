# Basket Manager RE - Engineering & Code Quality Rules

> Authoritative architectural contract, invariants, and quality gates live in [AGENTS.md](./AGENTS.md).

## 1. UI Information Architecture & Concise Titles
- **Concise UI Titles**: All screen titles, section headers, tab labels, table column headers, and action buttons MUST be short, clean, and punchy (`Roster`, `Lineup`, `Team Stats`, `Tactics`, `Finances`, `Starters`, `Reserves`, `Bench`).
- Avoid overly verbose sentences, redundant subtitles, or decorative emoji clutter. Use Material 3 semantic icons instead.

## 2. Language & Internationalization (i18n) Standards
- **English-First UI**: Default UI and all `.kt` source code use clean, standard English.
- **No Hardcoded Chinese in Code**: NEVER hardcode Chinese characters (`[一-龥]`) or bilingual bracket annotations in `.kt` files.
- **Localization Flow**: `app/src/main/res/values/strings.xml` (default English) and `app/src/main/res/values-zh/strings.xml` (Chinese).

## 3. Architecture & Simulation Integrity
- Follow all 5 Architectural Invariants in `AGENTS.md` (pure `domain/engine/*`, unified `ContractEngine` salary, decoupled `DraftEngine` archetypes, `LineupSynergyEngine` + BM15 `Rulete` fidelity, multi-season atomic rollover, unified Trade Machine canvas).
