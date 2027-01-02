package io.github.zinni0.myosotis.app

/** Abgleiche im Hintergrund, sie warten auf das Netz. */
interface SyncScheduler {
    /** Kurz nach jetzt, mehrere Aufrufe kurz hintereinander ergeben einen Abgleich. */
    fun soon()

    /** Regelmäßig, auch ohne die App zu öffnen. */
    fun hourly()
}
