package io.github.wskeei.swipegap.util

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeA11yServiceTogglePolicyTest {
    @Test
    fun turningTheSwitchOffAlwaysExplainsSystemSettings() {
        assertEquals(
            HomeA11yServiceTogglePolicy.Action.EXPLAIN_SYSTEM_SETTINGS,
            HomeA11yServiceTogglePolicy.action(
                requestedEnabled = false,
                writeSecureSettings = false,
            ),
        )
        assertEquals(
            HomeA11yServiceTogglePolicy.Action.EXPLAIN_SYSTEM_SETTINGS,
            HomeA11yServiceTogglePolicy.action(
                requestedEnabled = false,
                writeSecureSettings = true,
            ),
        )
    }

    @Test
    fun turningOnWithoutSecureSettingsPermissionOpensAuthorization() {
        assertEquals(
            HomeA11yServiceTogglePolicy.Action.OPEN_AUTHORIZATION,
            HomeA11yServiceTogglePolicy.action(
                requestedEnabled = true,
                writeSecureSettings = false,
            ),
        )
    }

    @Test
    fun turningOnWithSecureSettingsPermissionIssuesStartOrRepair() {
        assertEquals(
            HomeA11yServiceTogglePolicy.Action.START_OR_REPAIR,
            HomeA11yServiceTogglePolicy.action(
                requestedEnabled = true,
                writeSecureSettings = true,
            ),
        )
    }

    @Test
    fun offDialogOnlyAcknowledgesTheExplanation() {
        val page = File("src/main/kotlin/io/github/wskeei/swipegap/ui/home/ControlPage.kt").readText()
        val dialog = page.substringAfter("if (showA11yDisableInfoDialog) {", "")
            .substringBefore("@Composable")
        val oneDismissOnlyButton = Regex(
            """TextButton\(onClick = \{ showA11yDisableInfoDialog = false \}\) \{\s*""" +
                """Text\(homeResources.getString\(R.string.i18n_home_got_it\)\)\s*}""",
        )

        assertTrue("Confirmation only dismisses the dialog", oneDismissOnlyButton.containsMatchIn(dialog))
        assertEquals("One action button is shown", 1, Regex("""\bTextButton\(""").findAll(dialog).count())
        assertFalse("No shortcut to Android settings", dialog.contains("openA11ySettings"))
        assertFalse("No secondary action", dialog.contains("dismissButton"))
        assertFalse("No hardcoded settings button", dialog.contains("前往设置"))

        fun acknowledgment(qualifier: String): String =
            File("src/main/res/values$qualifier/strings_i18n_home.xml").readText()
                .substringAfter("<string name=\"i18n_home_got_it\">", "")
                .substringBefore("</string>")
                .trim()
                .removeSurrounding("\"")

        assertEquals("Got it", acknowledgment(""))
        assertEquals("知道了", acknowledgment("-zh"))
    }
}
