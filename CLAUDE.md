# FFL

A productivity app that tracks what someone has decided matters right now, and
stays out of the way when life does not cooperate.

## The one rule

**The app shows presence, never absence.**

Every guilt-inducing productivity app got that way through a number that can go
down. Before adding anything that displays progress, check it against this:

- No streaks. Nothing that accumulates can break.
- No completion percentages. Anything under 100% reads as failure.
- No "0 this week". Absence is rendered as nothing, not as zero.
- No red for a miss. Red is for destructive actions only.
- Nothing is ever "late" or "overdue". Undone work from an earlier day simply
  arrives in Today, unmarked. You already know; saying it again only stings.
- A repeat is the exception, in the same spirit: a missed day of it is gone
  rather than doubled up in Today, because today's is the one that counts. A
  windowed task is in the day from the start (Later today), not hidden until
  its window opens — a plan you cannot see at 8:00 is not a plan.
- The digest reports, never grades: how many tasks are waiting and what you
  said matters. No "you completed 2 of 5 yesterday".
- A count inflated by the baseline is a count that stops meaning anything, so
  anything can be set not to count. "Brush teeth" belongs in the day without
  making the digest say nine when the day holds three.
- "Last touched 3 days ago" is a mirror. "2/5 this week" is a scold. Same data.
- The widget shows the list, never a count. A number on a home screen is one
  glance away from being a score.

The one legitimate nudge is an offer to **change the goal**, never a complaint
about the gap: *"Writing is a Focus this quarter. Nothing logged in 12 days —
still a Focus?"* with buttons to move it to Floor or Later.

## The model

`Tier` is one axis of attention, not three buckets:

- **Focus** — actively pushing on it
- **Floor** — keeping the baseline, not growing it
- **Later** — consciously parked. A decision, not a lapse.

Areas are durable and outlive periods. The tier lives in `Assignment`, keyed by
(period, area), so an area can be Focus in Q1 and Later in Q3 without losing its
history.

Periods are contiguous, non-overlapping, and exactly one is open at a time.

Low capacity is **declared by the user, never inferred by the app**. It is stored
as spans rather than a flag so a review can acknowledge the dip honestly.

## Build conventions

- Compose + Material 3, Hilt, Room, single `:app` module
- `SlimTopBar`, not `TopAppBar` — Material's is 64dp and applies its own status
  bar inset on top of the Scaffold's
- No dynamic colour: the three tier hues carry meaning and cannot be reassigned
  by the system wallpaper
- JDK 17, `JAVA_HOME` at the Android Studio JBR
