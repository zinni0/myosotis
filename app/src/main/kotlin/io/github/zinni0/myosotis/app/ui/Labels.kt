package io.github.zinni0.myosotis.app.ui

import io.github.zinni0.myosotis.app.DraftError
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.SubtaskKind
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit

fun Priority.label(): Int =
    when (this) {
        Priority.MUST -> R.string.priority_must
        Priority.IMPORTANT -> R.string.priority_important
        Priority.NORMAL -> R.string.priority_normal
        Priority.LATER -> R.string.priority_later
        Priority.SOMEDAY -> R.string.priority_someday
    }

fun RepeatUnit.label(): Int =
    when (this) {
        RepeatUnit.DAYS -> R.string.unit_days
        RepeatUnit.WEEKS -> R.string.unit_weeks
        RepeatUnit.MONTHS -> R.string.unit_months
        RepeatUnit.YEARS -> R.string.unit_years
    }

fun RepeatBasis.label(): Int =
    when (this) {
        RepeatBasis.SCHEDULED -> R.string.basis_scheduled
        RepeatBasis.COMPLETION -> R.string.basis_completion
    }

fun DraftError.label(): Int =
    when (this) {
        DraftError.TITLE_MISSING -> R.string.error_title_missing
        DraftError.DEADLINE_BEFORE_REMIND_FROM -> R.string.error_deadline_before_remind_from
        DraftError.INTERVAL_INVALID -> R.string.error_interval_invalid
        DraftError.DAYS_MISSING -> R.string.error_days_missing
        DraftError.SUBTASK_INTERVAL_INVALID -> R.string.error_interval_invalid
    }

fun SubtaskKind.label(): Int =
    when (this) {
        SubtaskKind.WITH_TASK -> R.string.kind_with_task
        SubtaskKind.OWN_RHYTHM -> R.string.kind_own_rhythm
        SubtaskKind.ONCE -> R.string.kind_once
    }
