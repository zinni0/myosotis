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

    @Test
    fun `the credentials are neither backed up nor transferred`() {
        val application = element(MANIFEST, "application")
        assertEquals("false", application.getAttribute("android:allowBackup"))
        assertEquals("@xml/data_extraction_rules", application.getAttribute("android:dataExtractionRules"))

        listOf("cloud-backup", "device-transfer").forEach {
            val excluded = element("src/main/res/xml/data_extraction_rules.xml", it).getElementsByTagName("exclude")
            val rule = excluded.item(0) as Element
            assertEquals("sharedpref", rule.getAttribute("domain"), it)
            assertEquals("$CREDENTIALS_PREFERENCES.xml", rule.getAttribute("path"), it)
        }
    }

    private fun activity() = element(MANIFEST, "activity")

    private fun element(
        path: String,
        tag: String,
    ): Element {
        // Tests laufen im Modulverzeichnis.
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
        return document.getElementsByTagName(tag).item(0) as Element
    }
}

private const val MANIFEST = "src/main/AndroidManifest.xml"
