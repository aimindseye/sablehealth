# M6 Google Health activity display

The existing signed v1 steps channel remains unchanged. The new v2 activity cursor supports distance in km, active calories and total calories in kcal, counts of completed reconciled exercise sessions and elapsed session minutes by start day. All five projections honor per-metric and global Health Connect writer preferences, and replace the entire daily history for that metric only while a qualified today row exists. Missing daily rollups remain gaps; no summing local and cloud values, no invented source or device attribution, and no persistent changes to local records. Existing Sleep and Vitals remain local. Exercise elapsed duration includes pauses; it is not Google active minutes. Background observation is not mandatory. Actual paired Android CI, canonical build and physical acceptance required. No personal health data in source or CI.

Reference: https://developers.google.com/health/reference/rest/v4/users.dataTypes.dataPoints/dailyRollUp
