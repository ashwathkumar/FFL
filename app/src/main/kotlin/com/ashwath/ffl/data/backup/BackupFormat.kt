package com.ashwath.ffl.data.backup

import com.ashwath.ffl.data.db.BackupRows
import com.ashwath.ffl.data.model.Area
import com.ashwath.ffl.data.model.Assignment
import com.ashwath.ffl.data.model.LowCapacitySpan
import com.ashwath.ffl.data.model.Period
import com.ashwath.ffl.data.model.RepeatRule
import com.ashwath.ffl.data.model.Task
import com.ashwath.ffl.data.model.TaskList
import com.ashwath.ffl.data.model.TaskSeries
import com.ashwath.ffl.data.model.Tier
import com.ashwath.ffl.data.repository.DigestSettings
import org.json.JSONArray
import org.json.JSONObject

/** Everything a restore needs: the rows, and the handful of settings. */
data class Backup(
    val rows: BackupRows,
    val digest: DigestSettings,
    val exportedAtMs: Long = System.currentTimeMillis()
)

/** A file that is not an FFL backup, or is one this build cannot read. */
class BackupFormatException(message: String) : Exception(message)

/**
 * The backup file: plain JSON, one object, written by hand.
 *
 * ## Why not just copy the database
 *
 * A SQLite file is opaque, and Room keeps a write-ahead log beside it, so a
 * copy taken at the wrong moment is a copy of a half-written thing. JSON is
 * text you can open and read, which matters for the one file whose job is to
 * still work years from now on a phone nobody has thought about yet.
 *
 * ## The version is the format's, not the schema's
 *
 * [VERSION] is the shape of this file. The Room schema version moves whenever
 * a column is added; the file's does not, because an added column with a
 * sensible default is a file this reader still understands. Tying the two
 * together would make every migration a backup-breaking change for nothing.
 *
 * A file from a newer version is refused outright rather than read as far as
 * it goes — a partial restore that looks like a whole one is the worst answer
 * available.
 *
 * ## Values are stored as stored
 *
 * `dueEpochDay` goes out as 20803, not as "16 Dec 2026". Prettifying it would
 * mean parsing dates back on the way in, in whatever locale and timezone the
 * new phone happens to have, to recover a number that was never ambiguous.
 * This file is for the app to read. The export-for-humans question is a
 * different feature with a different answer.
 */
object BackupFormat {

    const val VERSION = 2

    private const val KEY_VERSION = "ffl"
    private const val KEY_EXPORTED_AT = "exportedAtMs"

    fun write(backup: Backup): String {
        val root = JSONObject()
        root.put(KEY_VERSION, VERSION)
        root.put(KEY_EXPORTED_AT, backup.exportedAtMs)
        root.put("settings", JSONObject().apply {
            put("digestEnabled", backup.digest.enabled)
            put("digestHour", backup.digest.hour)
            put("digestMinute", backup.digest.minute)
        })
        val rows = backup.rows
        root.put("areas", rows.areas.map(::areaJson).toArray())
        root.put("periods", rows.periods.map(::periodJson).toArray())
        root.put("assignments", rows.assignments.map(::assignmentJson).toArray())
        root.put("lowCapacitySpans", rows.lowCapacitySpans.map(::spanJson).toArray())
        root.put("taskSeries", rows.series.map(::seriesJson).toArray())
        root.put("taskLists", rows.lists.map(::listJson).toArray())
        root.put("tasks", rows.tasks.map(::taskJson).toArray())
        return root.toString(2)
    }

    fun read(text: String): Backup {
        val root = runCatching { JSONObject(text) }
            .getOrElse { throw BackupFormatException("That file is not an FFL backup.") }

        if (!root.has(KEY_VERSION)) {
            throw BackupFormatException("That file is not an FFL backup.")
        }
        val version = root.optInt(KEY_VERSION, -1)
        if (version > VERSION) {
            throw BackupFormatException(
                "That backup was written by a newer version of FFL than this one."
            )
        }
        if (version < 1) {
            throw BackupFormatException("That file is not an FFL backup.")
        }

        return runCatching {
            val settings = root.optJSONObject("settings")
            Backup(
                rows = BackupRows(
                    areas = root.rows("areas", ::readArea),
                    periods = root.rows("periods", ::readPeriod),
                    assignments = root.rows("assignments", ::readAssignment),
                    lowCapacitySpans = root.rows("lowCapacitySpans", ::readSpan),
                    series = root.rows("taskSeries", ::readSeries),
                    lists = root.rows("taskLists", ::readList),
                    tasks = root.rows("tasks", ::readTask)
                ),
                digest = DigestSettings(
                    enabled = settings?.optBoolean("digestEnabled", false) == true,
                    hour = settings?.optInt("digestHour", 7)?.coerceIn(0, 23) ?: 7,
                    minute = settings?.optInt("digestMinute", 30)?.coerceIn(0, 59) ?: 30
                ),
                exportedAtMs = root.optLong(KEY_EXPORTED_AT, 0L)
            )
        }.getOrElse { cause ->
            throw BackupFormatException(
                "That backup could not be read: " + (cause.message ?: "unexpected contents") + "."
            )
        }
    }

    // --- writing -----------------------------------------------------------

    private fun areaJson(area: Area) = JSONObject().apply {
        put("id", area.id)
        put("name", area.name)
        put("createdAtMs", area.createdAtMs)
        maybe("archivedAtMs", area.archivedAtMs)
    }

    private fun periodJson(period: Period) = JSONObject().apply {
        put("id", period.id)
        put("label", period.label)
        put("startEpochDay", period.startEpochDay)
        put("endEpochDay", period.endEpochDay)
        maybe("closedAtMs", period.closedAtMs)
        maybe("reviewNotes", period.reviewNotes)
    }

    private fun assignmentJson(assignment: Assignment) = JSONObject().apply {
        put("periodId", assignment.periodId)
        put("areaId", assignment.areaId)
        put("tier", assignment.tier.name)
        maybe("intention", assignment.intention)
        put("sortOrder", assignment.sortOrder)
    }

    private fun spanJson(span: LowCapacitySpan) = JSONObject().apply {
        put("id", span.id)
        put("startedAtMs", span.startedAtMs)
        maybe("endedAtMs", span.endedAtMs)
        maybe("note", span.note)
    }

    private fun seriesJson(series: TaskSeries) = JSONObject().apply {
        put("id", series.id)
        put("title", series.title)
        maybe("notes", series.notes)
        maybe("areaId", series.areaId)
        put("rule", series.rule.name)
        put("weekdays", series.weekdays)
        put("dayOfMonth", series.dayOfMonth)
        put("startEpochDay", series.startEpochDay)
        maybe("endEpochDay", series.endEpochDay)
        maybe("startMinuteOfDay", series.startMinuteOfDay)
        maybe("endMinuteOfDay", series.endMinuteOfDay)
        put("remindAtStart", series.remindAtStart)
        put("remindLeadMinutes", series.remindLeadMinutes)
        put("countsTowardDay", series.countsTowardDay)
        put("filledThroughEpochDay", series.filledThroughEpochDay)
        put("createdAtMs", series.createdAtMs)
    }

    private fun listJson(list: TaskList) = JSONObject().apply {
        put("id", list.id)
        put("name", list.name)
        put("sortOrder", list.sortOrder)
        maybe("colorArgb", list.colorArgb)
        put("createdAtMs", list.createdAtMs)
    }

    private fun taskJson(task: Task) = JSONObject().apply {
        put("id", task.id)
        put("title", task.title)
        maybe("notes", task.notes)
        maybe("areaId", task.areaId)
        maybe("dueEpochDay", task.dueEpochDay)
        maybe("remindAtMs", task.remindAtMs)
        maybe("completedAtMs", task.completedAtMs)
        put("createdAtMs", task.createdAtMs)
        put("sortOrder", task.sortOrder)
        maybe("seriesId", task.seriesId)
        maybe("startMinuteOfDay", task.startMinuteOfDay)
        maybe("endMinuteOfDay", task.endMinuteOfDay)
        put("countsTowardDay", task.countsTowardDay)
        maybe("listId", task.listId)
        put("anytime", task.anytime)
    }

    // --- reading -------------------------------------------------------------

    private fun readArea(json: JSONObject) = Area(
        id = json.getLong("id"),
        name = json.getString("name"),
        createdAtMs = json.optLong("createdAtMs", 0L),
        archivedAtMs = json.longOrNull("archivedAtMs")
    )

    private fun readPeriod(json: JSONObject) = Period(
        id = json.getLong("id"),
        label = json.getString("label"),
        startEpochDay = json.getLong("startEpochDay"),
        endEpochDay = json.getLong("endEpochDay"),
        closedAtMs = json.longOrNull("closedAtMs"),
        reviewNotes = json.stringOrNull("reviewNotes")
    )

    private fun readAssignment(json: JSONObject) = Assignment(
        periodId = json.getLong("periodId"),
        areaId = json.getLong("areaId"),
        tier = enumOr(json.getString("tier"), Tier.LATER) { Tier.valueOf(it) },
        intention = json.stringOrNull("intention"),
        sortOrder = json.optInt("sortOrder", 0)
    )

    private fun readSpan(json: JSONObject) = LowCapacitySpan(
        id = json.getLong("id"),
        startedAtMs = json.getLong("startedAtMs"),
        endedAtMs = json.longOrNull("endedAtMs"),
        note = json.stringOrNull("note")
    )

    private fun readSeries(json: JSONObject) = TaskSeries(
        id = json.getLong("id"),
        title = json.getString("title"),
        notes = json.stringOrNull("notes"),
        areaId = json.longOrNull("areaId"),
        rule = enumOr(json.getString("rule"), RepeatRule.DAILY) { RepeatRule.valueOf(it) },
        weekdays = json.optInt("weekdays", 0),
        dayOfMonth = json.optInt("dayOfMonth", 1),
        startEpochDay = json.getLong("startEpochDay"),
        endEpochDay = json.longOrNull("endEpochDay"),
        startMinuteOfDay = json.intOrNull("startMinuteOfDay"),
        endMinuteOfDay = json.intOrNull("endMinuteOfDay"),
        remindAtStart = json.optBoolean("remindAtStart", false),
        remindLeadMinutes = json.optInt("remindLeadMinutes", 0),
        countsTowardDay = json.optBoolean("countsTowardDay", true),
        filledThroughEpochDay = json.getLong("filledThroughEpochDay"),
        createdAtMs = json.optLong("createdAtMs", 0L)
    )

    private fun readList(json: JSONObject) = TaskList(
        id = json.getLong("id"),
        name = json.getString("name"),
        sortOrder = json.optInt("sortOrder", 0),
        colorArgb = json.intOrNull("colorArgb"),
        createdAtMs = json.optLong("createdAtMs", 0L)
    )

    private fun readTask(json: JSONObject) = Task(
        id = json.getLong("id"),
        title = json.getString("title"),
        notes = json.stringOrNull("notes"),
        areaId = json.longOrNull("areaId"),
        dueEpochDay = json.longOrNull("dueEpochDay"),
        remindAtMs = json.longOrNull("remindAtMs"),
        completedAtMs = json.longOrNull("completedAtMs"),
        createdAtMs = json.optLong("createdAtMs", 0L),
        sortOrder = json.optInt("sortOrder", 0),
        seriesId = json.longOrNull("seriesId"),
        startMinuteOfDay = json.intOrNull("startMinuteOfDay"),
        endMinuteOfDay = json.intOrNull("endMinuteOfDay"),
        countsTowardDay = json.optBoolean("countsTowardDay", true),
        listId = json.longOrNull("listId"),
        // A file written before lists existed has no key here, and every
        // undated task in it meant Anytime. That is exactly the default.
        anytime = json.optBoolean("anytime", true)
    )

    // --- plumbing ------------------------------------------------------------

    private fun List<JSONObject>.toArray(): JSONArray =
        JSONArray().also { array -> forEach(array::put) }

    private fun <T> JSONObject.rows(key: String, read: (JSONObject) -> T): List<T> {
        val array = optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).map { read(array.getJSONObject(it)) }
    }

    /** Writes the value, or nothing at all. An absent key reads back as null. */
    private fun JSONObject.maybe(key: String, value: Any?) {
        if (value != null) put(key, value)
    }

    private fun JSONObject.longOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) getLong(key) else null

    private fun JSONObject.intOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) getInt(key) else null

    private fun JSONObject.stringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null

    /**
     * A name this build does not know becomes the mildest option rather than
     * taking the whole restore down. An unknown tier is a parked area; an
     * unknown rule is a daily one. Both are visible and both are editable,
     * which is more use than an error message.
     */
    private fun <T> enumOr(name: String, fallback: T, parse: (String) -> T): T =
        runCatching { parse(name) }.getOrDefault(fallback)
}
