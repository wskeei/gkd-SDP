package io.github.wskeei.swipegap.ui.component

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
                ?: "规则组 ${snapshot.groupKey}"
            val ruleIdentity = snapshot.displayRuleIdentity()
            val lines = buildList {
                add("订阅：$subscriptionName · v${snapshot.subsVersion}")
                val groupType = when (snapshot.groupType) {
                    SubsConfig.AppGroupType -> "应用"
                    SubsConfig.GlobalGroupType -> "全局"
                    else -> "未知类型"
                }
                add("规则组：$groupName（$groupType，key=${snapshot.groupKey}）")
                add("具体规则：$ruleIdentity")
                add("规则标识：groupType=${snapshot.groupType}, groupKey=${snapshot.groupKey}, " +
                    "index=${snapshot.ruleIndex}, ${snapshot.ruleKey?.let { "key=$it" } ?: "未设置 key"}")
                add("目标应用：${snapshot.appId}")
                SelectorRuleSnapshot.shortActivityId(snapshot.activityId)?.let { add("页面：$it") }
            }
            return InterceptionSourcePresentation(
                title = "拦截来源：选择器规则",
                lines = lines,
                categoryLabel = "选择器规则",
                primarySummary = "$groupName · $ruleIdentity",
                secondarySummary = subscriptionName,
            )
        }

        fun url(ruleId: Long, ruleName: String?): InterceptionSourcePresentation {
            val safeName = ruleName?.trim().takeUnless { it.isNullOrEmpty() } ?: "网址规则"
            val formattedId = String.format(Locale.ROOT, "%,d", ruleId)
            return InterceptionSourcePresentation(
                title = "拦截来源：网址规则",
                lines = listOf(
                    "规则：$safeName",
                    "规则编号：$formattedId",
                ),
                categoryLabel = "网址规则",
                primarySummary = safeName,
                secondarySummary = "编号 #$formattedId",
            )
        }

        fun appBlocker(rule: BlockTimeRule): InterceptionSourcePresentation {
            val timeRange = rule.formatTimeRange()
            val days = rule.formatDaysOfWeek()
            val mode = rule.formatModeDescription()
            return InterceptionSourcePresentation(
                title = "拦截来源：应用时间规则",
                lines = listOf(
                    "规则 #${rule.id}",
                    "目标：${if (rule.targetType == BlockTimeRule.TARGET_TYPE_GROUP) "应用组" else "应用"} · ${rule.targetId}",
                    "时段：$timeRange",
                    "日期：$days",
                    "模式：$mode",
                ),
                categoryLabel = "时间规则",
                primarySummary = "$timeRange · $mode",
                secondarySummary = "$days · 规则 #${rule.id}",
            )
        }

        fun unknown(): InterceptionSourcePresentation = InterceptionSourcePresentation(
            title = "拦截来源",
            lines = listOf("本次规则信息暂不可用"),
            categoryLabel = "拦截规则",
            primarySummary = "本次规则信息暂不可用",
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
                    text = if (expanded) "收起" else "详情",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                )
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    tint = cs.primary,
                    contentDescription = if (expanded) "收起规则详情" else "展开规则详情",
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
