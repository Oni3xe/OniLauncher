package com.oni3xe.cybrlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Recents/overview: the home task must hold only the home activity. Settings and gestures get their
 * own task affinity, so they never stack on top of home (which broke overview and home gestures).
 */
class HomeTaskManifestTest {
    private val ns = "http://schemas.android.com/apk/res/android"
    private val activities: Map<String, Element> by lazy {
        val f = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml")).first { it.exists() }
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(f)
        val list = doc.getElementsByTagName("activity")
        (0 until list.length).map { list.item(it) as Element }.associateBy { it.getAttributeNS(ns, "name") }
    }

    @Test fun homeIsASingleTaskOutsideRecents() {
        val home = activities.getValue(".LauncherActivity")
        assertEquals("singleTask", home.getAttributeNS(ns, "launchMode"))
        assertEquals("true", home.getAttributeNS(ns, "stateNotNeeded"))
        assertEquals("true", home.getAttributeNS(ns, "excludeFromRecents"))
        assertEquals("", home.getAttributeNS(ns, "taskAffinity"))
        assertEquals("true", home.getAttributeNS(ns, "clearTaskOnLaunch"))
    }

    @Test fun settingsScreensLiveInTheirOwnTask() {
        for (name in listOf(".SettingsActivity", ".GesturesActivity")) {
            val a = activities.getValue(name)
            val affinity = a.getAttributeNS(ns, "taskAffinity")
            assertEquals(name, "com.oni3xe.cybrlauncher.settings", affinity)
            assertNotEquals(name, "singleTask", a.getAttributeNS(ns, "launchMode"))
        }
        assertEquals("true", activities.getValue(".SettingsActivity").getAttributeNS(ns, "autoRemoveFromRecents"))
    }
}
