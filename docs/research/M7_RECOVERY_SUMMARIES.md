# M7: daily Google Health recovery

Five daily recovery metrics use signed /v3/recovery. Daily provider-calculated RHR, average RMSSD, daily mean SpO2, main-sleep mean respiratory rate and nightly skin temperature delta are deliberately distinguished from current spot samples and core temperature. Automatic mode selects a fresh seven-day provider series if today or yesterday is observed; no day shifting, invented timestamps, mixed local/cloud history or inferred device identity. Explicit source selections stay local. Today/yesterday availability is not a claim of live measurements. Trends means exclude today. Sleep methods show same-date recovery context, not session-level or same-device attribution. Existing Fitbit sleep stages, Health Connect reads, activity metrics, permissions and ring import paths remain unchanged.

No new Health Connect writes, OAuth scopes or dependencies. Missing/invalid/incomplete data stay missing, with existing local fallback. The reconcile response reports a provider policy rather than verified wearable identity. Existing sleep sync already reconciles Google wearable sessions; all-device sleep replacement and further native ring measurements are not implemented. M7 requires author CI, canonical paired builds and bounded automated physical QA. No mandatory background observation.

Official reference:
https://developers.google.com/health/reference/rest/v4/users.dataTypes.dataPoints
https://developers.google.com/health/reference/rest/v4/users.dataTypes.dataPoints/reconcile
