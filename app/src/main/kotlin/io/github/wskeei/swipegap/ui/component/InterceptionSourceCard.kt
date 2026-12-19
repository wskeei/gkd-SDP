package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.util.coreText
import io.github.wskeei.swipegap.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.SelectorRuleSnapshot
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette

data class InterceptionSourcePresentation(
    val title: String,
    val lines: List<String>,
    val categoryLabel: String = title,
    val primarySummary: String = lines.firstOrNull().orEmpty(),
    val secondarySummary: String? = null,
) {
    companion object {
        fun selector(snapshot: SelectorRuleSnapshot): InterceptionSourcePresentation {
            val subscriptionName = SelectorRuleSnapshot.normalizeLabel(snapshot.subscriptionName)
                ?: "id=${snapshot.subsId}"
            val groupName = SelectorRuleSnapshot.normalizeLabel(snapshot.groupName)
                ?: coreText(R.string.i18n_overlay_rule_group, "规则组 %1\$s", snapshot.groupKey)
            val ruleIdentity = snapshot.displayRuleIdentity()
            val lines = buildList {
                add(coreText(R.string.i18n_overlay_subscription_v, "订阅：%1\$s · v%2\$s", subscriptionName, snapshot.subsVersion))
                val groupType = when (snapshot.groupType) {
                    SubsConfig.AppGroupType -> coreText(R.string.i18n_overlay_app, "应用")
                    SubsConfig.GlobalGroupType -> coreText(R.string.i18n_overlay_global, "全局")
                    else -> coreText(R.string.i18n_overlay_unknown_type, "未知类型")
                }
                add(coreText(R.string.i18n_overlay_rule_group_key, "规则组：%1\$s（%2\$s，key=%3\$s）", groupName, groupType, snapshot.groupKey))
                add(coreText(R.string.i18n_overlay_rule, "具体规则：%1\$s", ruleIdentity))
                add(coreText(R.string.i18n_overlay_rule_identity_grouptype_groupkey, "规则标识：groupType=%1\$s, groupKey=%2\$s, ", snapshot.groupType, snapshot.groupKey) +
                    "index=${snapshot.ruleIndex}, ${snapshot.ruleKey?.let { "key=$it" } ?: coreText(R.string.i18n_overlay_key_not_set, "未设置 key")}")
                add(coreText(R.string.i18n_overlay_target_app, "目标应用：%1\$s", snapshot.appId))
                SelectorRuleSnapshot.shortActivityId(snapshot.activityId)?.let { add(coreText(R.string.i18n_overlay_screen, "页面：%1\$s", it)) }
            }
            return InterceptionSourcePresentation(
                title = coreText(R.string.i18n_overlay_blocked_by_a_selector_rule, "拦截来源：选择器规则"),
                lines = lines,
                categoryLabel = coreText(R.string.i18n_overlay_selector_rule, "选择器规则"),
                primarySummary = "$groupName · $ruleIdentity",
                secondarySummary = subscriptionName,
            )
        }

        fun url(ruleId: Long, ruleName: String?): InterceptionSourcePresentation {
            val safeName = ruleName?.trim().takeUnless { it.isNullOrEmpty() } ?: coreText(R.string.i18n_overlay_website_rule_name, "网址规则")
            val formattedId = String.format(Locale.ROOT, "%,d", ruleId)
            return InterceptionSourcePresentation(
                title = coreText(R.string.i18n_overlay_blocked_by_a_website_rule, "拦截来源：网址规则"),
                lines = listOf(
                    coreText(R.string.i18n_overlay_named_rule, "规则：%1\$s", safeName),
                    coreText(R.string.i18n_overlay_rule_id, "规则编号：%1\$s", formattedId),
                ),
                categoryLabel = coreText(R.string.i18n_overlay_website_rule_name, "网址规则"),
                primarySummary = safeName,
                secondarySummary = coreText(R.string.i18n_overlay_id, "编号 #%1\$s", formattedId),
            )
        }

        fun appBlocker(rule: BlockTimeRule): InterceptionSourcePresentation {
            val timeRange = rule.formatTimeRange()
            val days = rule.formatDaysOfWeek()
            val mode = rule.formatModeDescription()
            return InterceptionSourcePresentation(
                title = coreText(R.string.i18n_overlay_blocked_by_an_app_schedule, "拦截来源：应用时间规则"),
                lines = listOf(
                    coreText(R.string.i18n_overlay_rule_number, "规则 #%1\$s", rule.id),
                    coreText(R.string.i18n_overlay_target, "目标：%1\$s · %2\$s", if (rule.targetType == BlockTimeRule.TARGET_TYPE_GROUP) coreText(R.string.i18n_overlay_app_group, "应用组") else coreText(R.string.i18n_overlay_app, "应用"), rule.targetId),
                    coreText(R.string.i18n_overlay_time_window, "时段：%1\$s", timeRange),
                    coreText(R.string.i18n_overlay_days, "日期：%1\$s", days),
                    coreText(R.string.i18n_overlay_mode, "模式：%1\$s", mode),
                ),
                categoryLabel = coreText(R.string.i18n_overlay_schedule_rule, "时间规则"),
                primarySummary = "$timeRange · $mode",
                secondarySummary = coreText(R.string.i18n_overlay_days_and_rule_number, "%1\$s · 规则 #%2\$s", days, rule.id),
            )
        }

        fun unknown(): InterceptionSourcePresentation = InterceptionSourcePresentation(
            title = coreText(R.string.i18n_overlay_blocking_rule, "拦截来源"),
            lines = listOf(coreText(R.string.i18n_overlay_rule_information_is_unavailable_for_this_event, "本次规则信息暂不可用")),
            categoryLabel = coreText(R.string.i18n_overlay_blocking_rule_category, "拦截规则"),
            primarySummary = coreText(R.string.i18n_overlay_rule_information_is_unavailable_for_this_event, "本次规则信息暂不可用"),
            secondarySummary = null,
        )
    }
}

@Composable
fun InterceptionSourceCard(
    presentation: InterceptionSourcePresentation,
    modifier: Modifier = Modifier,
    onUserInteract: () -> Unit = {},
) {
    var expanded by remember(presentation) { mutableStateOf(false) }
    val palette = LocalLiquidGlassPalette.current
    val cs = MaterialTheme.colorScheme

    OverlayInsetPanel(
        modifier = modifier,
        padding = 14.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    role = Role.Button,
                    onClick = {
                        onUserInteract()
                        expanded = !expanded
                    },
                ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PerfIcon(
                imageVector = PerfIcon.Layers,
                tint = cs.primary,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = presentation.primarySummary.ifBlank { presentation.title },
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                presentation.secondarySummary?.takeIf { it.isNotBlank() }?.let { secondary ->
                    Text(
                        text = "${presentation.categoryLabel} · $secondary",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (expanded) app.getString(R.string.i18n_overlay_collapse) else app.getString(R.string.i18n_overlay_details),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                )
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    tint = cs.primary,
                    contentDescription = if (expanded) app.getString(R.string.i18n_overlay_hide_rule_details) else app.getString(R.string.i18n_overlay_show_rule_details),
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(if (expanded) 90f else 0f),
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HorizontalDivider(color = palette.cardHairlineBorder)
                presentation.lines.forEach { line ->
                    val splitIndex = line.indexOf('：')
                    if (splitIndex > 0 && splitIndex < line.lastIndex) {
                        val key = line.substring(0, splitIndex)
                        val value = line.substring(splitIndex + 1)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(top = 1.dp),
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = cs.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
