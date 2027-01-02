package io.github.zinni0.myosotis.app

/** Was die Kachel oben über den Tag sagt. */
sealed interface DaySummary {
    /** Heute war und ist nichts dran. */
    data object Nothing : DaySummary

    data object AllDone : DaySummary

    /** [overdue] zählt in [open] mit. */
    data class Open(
        val open: Int,
        val overdue: Int,
    ) : DaySummary
}

val TodayList.summary: DaySummary
    get() =
        when {
            total == 0 -> DaySummary.Nothing
            nothingLeft -> DaySummary.AllDone
            else -> DaySummary.Open(total - doneToday, overdue.size)
        }
