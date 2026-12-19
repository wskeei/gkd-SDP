package io.github.wskeei.swipegap.ui.home

import android.content.res.Resources
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Action
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Configuration
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Decision
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Facts
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Problem
import io.github.wskeei.swipegap.ui.home.HomeOverviewPolicy.Status

internal object HomeOverviewUiMapper {
    const val SECONDARY_ACTION_VIEW_FOCUS = "view_focus"
    const val SECONDARY_ACTION_OTHER_ISSUES = "other_issues"
    const val SECONDARY_ACTION_RUNTIME_DETAILS = "runtime_details"
    const val SECONDARY_ACTION_MANAGE_RULES = "manage_rules"

    fun map(
        resources: Resources,
        facts: Facts,
        decision: Decision,
        brief: HomeBrief,
    ): HomeOverviewUiState {
        val hasOtherProblems = decision.otherProblems.isNotEmpty()
        val hasConfiguredRules = facts.configuration == Configuration.Configured

        val statusTone = when (decision.status) {
            Status.Checking -> HomeOverviewStatusTone.Checking
            Status.Switching -> HomeOverviewStatusTone.Switching
            Status.Restricted,
            Status.AuthorizeAccessibility,
            Status.RepairAccessibility,
            Status.StartAccessibility,
            Status.AuthorizeAutomation,
            Status.StartAutomation,
            -> HomeOverviewStatusTone.ActionRequired

            Status.Paused,
            Status.Disconnected,
            Status.OverlayMissing,
            -> HomeOverviewStatusTone.Attention

            Status.Focusing,
            Status.FirstRule,
            Status.Ready,
            -> if (hasOtherProblems) {
                HomeOverviewStatusTone.Attention
            } else {
                HomeOverviewStatusTone.Ready
            }
        }

        val statusBadge = when (decision.status) {
            Status.Checking -> resources.getString(R.string.home_overview_status_badge_checking)
            Status.Switching -> resources.getString(R.string.home_overview_status_badge_switching)
            Status.Restricted -> resources.getString(R.string.home_actions_badge_restricted)
            Status.Paused -> resources.getString(R.string.home_actions_badge_paused)
            Status.AuthorizeAccessibility,
            Status.AuthorizeAutomation,
            -> resources.getString(R.string.home_overview_status_badge_action_required)

            Status.RepairAccessibility -> resources.getString(R.string.home_actions_badge_error)
            Status.StartAccessibility,
            Status.StartAutomation,
            -> resources.getString(R.string.home_actions_badge_stopped)

            Status.Disconnected -> resources.getString(R.string.home_actions_badge_disconnected)
            Status.OverlayMissing -> resources.getString(R.string.home_overview_status_badge_attention)
            Status.Focusing -> if (hasOtherProblems) {
                resources.getString(R.string.home_actions_badge_other_issues)
            } else {
                resources.getString(R.string.home_actions_badge_focusing)
            }

            Status.FirstRule,
            Status.Ready,
            -> if (hasOtherProblems) {
                resources.getString(R.string.home_actions_badge_other_issues)
            } else {
                resources.getString(R.string.home_overview_status_badge_ready)
            }
        }

        val statusTitle = when (decision.status) {
            Status.Checking -> resources.getString(R.string.home_actions_checking_title)
            Status.Switching -> resources.getString(R.string.home_overview_switching_title)
            Status.Restricted -> resources.getString(R.string.home_actions_restricted_title)
            Status.Paused -> resources.getString(R.string.home_actions_paused_title)
            Status.AuthorizeAccessibility,
            Status.StartAccessibility,
            -> resources.getString(R.string.home_overview_auth_title)

            Status.RepairAccessibility -> resources.getString(R.string.home_actions_repair_a11y_title)
            Status.AuthorizeAutomation -> resources.getString(R.string.home_actions_auth_automation_title)
            Status.StartAutomation -> resources.getString(R.string.home_actions_start_automation_title)
            Status.Disconnected -> resources.getString(R.string.home_actions_disconnected_title)
            Status.OverlayMissing -> resources.getString(R.string.home_overview_missing_overlay_title)
            Status.Focusing -> resources.getString(R.string.home_actions_focusing_title)
            Status.FirstRule -> resources.getString(R.string.home_actions_first_rule_title)
            Status.Ready -> if (hasOtherProblems) {
                resources.getString(R.string.home_actions_ready_with_issues_title)
            } else {
                resources.getString(R.string.home_overview_ready_title)
            }
        }

        val statusDescription = when (decision.status) {
            Status.Checking -> resources.getString(R.string.home_actions_checking_description)
            Status.Switching -> resources.getString(R.string.home_overview_switching_description)
            Status.Restricted -> resources.getString(R.string.home_actions_restricted_description)
            Status.Paused -> resources.getString(
                if (facts.useA11yBranch) {
                    R.string.home_actions_paused_description_a11y
                } else {
                    R.string.home_actions_paused_description_automation
                },
            )

            Status.AuthorizeAccessibility -> resources.getString(R.string.home_overview_auth_description)
            Status.RepairAccessibility -> resources.getString(R.string.home_actions_repair_a11y_description)
            Status.StartAccessibility -> resources.getString(R.string.home_actions_start_a11y_description)
            Status.AuthorizeAutomation -> resources.getString(R.string.home_actions_auth_automation_description)
            Status.StartAutomation -> resources.getString(R.string.home_actions_start_automation_description)
            Status.Disconnected -> resources.getString(R.string.home_actions_disconnected_description)
            Status.OverlayMissing -> resources.getString(
                if (facts.focusActive) {
                    R.string.home_overview_missing_overlay_focus_description
                } else {
                    R.string.home_actions_missing_overlay_description
                },
            )

            Status.Focusing -> resources.getString(
                if (facts.useA11yBranch) {
                    R.string.home_actions_focusing_description_a11y
                } else {
                    R.string.home_actions_focusing_description_automation
                },
            )

            Status.FirstRule -> resources.getString(
                if (facts.useA11yBranch) {
                    R.string.home_actions_first_rule_description_a11y
                } else {
                    R.string.home_actions_first_rule_description_automation
                },
            )

            Status.Ready -> if (hasOtherProblems) {
                resources.getString(R.string.home_actions_ready_with_issues_description)
            } else {
                resources.getString(
                    if (facts.useA11yBranch) {
                        R.string.home_overview_ready_description_a11y
                    } else {
                        R.string.home_actions_ready_description_automation
                    },
                )
            }
        }

        val primaryAction = mapPrimaryAction(
            resources = resources,
            facts = facts,
            decision = decision,
        )

        val statusNotice = when (decision.status) {
            Status.Restricted,
            Status.Paused,
            Status.AuthorizeAccessibility,
            Status.RepairAccessibility,
            Status.StartAccessibility,
            Status.AuthorizeAutomation,
            Status.StartAutomation,
            Status.Disconnected,
            -> if (hasConfiguredRules) {
                resources.getString(R.string.home_overview_auth_rules_preserved_notice)
            } else {
                null
            }

            Status.Focusing,
            Status.FirstRule,
            -> if (hasOtherProblems) {
                resources.getString(R.string.home_actions_other_issues_notice)
            } else {
                null
            }

            Status.Checking,
            Status.Switching,
            Status.OverlayMissing,
            Status.Ready,
            -> null
        }

        val secondaryActions = buildSecondaryActions(
            resources = resources,
            decision = decision,
        )

        return HomeOverviewUiState(
            statusTone = statusTone,
            statusBadge = statusBadge,
            statusTitle = statusTitle,
            statusDescription = statusDescription,
            primaryAction = primaryAction,
            statusNotice = statusNotice,
            secondaryActions = secondaryActions,
            todayBriefing = brief.toTodayBriefingUiState(),
        )
    }

    private fun mapPrimaryAction(
        resources: Resources,
        facts: Facts,
        decision: Decision,
    ): HomeOverviewPrimaryAction = when (decision.action) {
        Action.Wait -> HomeOverviewPrimaryAction(
            label = resources.getString(R.string.home_overview_switching_primary_action),
            enabled = false,
            disabledStateDescription = resources.getString(R.string.home_overview_status_action_disabled),
        )

        Action.Details -> HomeOverviewPrimaryAction(
            label = resources.getString(R.string.home_actions_open_details),
            onClickLabel = resources.getString(R.string.home_overview_open_runtime_details),
        )

        Action.AppOps -> HomeOverviewPrimaryAction(
            label = resources.getString(R.string.home_actions_allow_restricted),
            onClickLabel = resources.getString(R.string.home_actions_allow_restricted_label),
        )

        Action.EnableService -> when (decision.status) {
            Status.RepairAccessibility -> if (facts.writeSecureSettings) {
                HomeOverviewPrimaryAction(
                    label = resources.getString(R.string.home_actions_repair_a11y_action),
                    onClickLabel = resources.getString(R.string.home_actions_repair_a11y_action_label),
                )
            } else {
                HomeOverviewPrimaryAction(
                    label = resources.getString(R.string.home_overview_auth_primary_action),
                    onClickLabel = resources.getString(R.string.home_overview_auth_primary_action_label),
                )
            }

            Status.StartAccessibility -> HomeOverviewPrimaryAction(
                label = resources.getString(R.string.home_actions_start_a11y_action),
                onClickLabel = resources.getString(R.string.home_actions_start_a11y_action_label),
            )

            Status.AuthorizeAutomation -> HomeOverviewPrimaryAction(
                label = resources.getString(R.string.home_actions_auth_automation_action),
                onClickLabel = resources.getString(R.string.home_actions_auth_automation_action_label),
            )

            Status.StartAutomation -> HomeOverviewPrimaryAction(
                label = resources.getString(R.string.home_actions_start_automation_action),
                onClickLabel = resources.getString(R.string.home_actions_start_automation_action_label),
            )

            else -> HomeOverviewPrimaryAction(
                label = resources.getString(R.string.home_overview_auth_primary_action),
                onClickLabel = resources.getString(R.string.home_overview_auth_primary_action_label),
            )
        }

        Action.OverlaySettings -> HomeOverviewPrimaryAction(
            label = resources.getString(R.string.home_overview_missing_overlay_primary_action),
            onClickLabel = resources.getString(R.string.home_overview_missing_overlay_primary_action_label),
        )

        Action.PauseTab -> HomeOverviewPrimaryAction(
            label = resources.getString(R.string.home_actions_go_pause_primary),
            onClickLabel = resources.getString(R.string.home_overview_secondary_manage_rules_label),
        )

        Action.Focus -> if (decision.status == Status.Focusing) {
            HomeOverviewPrimaryAction(
                label = resources.getString(R.string.home_actions_view_focus_primary),
                onClickLabel = resources.getString(R.string.home_overview_secondary_view_focus_label),
            )
        } else {
            HomeOverviewPrimaryAction(
                label = resources.getString(R.string.home_overview_ready_primary_action_focus),
                onClickLabel = resources.getString(R.string.home_overview_ready_primary_action_focus_label),
            )
        }
    }

    private fun buildSecondaryActions(
        resources: Resources,
        decision: Decision,
    ): List<HomeOverviewSecondaryAction> = buildList {
        if (decision.showCurrentFocus) {
            add(
                HomeOverviewSecondaryAction(
                    id = SECONDARY_ACTION_VIEW_FOCUS,
                    label = resources.getString(R.string.home_overview_secondary_view_focus),
                    supportingText = resources.getString(R.string.home_overview_secondary_view_focus_supporting),
                    icon = PerfIcon.RocketLaunch,
                    onClickLabel = resources.getString(R.string.home_overview_secondary_view_focus_label),
                ),
            )
        }

        if (decision.otherProblems.isNotEmpty()) {
            add(
                HomeOverviewSecondaryAction(
                    id = SECONDARY_ACTION_OTHER_ISSUES,
                    label = resources.getString(R.string.home_overview_secondary_other_issues),
                    supportingText = formatOtherProblems(resources, decision.otherProblems),
                    icon = PerfIcon.WarningAmber,
                    onClickLabel = resources.getString(R.string.home_overview_secondary_other_issues_label),
                ),
            )
        } else if (decision.status == Status.Switching) {
            add(
                HomeOverviewSecondaryAction(
                    id = SECONDARY_ACTION_RUNTIME_DETAILS,
                    label = resources.getString(R.string.home_overview_secondary_runtime_progress),
                    supportingText = resources.getString(R.string.home_overview_secondary_runtime_progress_supporting),
                    icon = PerfIcon.Memory,
                    onClickLabel = resources.getString(R.string.home_overview_open_runtime_details),
                ),
            )
        }

        if (decision.status == Status.Ready || decision.status == Status.Focusing) {
            add(
                HomeOverviewSecondaryAction(
                    id = SECONDARY_ACTION_MANAGE_RULES,
                    label = resources.getString(R.string.home_overview_secondary_manage_rules),
                    supportingText = resources.getString(R.string.home_overview_secondary_manage_rules_supporting),
                    icon = PerfIcon.Lock,
                    onClickLabel = resources.getString(R.string.home_overview_secondary_manage_rules_label),
                ),
            )
        }
    }

    private fun formatOtherProblems(
        resources: Resources,
        problems: List<Problem>,
    ): String {
        val separator = resources.getString(R.string.home_actions_problem_separator)
        val names = problems.joinToString(separator) { problem ->
            when (problem) {
                Problem.AppOps -> resources.getString(R.string.home_actions_problem_app_ops)
                Problem.Overlay -> resources.getString(R.string.home_actions_problem_overlay)
                Problem.NotificationPermission -> resources.getString(R.string.home_details_notification_permission_title)
                Problem.Notification -> resources.getString(R.string.home_actions_problem_notification)
                Problem.Subscription -> resources.getString(R.string.home_actions_problem_subscription)
            }
        }
        return resources.getString(R.string.home_actions_other_issues_supporting_format, names)
    }

    fun HomeBrief.toTodayBriefingUiState(): HomeTodayBriefingUiState = when (this) {
        HomeBrief.Loading -> HomeTodayBriefingUiState.Loading
        HomeBrief.Error -> HomeTodayBriefingUiState.Error
        is HomeBrief.Ready -> HomeTodayBriefingUiState.Ready(
            requestCount = requests,
            cancelledCount = cancellations,
            shownBlockCount = intercepts,
        )
    }
}
