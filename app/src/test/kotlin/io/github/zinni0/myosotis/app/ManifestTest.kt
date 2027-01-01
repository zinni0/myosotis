package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ManifestTest {
    @Test
    fun `tapping a notification reuses the open screen`() {
        // Tests laufen im Modulverzeichnis.
        val manifest = File("src/main/AndroidManifest.xml")
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifest)
        val activity = document.getElementsByTagName("activity").item(0) as Element

        assertEquals("singleTop", activity.getAttribute("android:launchMode"))
    }
}
