# Sable Health — staged delivery plan and quality gates

## Active roadmap — approved 2026-12-05; planning refinement 2026-12-07

This section supersedes all earlier execution orders and milestone numbering below. Historical material is retained only for traceability. Both M7/M7.1 PRs are merged: [Health #28](https://github.com/aimindseye/sablehealth/pull/28) (main `c0d664e5d03ea2d211df2faebb4633e81f7d0a46`, 0.1.19-m7.1 vc20) and [Bridge #27](https://github.com/aimindseye/sablehealth-bridge/pull/27) (main `9d6d7e4fe92eaa074b142b7c16068abfef66c2c7`, 0.7.0-m7 vc18). All six CI gates and paired physical QA passed within the reviewed scope. Canonical runs Health `19896599d04d`, Bridge `80afc897e7c9`; app/core new-code coverage Health 352/394 and 114/120, Bridge 245/286 and 69/69. Private report and screenshots remain owner-held. Independent API/HC reconciliation, background observation, and unavailable measurements were not certified; no public distribution approval.

| Milestone | Status | Scope and exit criteria |
|---|---|---|
| M7 / M7.1 | CLOSED (accepted limitations) | Five recovery series, existing activity/steps and sleep context, locale-aware display, no new data writes. |
| M8 | R10 PHYSICAL QUALIFICATION IN PROGRESS; RESET HOLD | Original approved COLMI replacement, essential backups, recovery and post-reset acceptance scope unchanged. R9.9 engineering and exact paired CI passed; R10 signed deployment and prospective arm observed. First eligible local day is 2026-12-07, completed no earlier than 2026-12-08; actual worker/readback, essential parity, backups and recovery remain required. See [M8 acceptance checklist](../M8_GADGETBRIDGE_AND_RESET_ACCEPTANCE.md). No reset/merge authorization implied. |
| M9 | PLANNED | Extend existing M3/M5–M7 source-aware reconciliation, not replace it. Ranked per-metric fallback and hiding without deletion; coherent HR windows and workout candidate matching; retain main sleep, naps and split sessions; cross-phone Titan 2 / S25 Ultra lineage and attribution where verified; independent Google API/Bridge/HC comparisons, coverage and ambiguity. No new writer by default. |
| M10 | PLANNED | Versioned personal baselines, readiness, historical sleep goals/observed shortfall, timezone-aware sleep consistency and gap-aware activity/cardio workload. One deterministic engine, source/method/context consistency, abstention and transparent components; qualified independent methods, golden vectors and real comparisons. No clinical or proprietary-score claims. |
| M11 | PLANNED | Durable private history with original provider observations, stable identities, revisions/tombstones and recomputable views; authorized incremental backfill, bounded sync, transactional reconciliation, encrypted backup/restore, retention/deletion/export and offline operation. Evaluate private homelab and PostgreSQL; no backend selected yet. |
| M12 | PLANNED / CONDITIONAL | Evaluate Open Wearables as an optional adapter (not a replacement for existing HC/Google routes); other authorized wearable adapters, Fitbit Air native/haptics feasibility, Samsung SDK where authorized, optional Sable Watch. Require live capability, license, security and lineage proof. |
| M13 | PLANNED | Reviewable, consent-controlled local-only AI Gateway/Ollama wellness assistant; initially read-only scoped health tools with bounded ranges, provenance, coverage, revocation and deterministic analytics as authority. No external LLM transmission of personal health records, no automatic writes. |
| M14 | PLANNED | Stabilization: battery/memory/startup, cache freshness, background reliability, offline/migration/restore, accessibility, security and release documentation. Reliability and quality remain mandatory in earlier milestones; include automation of small-screen regressions and failure recovery. |

M8 precedes M9 at owner request. Essential app-local backup is brought forward from M11; do not expand M8 into a durable historical database or homelab project. Existing M3.2 backup is settings-only; the inventory must identify any unique records and safe journal recovery. Reconstruct caches, re-register ring and reauthorize Google after reset. Separate Health Connect/vendor history recovery must be verified before reset. M8 has one consolidated implementation package; RESET_READY is an explicit pre-reset acceptance disposition, M8 closes only after post-reset recovery. M9 must not start beforehand.

Delivery: exact source/ZIP and draft PR(s), owner-controlled merge, per-module >=80% new-code coverage (target >=85%), no analyzer or security weakening, canonical ai-g732 build, registered private signing, exact APK installation, automated functional/visual QA and sanitized review. Reuse unchanged qualified artifacts. Maintain checklist statuses and exact evidence identities at every milestone. Titan 2 is primary physical target; retain appropriate synthetic profile compatibility.

## M9–M14 acceptance refinement (2026-12-07)

Owner requested documentation updates while M8 physical qualification continues. [FitnessTrackr research and adoption contract](FITNESSTRACKR_RESEARCH_AND_ADOPTION_2026-12-07.md) records pinned upstream findings and dispositions; [Metrics Accuracy Contract](METRICS_ACCURACY_CONTRACT.md) specifies mandatory M10 analytics evidence and relevant M9 prerequisites. This is planning only, not an implementation or release approval.

| Gate | Required additional evidence |
|---|---|
| M9 | Preserve existing Health Connect aggregate authority and Google reconciled summary replacement semantics; test same-event relays, simultaneous/disjoint sources, sparse preferred HR, watch swaps, ambiguous workout overlaps, sleep correction/naps, timezones/DST and unknown metadata. Explain selection and coverage; validate both phones independently. |
| M10 | Independently qualified algorithms and source-aware historical baselines; missing/partial/stale/calibrating states, no future leakage, explicit input eligibility, no mixed HRV methods, gap-aware load and stable results across screens. Golden/reference vectors and physical provider comparisons; no unsupported score. |
| M11 | Threat model and backend decision before deployment. Test retry/idempotency, incomplete pages and failed reads, transactional revisions, scoped deletes, offline behavior, retention and independently restored encrypted backups. |
| M12 | Connector-specific consent, actual supported data types and device metadata, route dedup, rate limits, revoke and replay handling; do not treat unknown origin as a known vendor. |
| M13 | Local-only route enforced even when paid/cloud providers are available; least-privilege reads, user consent/revocation, bounded history, no secrets/logging, no inference of absent observations. No write tools initially. |
| M14 | Measured performance and battery budgets, migration and failure injection, keyboard/touch/accessibility, warm/cold cache and stale-state regression checks. |

No expansion of M8 or M9 implementation before M8-G acceptance. No change to mandatory 80% differential coverage per changed executable module (target 85%), canonical build or owner merge policy.

## Historical roadmap (superseded execution order)

**2026-11-29 execution order after M2.1 / Bridge R13:** D1 Titan 2 primary qualification → W1 Fitbit Air reminders/haptics → M3 reconciliation and Samsung/FitMesh record coverage → M6-A private Titan 2/S25 Ultra sync → M3.1 unified dashboard → W3 Sable Watch → M4 wellness analytics → W2 native COLMI (deferred while FitMesh works) → M6-B durable history → M5 → M7. Q25 powered off; P26 not available; retain synthetic compatibility. This supersedes the old device testing order; D1 physical acceptance remains pending. See [D1 acceptance](../D1_TITAN2_ACCEPTANCE.md).

**Status (2026-11-26):** M1-C/R7/R7A are integrated. Bridge R11.4 implementation and docs are merged; unattended Q25 acceptance remains open in [Bridge issue #10](https://github.com/aimindseye/sablehealth-bridge/issues/10). M2 is the next implementation milestone. Earlier sections and immediate queue below describe the historical plan, not current merge status.

## M0/R5.4 baseline — HOLD for merge

Current app supports keyboard-first, theme, synthetic Dashboard and diagnostic-only Sources. The user reported the overview pages improved but details remain text-heavy. **No more Sources/Settings UI changes until product/data scope is validated.** Existing draft PR #1 remains under owner merge control. Historical CI pass claims do not absolve MobSF, SonarCloud and physical acceptance.

## M1-A — read-only Health Connect record-coverage probe (**next**)

**Goal:** prove access rather than infer it from installed apps or declared permissions.

- Per-type *user-initiated* READ request for selected steps, HR, sleep, HRV, resting HR, exercise, respiration, SpO2, temperature as available/declared; no WRITE.
- SDK availability, denied/granted, history/permission boundaries and feature support checked distinctly.
- For authorized classes read **counts, earliest/latest timestamp, source package(s), record subtype and coverage**; no personal metric values in shared report, logs or PRs.
- Query Android aggregate totals appropriately without conflating a record count with a health zero; isolated error handling; repeated scan is idempotent.
- No silent network, cloud OAuth, BLE, telemetry, background task or account setup.
- Export only a redacted **coverage report** with explicit user action and preview. Persist no health measurements until M1-B storage threat model.

**Acceptance:** Q25 actual user-granted API test succeeds or gives precise failure; counts/permissions/origins correspond to HC; no fabricated metrics; teardown/revoke tested; typed and contract tests/CI pass; physical keyboard and touchscreen verified.

## M1-B1 — first-run wizard and Sources/Settings 2.0 (proposed)

- Integrate six-stage setup (Welcome → Sources → Read permissions → Verify → Personalize → Review) using proven TenSeven design mechanics, **not** launcher permissions or code.
- Android-managed Health Connect READ consent with Recommended, All supported READ, and Custom presets, requested only on a user tap. Do not add WRITE/background/history access.
- One permission/provenance model shared across setup, Sources and Settings; remove outdated M0 text; preserve existing-install preferences.
- Compact Q25 411dp layout and anchored Back/Next footer, accessibility/keyboard, resumable permission returns.
- See [M1-B setup design and acceptance](M1B_SETUP_SOURCES_SETTINGS_DESIGN.md) and [GitHub issue #4](https://github.com/aimindseye/sablehealth/issues/4).

**Acceptance:** no unexpected permission prompt or onboarding reset on upgrade; partial grants/revocation remain accurate; source writer/freshness and empty-data states verified on physical Q25.

## M1-B2 — local real-data ingestion, provenance and Dashboard

- Canonical schema in [Data Architecture](DATA_ARCHITECTURE_AND_RECONCILIATION.md).
- Start with actually observed Health Connect Steps and Heart Rate via read-only access; Health Connect aggregate steps to avoid duplicated raw step totals.
- Local secure-storage/retention/deletion threat model; migrations and stable record IDs before durable storage.
- Explicitly source-labeled, timestamped real metrics and no-data/partial coverage UI. Never mix Demo values with real measurements.
- Expand Sleep/Distance/Calories only after individual record coverage is confirmed.

**Acceptance:** no duplicate on repeated import, correct source attribution, permission-revoke recovery, accurate sample/step semantics and no fabricated data.

## M2 — evidence-based charts + minimal transparent metrics (**next implementation**)

See [M2 calculation and acceptance contract](../M2_ANALYTICS_ACCEPTANCE.md). Keep existing real-data chart semantics and add local, explainable calculations and provenance. M2 does not depend on completing the remaining Bridge unattended observation.

- Honest daily/hourly steps (Android Aggregate API), sleep wake-day/naps, stage timeline, provenance-aware HRV/RHR trends.
- Local sleep efficiency and HR-zone calculators with method details. Raw RR/IBI RMSSD only if actually available.
- Versioned synthetic golden tests, null/partial/gap behavior.

**Acceptance:** no fake hourly steps, no interpolated absent HRV, no SDNN/RMSSD mixing.

## M3 — source reconciliation across apps (same phone)

- Per-metric source priority and decision trace, consent-aware source list, workout candidate matching, sleep overlap handling.
- Health Connect priority respected for Activity/Sleep aggregates. Conflicting sources flagged, not deleted.
- Source detail UI compact and keyboard-first.

**Acceptance:** synthetic duplicate matrices pass; raw records remain available; decisions reproducible and inspectable.

## M4 — recovery/strain/sleep intelligence (licensed reuse)

- Pin and evaluate Pulse Mobile / GenieMax first. Separate clearly licensed code + references.
- Expose underlying HRV/RHR/sleep components; optional composite only with sufficient historical baseline.
- Dataset/method compatibility, algorithm versioning, tests, non-diagnostic language and known limitations.

**Acceptance:** license review, golden-vector parity, insufficient-data abstention, sensitivity and baseline tests.

## M5 — companion ecosystem expansion

- FitMesh-inspired compatibility matrix with supported/conditional/unverified/unsupported status, verification date and route.
- Samsung Health Data SDK feasibility, smart-ring official route, legacy export adapters.
- Use current Google Health API via OAuth only after HC limitations are demonstrated. No legacy Fitbit Web API.
- Multi-route duplicate checks for same observation via HC and API.

**Acceptance:** separate consent/permissions, no phantom support, route lineage/test coverage.

## M6 — opt-in homelab multi-phone history

- Two phones, each owns its local HC; authenticated encrypted transport to Linux homelab.
- Review Open Wearables (MIT) vs Open Health Sync (AGPL), PostgreSQL history, tombstones, export/delete, backup/restoration, audit.
- Explicit user opt-in to upload categories and retention, server-offline graceful operation, no Mac Docker dependency.

**Acceptance:** repeated imports idempotent, app works offline, deletion propagation/scope documented, tested backups and security review.

## M7 — user-controlled AI and reporting

- Reviewable local wellness summary; share/copy to user-selected AI, or opt-in personal AI Gateway.
- Structured source citations, algorithm versions, uncertainty and non-medical limits. No invented diagnoses.
- Export and data portability without forcing vendor cloud account.

**Acceptance:** no automatic health-data upload, access revocation respected, privacy/consent controls and report reproducibility.

## Cross-cutting release gate (every milestone)

- **Branch discipline:** new feature branch + draft PR; deliver exact-source/full-file ZIP to owner; owner applies/builds/tests locally and alone merges. No force merge.
- **Android quality:** compile, assemble debug/unsigned release when relevant, JUnit, lint, Detekt, ktlint and source contracts; do not add suppressions just to pass.
- **Security/privacy:** secrets scanning, dependency scan, MobSF findings triaged rather than disabled; encryption/privacy tests; no personal health data in logs, fixtures, screenshots or PR artifacts.
- **Device:** Q25 720×720/Android 17 + Titan 2 keyboard/trackpad/touch; font scales, rotation, focus, Back; optional other phones as available.
- **Evidence:** every API/vendor assertion labeled and backed with device result or dated source. No claim of "working" based only on a manifest.
- **Provenance:** each analytic result contains source(s), method, timestamp, coverage, baseline and algorithm version.
- **Compliance:** wellness-only copy, data access consent, verified dependencies and attribution; no private premium feature bypass.

## Immediate work queue

1. Keep R5.4 UI frozen and PR draft.
2. Deliver M1-A source ZIP/PR with explicit controlled record-coverage and zero measurement logging.
3. Owner runs on Q25 after consent; separate test later on Galaxy phone with Samsung Health.
4. Publish results into evidence register **without user identifiers or metric values**.
5. Decide first eligible metrics from actual data, pin upstream candidates and perform license/security/test-vector review.
6. Only then approve the setup wizard and compact Sources/Settings design in [UX Contract](UX_ONBOARDING_AND_ACCESSIBILITY.md).
