package io.github.zinni0.myosotis.app.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import io.github.zinni0.myosotis.app.R

/** Manrope (OFL, Lizenz unter assets/licenses) als eine Datei mit variabler Stärke. */
@OptIn(ExperimentalTextApi::class)
private val MANROPE =
    FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)
            .map {
                Font(
                    R.font.manrope,
                    it,
                    variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)),
                )
            },
    )

/** Die Schriftgrößen von Material, überall in Manrope. */
val TYPOGRAPHY =
    with(Typography()) {
        Typography(
            displayLarge = displayLarge.copy(fontFamily = MANROPE),
            displayMedium = displayMedium.copy(fontFamily = MANROPE),
            displaySmall = displaySmall.copy(fontFamily = MANROPE),
            headlineLarge = headlineLarge.copy(fontFamily = MANROPE),
            headlineMedium = headlineMedium.copy(fontFamily = MANROPE),
            headlineSmall = headlineSmall.copy(fontFamily = MANROPE),
            titleLarge = titleLarge.copy(fontFamily = MANROPE),
            titleMedium = titleMedium.copy(fontFamily = MANROPE),
            titleSmall = titleSmall.copy(fontFamily = MANROPE),
            bodyLarge = bodyLarge.copy(fontFamily = MANROPE),
            bodyMedium = bodyMedium.copy(fontFamily = MANROPE),
            bodySmall = bodySmall.copy(fontFamily = MANROPE),
            labelLarge = labelLarge.copy(fontFamily = MANROPE),
            labelMedium = labelMedium.copy(fontFamily = MANROPE),
            labelSmall = labelSmall.copy(fontFamily = MANROPE),
        )
    }
