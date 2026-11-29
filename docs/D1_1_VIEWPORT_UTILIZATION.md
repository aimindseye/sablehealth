# D1.1 — measured primary viewport utilization

D1.1 retains the D1 real-data layouts and device profiles. It changes presentation only.
The main body is measured before its vertical scroll, after safe insets and the actual app
header and navigation. Expanded square windows allocate a minimum row height from that
measurement; natural content may grow, preserving a scroll fallback for unusual data or
accessibility constraints. Smaller windows, detail pages and missing-data semantics retain
their previous behavior.

Dashboard keeps the two heroes and two wide slots. Move retains the heart-rate calculator;
Vitals and Trends keep six metrics per complete page. Sleep reserves room for stage
summaries, missing-record explanations and all-times guidance before sizing the graph.
A partially populated final page is not padded with invented readings.

Native Titan 2 light/dark tests require all six cards on complete pages and an unfilled
bottom gap no greater than 24dp on the dashboard, sleep timeline, Move, Vitals and Trends,
without scrolling before the assertion. Existing clipping, contrast and Q25 tests remain.
Owner acceptance is an overall UI and real synchronization check, not a duplicate manual
regression checklist. No Bridge change or rebuild.

Version: 0.1.5-d1.1 (6). No reader, permission, source, dependency or signing policy changes.
