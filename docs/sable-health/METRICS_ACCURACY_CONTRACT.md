# Sable Health — Metrics Accuracy Contract (M9 prerequisites / M10 acceptance)

Planning contract, 2026-12-07. Applies to new analytics and revisions after M8-G; existing qualified measurements remain intact. Wellness information, not clinical diagnosis/treatment or proprietary-score replication. Source inspiration and rejected patterns: [FitnessTrackr review](FITNESSTRACKR_RESEARCH_AND_ADOPTION_2026-12-07.md). No numerical algorithm, weight, window length or clinical threshold selected here.

## Result envelope and state machine

Every result carries algorithm ID/version, input IDs/revisions and reconciliation policy version, metric and units, interval/local date/zone, source and measurement method/context, coverage (observed time/sample counts and expected basis where known), baseline cohort/horizon/count/last valid observation, computation timestamp and freshness, component values and eligibility/reason codes. A measured zero differs from null/unavailable. Derived numbers are never presented as vendor observations. Use explicit states: waiting for completed sleep, partial, calibrating, stale, unavailable, available; distinguish permission denial, error and conflict. Optional missing components cannot create a reassuring default. Essential input missing/incompatible or inadequate baseline => no composite. Expose underlying qualified measurements even when score withheld.

## Method requirements

| Metric | Required behavior |
|---|---|
| Sleep | Preserve main/nap/split identity, completion and classification evidence; wake-day in declared zone, union selected nonoverlapping asleep intervals, unknown stages stay unknown. Retain existing complete-partition and in-bed versus session ratio semantics. No elapsed-session-equals-asleep assumption. |
| Sleep goals/shortfall | Effective-date goal; compare observed complete eligible dates only, disclose missing dates and partial coverage. No nap-only evidence for overnight deficit, no claim of total physiological debt. Keep planned goal distinct from result being graded. |
| Regularity | Local calendar and circular clock-time statistics where suitable, handle DST and shift work; no sleep regularity index unless actual sleep/wake epochs and necessary coverage established. |
| HRV and RHR | Baseline per verified source/method/context; no RMSSD/SDNN pooling, no proxy raw RR intervals. Prior observations only; robust outlier handling without erasing raw records or resetting freshness on rejection. Device/method switches trigger recalibration or justified compatibility. |
| Readiness | Completed eligible main sleep plus compatible HRV/RHR and sufficient prior baseline; optional respiration/temperature only with validated context. No score before calibration or when stale/missing. Versioned deterministic component trace shared across UI and local AI; corrections explicitly invalidate/recompute. Experimental label unless independently supported. |
| Cardio load | Integrate qualified adjacent timestamped HR samples, deduplicate and exclude excessive gaps; one sample is not elapsed coverage. Explain estimated max-HR, zone method, coverage and load units. No weighted activity minutes misrepresented as measured zone minutes. |
| Training | Observed sessions only; compare recent/longer observed load, not injury or overtraining prediction. Strength requires actual exercise, sets/reps/load/effort and independently qualified method. Missing workout days are not confirmed rest. |
| Excluded | Biological age, illness probability, tissue-repair/freshness percentage, unsupported energy reserve or confidence forecasts, proprietary-score equivalence. Any future reconsideration requires separate scope and method evidence. |

## Validation matrix (mandatory before availability)

1. Independent public-method reference and license review, documented units, assumptions, thresholds, complexity, expected ranges and rationale before selecting a formula. No reuse of upstream protected implementation by default.
2. Synthetic golden vectors and independent reference implementation comparisons (document tolerances); invalid input, numerical boundaries, missing/zero distinction, contradictory stages, sparse intervals, duplicated and out-of-order samples, stale/partial states and outliers.
3. Same-time multiple sources, watch swaps, HRV method mismatch, source metadata ambiguity, relay duplication, late correction and historical replay. No future information in prior-day baseline; consistent result across UI, export and AI tools.
4. Calendar midnight, DST 23/25-hour days, timezone switch, overnight/split/nap/shift-work cases. No fictitious hours or imputed sleep stages. Historical goal changes must not retroactively grade earlier dates.
5. Actual owner-consented provider/Health Connect comparison on physical devices with provenance and window alignment; synthetic behavior does not establish wearable or clinical accuracy. Record unresolved discrepancies and limitations; hold unsupported results.
6. Measure performance on Titan 2 and applicable emulator profiles; offline operation, cached-result invalidation, restart, permissions and keyboard/touch UI. Retain >=80% actual differential executable coverage per affected module (target >=85%), no weakened analyzers/security, canonical ai-g732 build, registered signing, exact candidate CI and physical review.

## Review disposition

Each proposed analytic method needs a dated decision record: accepted, experimental, deferred or rejected; exact implementation/reference versions, coverage, tests, source compatibility, known limitations and owner approval. Unknown values and unverified routes remain unknown. No score launch merely because a chart or source field exists. No actual implementation or method qualification is claimed by this contract.
