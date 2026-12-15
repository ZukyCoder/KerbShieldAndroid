package com.zukydeveloper.kerbshield.data

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.w3c.dom.Element

class PreferenceKeysTest {

    @Test
    fun `session persistence keys keep the iOS names and stay distinct`() {
        val names = listOf(
            PreferenceKeys.parkingSession.name,
            PreferenceKeys.didAskNotificationPermission.name,
            PreferenceKeys.didShowDeniedNotificationAlert.name,
            PreferenceKeys.didDismissNotificationPermissionPrompt.name,
        )

        assertEquals(
            listOf(
                "parkingSession",
                "didAskNotificationPermission",
                "didShowDeniedNotificationAlert",
                "didDismissNotificationPermissionPrompt",
            ),
            names,
        )
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `alarm ledger lives in its own store so it can be excluded from backup`() {
        val sessionKeys = setOf(
            PreferenceKeys.parkingSession.name,
            PreferenceKeys.didAskNotificationPermission.name,
            PreferenceKeys.didShowDeniedNotificationAlert.name,
            PreferenceKeys.didDismissNotificationPermissionPrompt.name,
        )

        assertEquals("scheduledAlarms", AlarmPreferenceKeys.scheduledAlarms.name)
        assertFalse("scheduledAlarms" in sessionKeys, "the ledger must not share the session file")
    }

    @Test
    fun `legacy purge targets the same key older versions wrote`() {
        // Older releases stored the ledger under "scheduledAlarms" in the session store. The
        // purge must look for exactly that name, or upgraded installs keep carrying it in backup.
        assertEquals("scheduledAlarms", LegacyPreferenceKeys.scheduledAlarms.name)
        assertEquals(
            AlarmPreferenceKeys.scheduledAlarms.name,
            LegacyPreferenceKeys.scheduledAlarms.name,
        )
    }

    @Test
    fun `prompt flags default to false`() {
        val flags = PromptFlags()
        assertFalse(flags.didAsk)
        assertFalse(flags.didShowDeniedAlert)
        assertFalse(flags.didDismissPrompt)
    }

    @Test
    fun `alarm ledger file is excluded from cloud backup and device transfer`() {
        val expected = "datastore/scheduled_alarms.preferences_pb"
        val extraction = xml("src/main/res/xml/data_extraction_rules.xml")

        val cloudExcludes = extraction.getElementsByTagName("cloud-backup")
            .let { nodes -> (0 until nodes.length).flatMap { excludesIn(nodes.item(it) as Element) } }
        val transferExcludes = extraction.getElementsByTagName("device-transfer")
            .let { nodes -> (0 until nodes.length).flatMap { excludesIn(nodes.item(it) as Element) } }

        assertTrue(expected in cloudExcludes, "cloud-backup must exclude the ledger: $cloudExcludes")
        assertTrue(expected in transferExcludes, "device-transfer must exclude the ledger: $transferExcludes")

        // API < 31 backup path, used when dataExtractionRules is ignored.
        // `full-backup-content` is the document element, and getElementsByTagName only
        // searches descendants, so query it directly.
        val legacy = xml("src/main/res/xml/backup_rules.xml")
        val legacyExcludes = excludesIn(legacy)
        assertTrue(expected in legacyExcludes, "full-backup-content must exclude the ledger: $legacyExcludes")
    }

    private fun excludesIn(parent: Element): List<String> =
        parent.getElementsByTagName("exclude").let { nodes ->
            (0 until nodes.length).map { (nodes.item(it) as Element).getAttribute("path") }
        }

    private fun xml(relative: String): Element {
        val file = listOf(File(relative), File("app/$relative"), File("../app/$relative"))
            .firstOrNull { it.exists() }
            ?: error("resource not found: $relative")
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
    }
}
