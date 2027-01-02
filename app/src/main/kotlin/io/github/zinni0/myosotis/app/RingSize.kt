package io.github.zinni0.myosotis.app

private const val SMALLEST_RING = 68f

/** Ringbreite 8 dp auf beiden Seiten und etwas Luft. */
private const val AROUND_TEXT = 28f

/** Durchmesser des Fortschrittsrings in dp, groß genug für eine Zahl der Breite [textWidth]. */
fun ringSize(textWidth: Float): Float = maxOf(SMALLEST_RING, textWidth + AROUND_TEXT)
