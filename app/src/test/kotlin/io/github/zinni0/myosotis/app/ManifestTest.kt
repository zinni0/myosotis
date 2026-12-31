package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ManifestTest {
    @Test
    fun `the window shrinks for the keyboard`() {
        assertEquals("adjustResize", activity().getAttribute("android:windowSoftInputMode"))
    }

    @Test
    fun `tapping a notification reuses the open screen`() {
        assertEquals("singleTop", activity().getAttribute("android:launchMode"))
    }

    private fun activity(): Element {
        // Tests laufen im Modulverzeichnis.
        val manifest = File("src/main/AndroidManifest.xml")
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifest)
        return document.getElementsByTagName("activity").item(0) as Element
    }
}
