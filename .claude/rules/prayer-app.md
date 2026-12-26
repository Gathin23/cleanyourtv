---
paths:
  - "companion/**"
---

# The prayer app

- **Alarms.** `Plan` picks the next event, `Alarms` sets that single alarm, and `AlarmReceiver` sets the following one
  before starting `AdhanService`. The library leaves stray milliseconds on its times, so `Times` truncates to the
  minute; without that an adhan can fire twice.
- **Pausing video.** `PlayingApps` is a notification listener only because Android requires one to see media sessions.
  `AdhanService` resumes only what it paused. Live TV cannot be paused: `CoverActivity`, an empty screen
  behind the adhan, makes it fall silent. Only for sessions with no pause action, as leaving an app can lose its video.
