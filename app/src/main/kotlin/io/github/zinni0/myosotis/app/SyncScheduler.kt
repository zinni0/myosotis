package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.SyncFailure

private const val RETRIES = 3

/** Was von selbst vorbeigehen kann. */
private val PASSING = setOf(SyncFailure.OFFLINE, SyncFailure.SERVER, SyncFailure.CONFLICT)

/** Ob ein Abgleich im Hintergrund bald wiederholt wird, [attempt] zählt ab 0. */
fun shouldRetry(
    failure: SyncFailure?,
    attempt: Int,
): Boolean = failure in PASSING && attempt < RETRIES

/** Abgleiche im Hintergrund, sie warten auf das Netz. */
interface SyncScheduler {
    /** Kurz nach jetzt, mehrere Aufrufe kurz hintereinander ergeben einen Abgleich. */
    fun soon()

    /** Regelmäßig, auch ohne die App zu öffnen. */
    fun hourly()
}
