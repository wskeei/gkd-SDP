package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

import androidx.compose.ui.graphics.vector.ImageVector
import io.github.wskeei.swipegap.ui.component.PerfIcon

sealed interface Option<T> {
    val value: T
    val label: String
    val options: List<Option<T>>
}

sealed interface OptionIcon {
    val icon: ImageVector
}

sealed interface OptionMenuLabel {
    val menuLabel: String
}

fun <V, T : Option<V>> Iterable<T>.findOption(value: V): T {
    return find { it.value == value } ?: first()
}

sealed class AppSortOption(override val value: Int, private val resolveLabel: () -> String) : Option<Int> {
    override val label: String get() = resolveLabel()
    override val options get() = objects

    data object ByAppName : AppSortOption(0, { localizedCoreText(R.string.i18n_core_app_name) })
    data object ByActionTime : AppSortOption(2, { localizedCoreText(R.string.i18n_core_last_triggered) })
    data object ByUsedTime : AppSortOption(3, { localizedCoreText(R.string.i18n_core_recently_used) })

    companion object {
        val objects by lazy { listOf(ByAppName, ByUsedTime, ByActionTime) }
    }
}

sealed class UpdateTimeOption(
    override val value: Long,
    private val resolveLabel: () -> String
) : Option<Long> {
    override val label: String get() = resolveLabel()
    override val options get() = objects

    data object Pause : UpdateTimeOption(-1, { localizedCoreText(R.string.i18n_core_paused) })
    data object Everyday : UpdateTimeOption(24 * 60 * 60_000, { localizedCoreText(R.string.i18n_core_every_day) })
    data object Every3Days : UpdateTimeOption(24 * 60 * 60_000 * 3, { localizedCoreText(R.string.i18n_core_every_3_days) })
    data object Every7Days : UpdateTimeOption(24 * 60 * 60_000 * 7, { localizedCoreText(R.string.i18n_core_every_7_days) })

    companion object {
        val objects by lazy { listOf(Pause, Everyday, Every3Days, Every7Days) }
    }
}

sealed class DarkThemeOption(
    override val value: Boolean?,
    private val resolveLabel: () -> String,
    private val resolveMenuLabel: () -> String,
    override val icon: ImageVector
) : Option<Boolean?>, OptionIcon, OptionMenuLabel {
    override val menuLabel: String get() = resolveMenuLabel()
    override val label: String get() = resolveLabel()
    override val options get() = objects

    data object FollowSystem : DarkThemeOption(null, { localizedCoreText(R.string.i18n_core_automatic) }, { localizedCoreText(R.string.i18n_core_automatic) }, PerfIcon.AutoMode)
    data object AlwaysEnable : DarkThemeOption(true, { localizedCoreText(R.string.i18n_core_on) }, { localizedCoreText(R.string.i18n_core_dark) }, PerfIcon.DarkMode)
    data object AlwaysDisable : DarkThemeOption(false, { localizedCoreText(R.string.i18n_core_off) }, { localizedCoreText(R.string.i18n_core_light) }, PerfIcon.LightMode)

    companion object {
        val objects by lazy { listOf(FollowSystem, AlwaysEnable, AlwaysDisable) }
    }
}

sealed class EnableGroupOption(
    override val value: Boolean?,
    private val resolveLabel: () -> String
) : Option<Boolean?> {
    override val label: String get() = resolveLabel()
    override val options get() = objects

    data object FollowSubs : EnableGroupOption(null, { localizedCoreText(R.string.i18n_core_follow_subscription) })
    data object AllEnable : EnableGroupOption(true, { localizedCoreText(R.string.i18n_core_enable_all) })
    data object AllDisable : EnableGroupOption(false, { localizedCoreText(R.string.i18n_core_disable_all) })

    companion object {
        val objects by lazy { listOf(FollowSubs, AllEnable, AllDisable) }
    }
}

sealed class RuleSortOption(override val value: Int, private val resolveLabel: () -> String) : Option<Int> {
    override val label: String get() = resolveLabel()
    override val options get() = objects

    data object ByDefault : RuleSortOption(0, { localizedCoreText(R.string.i18n_core_default_order) })
    data object ByActionTime : RuleSortOption(1, { localizedCoreText(R.string.i18n_core_last_triggered) })
    data object ByRuleName : RuleSortOption(2, { localizedCoreText(R.string.i18n_core_rule_name) })

    companion object {
        val objects by lazy { listOf(ByDefault, ByActionTime, ByRuleName) }
    }
}

sealed class UpdateChannelOption(
    override val value: Int,
    private val resolveLabel: () -> String,
) : Option<Int> {
    override val label: String get() = resolveLabel()
    override val options get() = objects

    data object Stable : UpdateChannelOption(
        0,
        { localizedCoreText(R.string.i18n_core_stable) },
    )

    data object Beta : UpdateChannelOption(
        1,
        { localizedCoreText(R.string.i18n_core_beta) },
    )

    companion object {
        val objects by lazy { listOf(Stable, Beta) }
    }
}

sealed interface BinaryOption : Option<Int> {
    fun include(flag: Int): Boolean = (value and flag) != 0
    fun invert(flag: Int): Int = value xor flag

    companion object {
        fun combine(options: Collection<BinaryOption>): Int {
            return options.fold(0) { a, b -> a or b.value }
        }
    }
}


sealed class AppGroupOption(
    override val value: Int,
    private val resolveLabel: () -> String
) : BinaryOption {
    override val label: String get() = resolveLabel()
    override val options get() = allObjects

    data object SystemGroup : AppGroupOption(1 shl 0, { localizedCoreText(R.string.i18n_core_system_apps) })
    data object UserGroup : AppGroupOption(1 shl 1, { localizedCoreText(R.string.i18n_core_user_apps) })
    data object UnInstalledGroup : AppGroupOption(1 shl 2, { localizedCoreText(R.string.i18n_core_not_installed) })

    companion object {
        val normalObjects by lazy { listOf(SystemGroup, UserGroup) }
        val allObjects by lazy { listOf(SystemGroup, UserGroup, UnInstalledGroup) }
    }
}

sealed class AutomatorModeOption(
    override val value: Int,
    private val resolveLabel: () -> String,
) : Option<Int> {
    override val label: String get() = resolveLabel()
    override val options get() = objects

    data object A11yMode : AutomatorModeOption(1, { localizedCoreText(R.string.i18n_core_accessibility) })
    data object AutomationMode : AutomatorModeOption(2, { localizedCoreText(R.string.i18n_core_automation) })

    companion object {
        val objects by lazy { listOf(A11yMode, AutomationMode) }
    }
}
