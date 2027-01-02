package io.github.zinni0.myosotis.app

/** Dauer des Auf- und Zuklappens. Ohne Systemanimationen überspringt Compose sie selbst. */
const val FOLD_MILLIS = 200

/** Drehung des Pfeils, der zugeklappt nach rechts und offen nach unten zeigt. */
fun chevronDegrees(open: Boolean): Float = if (open) 90f else 0f
