package io.github.zinni0.myosotis.app.ui

/** Farben nach dem Vergissmeinnicht als ARGB. Dynamische Systemfarben werden bewusst nicht benutzt. */
data class Palette(
    val background: Long,
    val card: Long,
    val line: Long,
    val text: Long,
    val secondaryText: Long,
    val accent: Long,
    val onAccent: Long,
    /** Schrift für Überfälliges, nie das einzige Zeichen dafür: das Wort steht über dem Abschnitt. */
    val overdue: Long,
    val error: Long,
)

val LIGHT_PALETTE =
    Palette(
        background = 0xFFEAF1FC,
        card = 0xFFFFFFFF,
        line = 0xFFCBDBF4,
        text = 0xFF17233B,
        secondaryText = 0xFF4D5B76,
        accent = 0xFF3259B8,
        onAccent = 0xFFFFFFFF,
        overdue = 0xFF8A5300,
        error = 0xFFB3261E,
    )

val DARK_PALETTE =
    Palette(
        background = 0xFF0F1626,
        card = 0xFF1A2338,
        line = 0xFF324266,
        text = 0xFFE4ECFB,
        secondaryText = 0xFFAEBCD8,
        accent = 0xFF9DB8F5,
        onAccent = 0xFF0F1626,
        overdue = 0xFFF0C067,
        error = 0xFFF2B8B5,
    )

/** Nur Zierde, für Schrift zu hell. */
const val DECO_YELLOW = 0xFFF2C230
