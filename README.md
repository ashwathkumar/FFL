# FFL

An Android productivity app that tracks what you have decided matters right
now, and stays out of the way when life does not cooperate.

## The one rule

**The app shows presence, never absence.**

Every productivity app that ends up making people feel bad got there through a
number that can go down. FFL does not have one.

- No streaks. Nothing accumulates, so nothing can break.
- No completion percentages. Anything under 100% reads as failure.
- No "0 this week". Absence is rendered as nothing, not as zero.
- No red for a miss. Red is for destructive actions only.
- Nothing is ever late or overdue. Undone work from an earlier day simply
  arrives in Today, unmarked. You already know; saying it again only stings.
- The widget shows the list, never a count. A number on a home screen is one
  glance away from being a score.

The single nudge the app allows itself is an offer to change the goal, never a
complaint about the gap: *"Nothing logged here. Still a Focus?"*, with buttons
to move it.

## Focus, Floor, Later

One axis of attention, not three buckets:

| | |
|---|---|
| **Focus** | What you are pushing on |
| **Floor** | What you are keeping steady |
| **Later** | Parked on purpose — a decision, not a lapse |

Areas are durable and outlive periods. The tier lives on the assignment, keyed
by period and area, so an area can be a Focus in one quarter and Later in the
next without losing its history. Periods are contiguous, non-overlapping, and
exactly one is open at a time — and a period is whatever length you meant it
to be, not necessarily a quarter.

Low capacity is **declared by you, never inferred by the app**. Switching on
*Ease off* narrows the board to your Floor. It is stored as spans rather than
a flag, so a look back can acknowledge the dip honestly instead of leaving you
to explain a quiet fortnight to yourself.

## What it does

- **Board** — your areas, sorted into Focus, Floor and Later, with an optional
  sentence of intent on each
- **Today** — today's tasks, with Upcoming and Anytime collapsed behind their
  headers; repeats, optional time-of-day windows, and a per-task flag for work
  that belongs in the day without padding its count
- **Lists** — named bodies of work that stay out of the day until something in
  one is given a day
- **Reminders** — a daily digest pinned silently to the shade, and per-task
  alarms that survive reboots and clock changes
- **Widget** — the day, tickable, with the current Focus
- **Period close** — a look back that reports rather than grades, and the
  re-sort that is the point of it
- **How it's been going** — the board in the past tense: counts, recency and a
  week-by-week strip, with no ratios, no streaks and nothing to compare against
- **Backup and restore** — one readable JSON file you can keep anywhere, plus a
  copy carried by Android's own backup with no setup

## Your data stays on the device

The app has **no `INTERNET` permission**. There is no account, no sync and no
analytics, and nothing in it can send your data anywhere. The backup file goes
wherever you put it, and nowhere else.

## Building it

- JDK 17 (Android Studio's bundled JBR is fine)
- `minSdk` 26, `targetSdk` 35
- Compose with Material 3, Hilt, Room, Glance, single `:app` module

```
./gradlew :app:assembleDebug
```

Dynamic colour is deliberately off: the three tier hues carry meaning and
cannot be reassigned by the system wallpaper.

## Licence

MIT. See [LICENSE](LICENSE).
