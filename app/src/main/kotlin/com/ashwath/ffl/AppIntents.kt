package com.ashwath.ffl

import android.content.Context
import android.content.Intent

/**
 * Ways in, for surfaces outside the app.
 *
 * [NEW_TASK_ACTION] exists because PendingIntents are told apart by
 * Intent.filterEquals, which ignores extras — without a distinct action the
 * widget's plus would be folded into the same pending intent as tapping the
 * widget itself, and the editor would never open.
 */
object AppIntents {
    const val EXTRA_NEW_TASK = "com.ashwath.ffl.extra.NEW_TASK"
    private const val NEW_TASK_ACTION = "com.ashwath.ffl.action.NEW_TASK"

    fun open(context: Context): Intent =
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun newTask(context: Context): Intent =
        open(context)
            .setAction(NEW_TASK_ACTION)
            .putExtra(EXTRA_NEW_TASK, true)
}
