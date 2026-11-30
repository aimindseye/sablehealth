# M3 — local multi-wearable sources

## Accepted baseline
W1 Health PR #20 and Bridge PR #18 merged. Owner confirmed phone reminders and matching COLMI R02 SpO₂ record value, timestamp and Gadgetbridge writer in Health Connect and Sable Health. This establishes the writer/data path, not proof of all ring measurements or unattended sync. Do not embed physical health evidence in the repository.

## Use
- Tap the source label under Sable Health in the main header for All sources, a mapped wearable group or an individual writer app. It applies across all five tabs.
- Sources > Identify wearables: explicitly map Gadgetbridge to COLMI R02, Google Health and the Fitbit-only Bridge writer to Fitbit Air, and Samsung Health to the actual Galaxy Watch only when that app represents one wearable. If a writer exports multiple devices leave the mapping unset.
- Sources > Preferred sources: strict per-metric writer preference in All sources mode. Missing selected-source observations are missing, not zero and not replaced silently.
- Sources > Compare measurements: independent today-only reads for two writers with a common time window. Select the same metric and compare; do not add the values.
- Sources > Source coverage: candidate and selected writers in the current bounded view. Selected raw observations show their actual times; aggregates show the calendar day, not a fabricated sync timestamp. Use existing record coverage scan for additional discovery.
- Observation details preserve writer package, timestamp and available reported manufacturer/model. User-mapped wearable labels are configuration, not proof of hardware identity.

## Reconciliation contract
Activity totals use Health Connect Aggregate API and its user-managed Activity priority, including scoped dataOriginFilter requests. No addition of independent writer totals. Hourly steps share the same scope as daily steps. Vital selection is latest reported sample per day among filtered candidates, not a cross-device average. Sleep and exercise session counts select nonoverlapping completed sessions using the existing longer-span deterministic rule; overlaps are excluded from the projection only and original records are not edited/deleted. Explicit source preference takes precedence before resolution. History notes expose candidate count, selected writer scope and excluded overlaps. Conflicts are not clinical judgments. See https://developer.android.com/health-and-fitness/health-connect/aggregate-data and https://developer.android.com/health-and-fitness/health-connect/read-data.

Discovery is bounded: recent raw pages, aggregate contributing origins, and a bounded metadata page for unfiltered cumulative metrics, supplemented by the existing manual coverage scan. It is not exhaustive. Device metadata is optional; aggregates cannot be filtered by physical device within a writer app. Mappings are explicit, not automatic; selection stores exact writer sets. If mappings change, reselect the desired group.

## Boundaries
Only Sable Health changes. Bridge, Fitbit, Gadgetbridge, Samsung Health, Advanced Protection, Health Connect permission scopes, dependencies, signing and W1 reminders remain unchanged. No network, raw record persistence, writing to Health Connect, or deleting provider data. Comparison is foreground only; results are transient and discarded when leaving the dialog/backgrounding. No direct BLE or cross-phone sync.

## Qualification
CI, Sonar, security, per-module changed executable line coverage >=80%, existing Titan 2 and synthetic S25 Ultra native frame contract, native source-picker and preference assertions, and owner physical acceptance remain mandatory. Synthetic fixtures only in automated tests. Owner confirms source mapping, exact filtered SpO₂, no doubling of steps, preserved Fitbit sleep/Bridge sync and W1 phone reminder. Do not claim measurement completeness, real-time sync, or physical S25 Ultra acceptance before evidence.

## M3.1 physical regression correction
The first M3 candidate passed automated native qualification but the owner found that analytics methods were not discoverable from the four tab overviews. The live Sleep, Move, Vitals and Trends headings now offer Methods & sources in graph and text modes. Titan 2 uses the labeled focusable control in the existing heading row; narrower layouts use its accessibility-labeled sources icon. The dialog reads the existing filtered snapshot, not a second health query. Sleep shares the selected session with the page. The existing per-metric history details and Sleep details remain available.

Repeat all prior M3 CI/security/coverage and device gates for the new exact commit. Native instrumentation must open and close the methods entry with full unclipped bounds without scrolling in each of the eight tab/mode combinations for each theme and profile, and retain the 16 additional overview frames per profile (50 total). The owner must repeat physical acceptance, including the multi-display Titan 2 screenshot capture, without treating prior candidate evidence as acceptance of this revision. Real-data dialogs open only when the local snapshot is loaded; missing observations remain missing. Demo fixtures are not represented as live records.
