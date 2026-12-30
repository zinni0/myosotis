package io.github.zinni0.myosotis.core

object AppInfo {
    const val NAME = "Myosotis"

    fun title(version: String): String = "$NAME $version"
}
