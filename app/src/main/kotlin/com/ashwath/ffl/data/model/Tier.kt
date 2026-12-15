package com.ashwath.ffl.data.model

/**
 * How much attention an area is getting this period.
 *
 * This is one axis, not three buckets: an area moves along it as life changes.
 * Nothing here encodes success or failure — LATER is a decision, not a lapse.
 */
enum class Tier {
    /** Actively pushing on it. */
    FOCUS,

    /** Keeping the baseline. Not growing it, not letting it slide. */
    FLOOR,

    /** Consciously parked for now. */
    LATER;

    val label: String
        get() = when (this) {
            FOCUS -> "Focus"
            FLOOR -> "Floor"
            LATER -> "Later"
        }

    val blurb: String
        get() = when (this) {
            FOCUS -> "What you are pushing on"
            FLOOR -> "What you are keeping steady"
            LATER -> "Parked on purpose"
        }
}
