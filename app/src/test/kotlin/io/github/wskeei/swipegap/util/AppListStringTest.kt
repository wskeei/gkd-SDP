package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.ExcludeData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppListStringTest {
    @Test
    fun localListsRoundTripAndroidAndRegularPackageNames() {
        val ids = setOf("com.tencent.mm", "android", "example.App_2")
        val encoded = AppListString.encode(ids)
        assertEquals("android\ncom.tencent.mm\nexample.App_2", encoded)
        assertEquals(ids, AppListString.decode(encoded))
    }

    @Test
    fun editorLinesHandleWindowsNewlinesCommentsAndDuplicates() {
        val text = "android\r\n# Android System\r\n\r\nexample.app\n# Example\nandroid\n"
        assertEquals(setOf("android", "example.app"), AppListString.decode(text))
    }

    @Test
    fun onlyThePlatformPackageCanOmitTheDotAndTabsAreNotSeparators() {
        val invalid = listOf(
            "Android", "other", "android.", " android", "android ", "android\t",
            "my\t.app", "a.b\tc.d", "android\tfoo.bar", "1app.pkg", "a..b",
            "a.2b", "name-with-hyphen.app", "# comment", "example.app/Activity",
        )
        assertTrue(AppListString.decode(invalid.joinToString("\n")).isEmpty())
    }

    @Test
    fun localExceptionDoesNotChangeRuleExclusionSyntax() {
        assertFalse("android".isValidAppId())
        val parsed = ExcludeData.parse("!android\nandroid/SomePage\nexample.app")
        assertEquals(mapOf("example.app" to true), parsed.appIds)
        assertTrue(parsed.activityIds.isEmpty())
    }
}
