# W1 — Movement reminders

- Default off. Settings > Movement reminders; select 30/45/60/90/120 minutes,
  active start and quiet start (local hours; overnight windows supported).
- Periodic timer, not automatic inactivity detection. “Moved” in the notification
  or “I moved” in Settings restarts it. No step/HR/sleep data is read or saved.
- Android inexact alarms, single pending token, stale/early/late delivery suppressed,
  quiet window enforced at delivery, no catch-up bursts. Reboot, wall-clock/zone
  changes and package update reset the schedule. Android can delay delivery; force
  stop prevents background delivery until app reopened.
- Phone vibration via a dedicated silent notification channel, subject to user
  notification permission, channel settings and Do Not Disturb. No foreground
  service, exact alarm, battery exemption, internet or Bluetooth permission.
- Fitbit direct haptics intentionally unavailable. The experimental Golden Gate
  session is not coexistence-qualified. In particular the fitbit_air package
  changelog describes a shared Gattlink/DTLS channel and Google Health reconnect
  after interference. https://pub.dev/packages/fitbit_air/changelog
  No scan, pairing change, command, haptic intensity write or third-party SDK.
  Revisit direct routing only with evidence of non-disruptive coexistence and
  verified restoration; do not disturb current pairing or Bridge.
- Android inexact alarm guidance:
  https://developer.android.com/develop/background-work/services/alarms
- Test: policy + Robolectric persistence/alarm/notification/receiver, existing
  native Titan 2 and Q25 light/dark regressions plus movement-reminders screenshot.
- Owner: turn on reminders, test phone notification, confirm one real reminder
  during ordinary usage and Fitbit synchronization still works. Turn off if unwanted.
- Compact layout keeps the schedule hours side by side on smaller viewports;
  delivery status rows are single-line where space permits. Native tests require
  the schedule controls, both delivery statuses and test action fully visible
  without scrolling in the default-off state, on Q25 and Titan 2.
- Version 0.1.6-w1 (7). Health only; Bridge unchanged.
