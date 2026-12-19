package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.ActionLog
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class ActionLogPresentationTest {
    private val chinese by lazy { shippedCopy("values-zh") }
    private val english by lazy { shippedCopy("values") }

    private fun shippedCopy(folder: String): (Int) -> String {
        val xml = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .flatMap { sequenceOf(File(it, "app"), it) }
            .map { File(it, "src/main/res/$folder/strings_i18n_pages.xml") }
            .first { it.isFile }
        val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(xml).getElementsByTagName("string")
        val byName = (0 until strings.length).associate { index ->
            val element = strings.item(index) as Element
            element.getAttribute("name") to element.textContent
        }
        val byId = R.string::class.java.fields
            .filter { it.name in byName }
            .associate { it.getInt(null) to byName.getValue(it.name) }
        return byId::getValue
    }

    private fun log(outcome: Int) = ActionLog(
        ctime = 100L,
        appId = "demo.app",
        subsId = 42L,
        subsVersion = 123,
        groupKey = 7,
        groupType = 2,
        ruleIndex = 2,
        ruleKey = 9,
        outcome = outcome,
        matchedAt = 100L,
        subsNameSnapshot = "示例订阅",
        groupNameSnapshot = "弹窗规则",
        ruleNameSnapshot = "确认按钮",
    )

    @Test
    fun interceptedOutcomeIsExplicitlyNotAnExecutedAction() {
        val presentation = ActionLogPresentation.from(log(ActionLog.OUTCOME_INTERCEPTED), chinese)

        assertEquals("已拦截", presentation.outcomeTitle)
        assertTrue(presentation.outcomeDescription.contains("动作未执行"))
    }

    @Test
    fun executedOutcomeRetainsExistingMeaning() {
        val presentation = ActionLogPresentation.from(log(ActionLog.OUTCOME_ACTION_EXECUTED), chinese)

        assertEquals("已执行", presentation.outcomeTitle)
        assertTrue(presentation.outcomeDescription.contains("动作已执行"))
    }

    @Test
    fun englishCopyDistinguishesAnInterceptFromAnExecutedAction() {
        val blocked = ActionLogPresentation.from(log(ActionLog.OUTCOME_INTERCEPTED), english)
        val executed = ActionLogPresentation.from(log(ActionLog.OUTCOME_ACTION_EXECUTED), english)

        assertEquals("Blocked", blocked.outcomeTitle)
        assertTrue(blocked.outcomeDescription.contains("Action not executed"))
        assertEquals("Executed", executed.outcomeTitle)
        assertEquals("Action executed", executed.outcomeDescription)
        assertEquals("示例订阅", blocked.subscriptionName)
        assertEquals("弹窗规则", blocked.groupName)
        assertEquals("确认按钮", blocked.ruleName)
    }

    @Test
    fun snapshotFallbackSurvivesMissingSubscriptionContent() {
        val presentation = ActionLogPresentation.from(log(ActionLog.OUTCOME_INTERCEPTED), chinese)

        assertEquals("示例订阅", presentation.subscriptionName)
        assertEquals("弹窗规则", presentation.groupName)
        assertEquals("确认按钮", presentation.ruleName)
    }
}
