package com.zukydeveloper.kerbshield.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.w3c.dom.Element

class LocalizationTest {

    private val english = strings("values")
    private val spanish = strings("values-es")

    private fun strings(folder: String): Map<String, String> {
        val relative = "src/main/res/$folder/strings.xml"
        val file = listOf(File(relative), File("app/$relative"), File("../app/$relative"))
            .firstOrNull { it.exists() }
            ?: error("strings.xml not found for $folder")
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        return buildMap {
            for (index in 0 until nodes.length) {
                val element = nodes.item(index) as Element
                put(element.getAttribute("name"), element.textContent)
            }
        }
    }

    @Test
    fun `both locales define the same keys`() {
        assertEquals(english.keys, spanish.keys)
    }

    @Test
    fun `all protected keys are present`() {
        val required = setOf(
            "active_session_cancel_button",
            "active_session_notifications_hint",
            "active_session_notifications_label",
            "active_session_notifications_off",
            "active_session_notifications_on",
            "active_session_started_label",
            "active_session_subtitle",
            "active_session_title",
            "alert_message",
            "alert_message_no_restrictions",
            "alert_title_no_restrictions",
            "alert_title_notifications_off",
            "button_clear_rule",
            "button_dismiss",
            "button_done",
            "button_enable",
            "button_ok",
            "button_resume",
            "button_check_rules",
            "button_open_settings",
            "button_start",
            "status_can_park",
            "status_check_signs",
            "status_do_not_park",
            "home_title",
            "permission_message",
            "permission_message_enabled",
            "permission_title",
            "permission_title_enabled",
            "notification_body_expired",
            "notification_body_expiring",
            "notification_title_expired",
            "notification_title_expiring",
            "rule_setup_error_no_days",
            "rule_setup_error_same_time",
            "rule_setup_from",
            "rule_setup_review_button",
            "rule_setup_section_days",
            "rule_setup_section_times",
            "rule_setup_title",
            "rule_setup_to",
            "weekday_friday",
            "weekday_monday",
            "weekday_saturday",
            "weekday_sunday",
            "weekday_thursday",
            "weekday_tuesday",
            "weekday_wednesday",
        )
        assertTrue(english.keys.containsAll(required), "English is missing keys")
        assertTrue(spanish.keys.containsAll(required), "Spanish is missing keys")
    }

    @Test
    fun `copy has no stray whitespace or empty values`() {
        for (catalog in listOf(english, spanish)) {
            for ((key, value) in catalog) {
                assertEquals(value.trim(), value, "$key has leading/trailing whitespace")
                assertTrue(value.isNotEmpty(), "$key is empty")
                assertFalse(value.contains("\n"), "$key contains a newline")
                assertFalse(value.contains("  "), "$key contains double spaces")
            }
        }
    }

    @Test
    fun `protected Spanish strings match the iOS catalog`() {
        assertEquals("Sesión activa", spanish["active_session_title"])
        assertEquals("No has introducido restricciones", spanish["alert_title_no_restrictions"])
        assertEquals("Mueve tu vehículo", spanish["notification_body_expired"])
        assertEquals("Las notificaciones están desactivadas", spanish["alert_title_notifications_off"])
        assertEquals("Comprueba las señales", spanish["status_check_signs"])
        assertEquals("¿Puedo estacionar aquí?", spanish["home_title"])
    }

    @Test
    fun `English strings keep the typographic apostrophes`() {
        assertEquals(
            "There isn’t a future restriction start time to count down to. " +
                "Check your rule times and selected days.",
            english["alert_message_no_restrictions"],
        )
        assertEquals(
            "You’ll get a reminder before the restriction starts.",
            english["permission_message_enabled"],
        )
    }

    @Test
    fun `notification titles remain distinct per locale`() {
        for (catalog in listOf(english, spanish)) {
            assertNotEquals(
                catalog["notification_title_expiring"],
                catalog["notification_title_expired"],
            )
        }
    }

    @Test
    fun `weekday names are distinct`() {
        val weekdays = listOf(
            "weekday_sunday",
            "weekday_monday",
            "weekday_tuesday",
            "weekday_wednesday",
            "weekday_thursday",
            "weekday_friday",
            "weekday_saturday",
        )
        for (catalog in listOf(english, spanish)) {
            val values = weekdays.map { catalog[it] }
            assertEquals(values.size, values.toSet().size, "weekday names collide")
        }
    }
}
