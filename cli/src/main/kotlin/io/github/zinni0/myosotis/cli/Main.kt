package io.github.zinni0.myosotis.cli

import io.github.zinni0.myosotis.core.AppInfo

fun main() {
    println(usage())
}

internal fun usage(): String = "${AppInfo.NAME}: noch keine Befehle."
