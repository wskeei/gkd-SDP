package io.github.wskeei.swipegap.ui.home

import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class HomeOverviewContractTest {

    @Test
    fun briefingReadyEmptyHintFollowsCountsAndErrorNeverFabricatesZero() {
        val empty = HomeTodayBriefingUiState.Ready(
            requestCount = 0,
            cancelledCount = 0,
            shownBlockCount = 0,
        )
        assertTrue(empty.showEmptyHint)

        val populated = HomeTodayBriefingUiState.Ready(
            requestCount = 2,
            cancelledCount = 1,
            shownBlockCount = 3,
        )
        assertEquals(2, populated.requestCount)
        assertEquals(1, populated.cancelledCount)
        assertEquals(3, populated.shownBlockCount)
        assertFalse(populated.showEmptyHint)

        assertFalse(HomeTodayBriefingUiState.Ready(1, 0, 0).showEmptyHint)
        assertFalse(HomeTodayBriefingUiState.Ready(0, 1, 0).showEmptyHint)
        assertFalse(HomeTodayBriefingUiState.Ready(0, 0, 1).showEmptyHint)

        val nonReadyStates: List<HomeTodayBriefingUiState> = listOf(
            HomeTodayBriefingUiState.Hidden,
            HomeTodayBriefingUiState.Loading,
            HomeTodayBriefingUiState.Error,
        )
        assertEquals(3, nonReadyStates.toSet().size)
        assertTrue(nonReadyStates.none { it is HomeTodayBriefingUiState.Ready })
    }

    @Test
    fun overviewActionsRemainIndependentlyActionableAcrossStates() {
        val switchingState = HomeOverviewUiState(
            statusTone = HomeOverviewStatusTone.Switching,
            statusBadge = "Switching",
            statusTitle = "Switching operating mode",
            statusDescription = "Waiting for status.",
            primaryAction = HomeOverviewPrimaryAction(
                label = "Switching…",
                enabled = false,
                disabledStateDescription = "Unavailable while switching",
            ),
        )
        assertEquals(HomeTodayBriefingUiState.Hidden, switchingState.todayBriefing)
        assertFalse(switchingState.primaryAction.enabled)
        assertEquals("Unavailable while switching", switchingState.primaryAction.disabledStateDescription)

        val errorBriefingState = HomeOverviewUiState(
            statusTone = HomeOverviewStatusTone.Ready,
            statusBadge = "Ready",
            statusTitle = "Runtime conditions ready",
            statusDescription = "Ready.",
            primaryAction = HomeOverviewPrimaryAction(label = "Open focus mode", enabled = true),
            todayBriefing = HomeTodayBriefingUiState.Error,
        )
        assertTrue(errorBriefingState.primaryAction.enabled)
        assertEquals(HomeTodayBriefingUiState.Error, errorBriefingState.todayBriefing)

        val invoked = mutableListOf<String>()
        val actions = HomeOverviewActions(
            onOpenRuntimeDetails = { invoked += "runtime_details" },
            onPrimaryActionClick = { invoked += "primary" },
            onSecondaryActionClick = { id -> invoked += "secondary:$id" },
            onOpenTodayAnalytics = { invoked += "today_analytics" },
            onRetryTodayBriefing = { invoked += "retry_briefing" },
        )
        actions.onOpenRuntimeDetails()
        actions.onPrimaryActionClick()
        actions.onSecondaryActionClick("manage_rules")
        actions.onOpenTodayAnalytics()
        actions.onRetryTodayBriefing()

        assertEquals(
            listOf(
                "runtime_details",
                "primary",
                "secondary:manage_rules",
                "today_analytics",
                "retry_briefing",
            ),
            invoked,
        )
        assertEquals(
            listOf(
                HomeOverviewStatusTone.Checking,
                HomeOverviewStatusTone.Switching,
                HomeOverviewStatusTone.ActionRequired,
                HomeOverviewStatusTone.Attention,
                HomeOverviewStatusTone.Ready,
            ),
            HomeOverviewStatusTone.entries,
        )
    }

    @Test
    fun briefingAndOverviewComponentsPreserveReadingOrderSemanticsAndTouchTargets() {
        val source = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewComponents.kt")

        val contentStart = source.indexOf("fun HomeOverviewContent(")
        val heroStart = source.indexOf("fun HomeStatusHeroCard(")
        assertTrue(contentStart in 0 until heroStart)
        val contentBody = source.substring(contentStart, heroStart)

        val titleIdx = contentBody.indexOf("LiquidGlassLargeTitle(")
        val heroIdx = contentBody.indexOf("HomeStatusHeroCard(")
        val secondaryIdx = contentBody.indexOf("HomeSecondaryActionsCard(")
        val briefingIdx = contentBody.indexOf("HomeTodayBriefingCard(")
        assertTrue(titleIdx >= 0)
        assertTrue(titleIdx < heroIdx)
        assertTrue(heroIdx < secondaryIdx)
        assertTrue(secondaryIdx < briefingIdx)

        assertTrue(source.contains("minWidth = 48.dp, minHeight = 48.dp"))
        assertTrue(source.contains("heightIn(min = 48.dp)"))
        assertTrue(source.contains("heightIn(min = 52.dp)"))
        assertTrue(source.contains("heading()"))
        assertTrue(source.contains("stateDescription = primaryAction.disabledStateDescription"))
        assertFalse("Home overview should not set liveRegion", source.contains("liveRegion"))

        val briefingStart = source.indexOf("fun HomeTodayBriefingCard(")
        assertTrue(briefingStart >= 0)
        val briefingBody = source.substring(briefingStart)
        val loadingIdx = briefingBody.indexOf("HomeTodayBriefingUiState.Loading ->")
        val readyIdx = briefingBody.indexOf("is HomeTodayBriefingUiState.Ready ->")
        val errorIdx = briefingBody.indexOf("HomeTodayBriefingUiState.Error ->")
        assertTrue(loadingIdx in 0 until readyIdx)
        assertTrue(readyIdx < errorIdx)

        val loadingBranch = briefingBody.substring(loadingIdx, readyIdx)
        assertTrue(loadingBranch.contains("reduceMotion"))
        assertTrue(loadingBranch.contains("R.string.home_overview_briefing_loading"))
        assertFalse(loadingBranch.contains("R.string.home_overview_briefing_counts"))
        assertFalse(loadingBranch.contains("onOpenTodayAnalytics"))

        val readyBranch = briefingBody.substring(readyIdx, errorIdx)
        assertTrue(readyBranch.contains("onClick = onOpenTodayAnalytics"))
        assertTrue(readyBranch.contains("R.string.home_overview_briefing_open_today_analytics"))
        assertTrue(readyBranch.contains("R.string.home_overview_briefing_counts"))
        assertTrue(readyBranch.contains("R.string.home_overview_briefing_a11y_summary"))
        assertTrue(readyBranch.contains("contentDescription = a11ySummary"))
        assertTrue(readyBranch.contains("briefing.showEmptyHint"))
        assertTrue(readyBranch.contains("R.string.home_overview_briefing_empty_hint"))

        val errorBranch = briefingBody.substring(errorIdx)
        assertTrue(errorBranch.contains("R.string.home_overview_briefing_error_title"))
        assertTrue(errorBranch.contains("R.string.home_overview_briefing_error_body"))
        assertTrue(errorBranch.contains("onClick = onRetry"))
        assertTrue(errorBranch.contains("R.string.home_overview_briefing_retry"))
        assertTrue(errorBranch.contains("R.string.home_overview_briefing_retry_label"))
        assertTrue(errorBranch.contains("heightIn(min = 48.dp)"))
        assertFalse(errorBranch.contains("R.string.home_overview_briefing_counts"))
        assertFalse(errorBranch.contains("onOpenTodayAnalytics"))
    }

    @Test
    fun bilingualHomeOverviewStringsKeepMatchingKeysAndFormatArguments() {
        val enStrings = parseStringResources(resolveAppFile("src/main/res/values/strings_home_overview.xml"))
        val zhStrings = parseStringResources(resolveAppFile("src/main/res/values-zh/strings_home_overview.xml"))

        assertTrue(enStrings.isNotEmpty())
        assertEquals(enStrings.keys, zhStrings.keys)

        enStrings.forEach { (key, enValue) ->
            val zhValue = zhStrings.getValue(key)
            assertTrue("Blank English string for $key", enValue.isNotBlank())
            assertTrue("Blank Chinese string for $key", zhValue.isNotBlank())
            assertEquals(
                "Format specifiers mismatch for $key",
                extractFormatSpecifiers(enValue).sorted(),
                extractFormatSpecifiers(zhValue).sorted(),
            )
        }

        val expectedBriefingArgs = listOf("%1\$d", "%2\$d", "%3\$d")
        listOf("home_overview_briefing_counts", "home_overview_briefing_a11y_summary").forEach { key ->
            listOf(enStrings.getValue(key), zhStrings.getValue(key)).forEach { template ->
                assertEquals(expectedBriefingArgs, extractFormatSpecifiers(template))
                val formatted = String.format(Locale.US, template, 2, 1, 3)
                val idx2 = formatted.indexOf("2")
                val idx1 = formatted.indexOf("1")
                val idx3 = formatted.indexOf("3")
                assertTrue("Formatted '$key' missing expected counts: $formatted", idx2 >= 0 && idx1 > idx2 && idx3 > idx1)
            }
        }

        listOf("home_overview_briefing_error_title", "home_overview_briefing_error_body").forEach { key ->
            assertTrue(extractFormatSpecifiers(enStrings.getValue(key)).isEmpty())
            assertTrue(extractFormatSpecifiers(zhStrings.getValue(key)).isEmpty())
        }

        val referencedKeys = listOf(
            readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewComponents.kt"),
            readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewPreview.kt"),
        ).flatMap { content ->
            HOME_OVERVIEW_STRING_REF_REGEX.findAll(content).map { it.groupValues[1] }.toList()
        }.toSet()

        assertTrue(referencedKeys.isNotEmpty())
        referencedKeys.forEach { key ->
            assertTrue("Missing English key $key", key in enStrings)
            assertTrue("Missing Chinese key $key", key in zhStrings)
        }
    }

    @Test
    fun sixOverviewPreviewsCoverAllSyntheticScenariosAtTargetViewport() {
        val source = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewPreview.kt")

        assertTrue(source.contains("actions = HomeOverviewActions()"))
        assertEquals(6, Regex("""@Preview\(""").findAll(source).count())

        val matches = PREVIEW_DECLARATION_REGEX.findAll(source).toList()
        assertEquals(6, matches.size)

        val expectedFixtures = listOf(
            "needsAuthorization",
            "dailyUse",
            "focusMissingOverlay",
            "modeSwitching",
            "emptyTodayData",
            "statsQueryFailed",
        )
        assertEquals(expectedFixtures, matches.map { it.groupValues[3] })

        matches.forEach { match ->
            val annotationArgs = match.groupValues[1]
            val previewName = match.groupValues[2]
            assertTrue("$previewName should target widthDp = 360", annotationArgs.contains("widthDp = 360"))
            assertTrue("$previewName should target heightDp = 800", annotationArgs.contains("heightDp = 800"))
        }

        val needsAuth = extractFixtureBody(source, "needsAuthorization")
        assertTrue(needsAuth.contains("HomeOverviewStatusTone.ActionRequired"))
        assertTrue(needsAuth.contains("HomeTodayBriefingUiState.Hidden"))

        val dailyUse = extractFixtureBody(source, "dailyUse")
        assertTrue(dailyUse.contains("HomeOverviewStatusTone.Ready"))
        assertTrue(dailyUse.contains("requestCount = 2"))
        assertTrue(dailyUse.contains("cancelledCount = 1"))
        assertTrue(dailyUse.contains("shownBlockCount = 3"))

        val missingOverlay = extractFixtureBody(source, "focusMissingOverlay")
        assertTrue(missingOverlay.contains("HomeOverviewStatusTone.Attention"))
        assertTrue(missingOverlay.contains("PREVIEW_ACTION_VIEW_FOCUS"))
        assertTrue(missingOverlay.contains("PREVIEW_ACTION_OTHER_ISSUES"))
        assertTrue(missingOverlay.contains("requestCount = 2"))
        assertTrue(missingOverlay.contains("cancelledCount = 1"))
        assertTrue(missingOverlay.contains("shownBlockCount = 3"))

        val switching = extractFixtureBody(source, "modeSwitching")
        assertTrue(switching.contains("HomeOverviewStatusTone.Switching"))
        assertTrue(switching.contains("enabled = false"))
        assertTrue(switching.contains("disabledStateDescription ="))

        val emptyToday = extractFixtureBody(source, "emptyTodayData")
        assertTrue(emptyToday.contains("HomeOverviewStatusTone.Ready"))
        assertTrue(emptyToday.contains("requestCount = 0"))
        assertTrue(emptyToday.contains("cancelledCount = 0"))
        assertTrue(emptyToday.contains("shownBlockCount = 0"))

        val queryFailed = extractFixtureBody(source, "statsQueryFailed")
        assertTrue(queryFailed.contains("HomeOverviewStatusTone.Ready"))
        assertTrue(queryFailed.contains("enabled = true"))
        assertTrue(queryFailed.contains("HomeTodayBriefingUiState.Error"))
    }

    private fun extractFixtureBody(source: String, name: String): String {
        val marker = "fun $name(): HomeOverviewUiState"
        val start = source.indexOf(marker)
        assertTrue("Missing fixture $name", start >= 0)
        val nextComposable = source.indexOf("@Composable", start + marker.length)
        val end = if (nextComposable >= 0) nextComposable else source.length
        return source.substring(start, end)
    }

    private fun parseStringResources(file: File): Map<String, String> {
        assertTrue("Missing resource file: ${file.path}", file.isFile)
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val document = factory.newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        val result = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            val name = element.getAttribute("name")
            assertTrue("Blank string name in ${file.path}", name.isNotBlank())
            val previous = result.put(name, unquoteAndroidString(element.textContent))
            assertEquals("Duplicate string key '$name' in ${file.path}", null, previous)
        }
        return result
    }

    private fun unquoteAndroidString(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.length >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            trimmed.substring(1, trimmed.length - 1)
        } else {
            trimmed
        }
    }

    private fun extractFormatSpecifiers(value: String): List<String> =
        FORMAT_SPECIFIER_REGEX.findAll(value)
            .map { it.value }
            .filter { it != "%%" }
            .toList()

    private fun readAppFile(relativePath: String): String =
        resolveAppFile(relativePath).readText(Charsets.UTF_8)

    private fun resolveAppFile(relativePath: String): File =
        File(resolveAppDir(), relativePath)

    private fun resolveAppDir(): File {
        val start = File(System.getProperty("user.dir") ?: ".").canonicalFile
        var dir: File? = start
        while (dir != null) {
            if (File(dir, "src/main/res/values/strings_home_overview.xml").isFile) {
                return dir
            }
            val nested = File(dir, "app")
            if (File(nested, "src/main/res/values/strings_home_overview.xml").isFile) {
                return nested
            }
            dir = dir.parentFile
        }
        error("Cannot locate app module directory from $start")
    }

    private companion object {
        val FORMAT_SPECIFIER_REGEX =
            Regex("""%(?:(\d+)\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z%]""")

        val HOME_OVERVIEW_STRING_REF_REGEX =
            Regex("""R\.string\.(home_overview_[a-z0-9_]+)""")

        val PREVIEW_DECLARATION_REGEX = Regex(
            """@Preview\(([^)]*)\)\s*@Composable\s*private fun (\w+)\(\)\s*\{\s*HomeOverviewPreviewFrame\(state = HomeOverviewPreviewFixtures\.(\w+)\(\)\)\s*\}""",
        )
    }
}
