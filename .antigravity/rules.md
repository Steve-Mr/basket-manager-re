# Basket Manager RE - Engineering & Code Quality Rules

> Authoritative architectural contract, invariants, and quality gates live in [../AGENTS.md](../AGENTS.md).

- **Source Code Language**: Standard English only in `.kt`/`.java`. NEVER hardcode `[一-龥]` or bilingual bracket annotations.
- **Trade Machine**: Unified smart canvas (Shop Assets / Target Inquiry / Two-Team Evaluation).
- **Invariants & Quality Gates**: Pure `domain/engine/*`, BM15 core + By-Design registry in `AGENTS.md`, `./gradlew testDebugUnitTest assembleDebug --console=plain` must pass 100%.
