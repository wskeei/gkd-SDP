package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.CategoryConfig
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.FullscreenDialog
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.PerfTriStateSwitch
import io.github.wskeei.swipegap.ui.component.TowLineText
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.updateDialogOptions
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.EnableGroupOption
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.getCategoryEnable
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubscription

@Serializable
data class SubsCategoryRoute(val subsItemId: Long) : NavKey

@Composable
fun SubsCategoryPage(@Suppress("unused") route: SubsCategoryRoute) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current

    val vm = viewModel { SubsCategoryVm(route) }
    val subs = vm.subsRawFlow.collectAsState().value
    val categoryConfigMap = vm.categoryConfigMapFlow.collectAsState().value

    val categories = subs.categories

    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, listState) = useListScrollState(scrollKey)
    LiquidGlassScaffold(modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection), topBar = {
        PerfTopAppBar(scrollBehavior = scrollBehavior, navigationIcon = {
            PerfIconButton(
                imageVector = PerfIcon.ArrowBack,
                onClick = mainVm::popPage,
            )
        }, title = {
            TowLineText(
                title = subs.displayName,
                subtitle = pageResources.getString(R.string.i18n_pages_rule_categories),
                modifier = Modifier.noRippleClickable(onClick = { scrollKey.intValue++ })
            )
        }, actions = {
            PerfIconButton(imageVector = PerfIcon.Info, onClick = throttle {
                mainVm.dialogFlow.updateDialogOptions(
                    title = pageResources.getString(R.string.i18n_pages_about_categories),
                    text = arrayOf(
                        pageResources.getString(R.string.i18n_pages_a_category_includes_all_app_rules),
                        pageResources.getString(R.string.i18n_pages_switch_priority_nindividual_rule_override_category),
                        pageResources.getString(R.string.i18n_pages_a_rule_you_turned_on_or),
                    ).joinToString("\n\n"),
                )
            })
        })
    }, floatingActionButton = {
        if (subs.isLocal) {
            FloatingActionButton(onClick = { vm.showAddCategoryFlow.value = true }) {
                PerfIcon(
                    imageVector = PerfIcon.Add,
                )
            }
        }
    }) { contentPadding ->
        LazyColumn(
            modifier = Modifier.scaffoldPadding(contentPadding),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(categories, { it.key }) { category ->
                CategoryItemCard(
                    subs = subs,
                    category = category,
                    categoryConfig = categoryConfigMap[category.key],
                )
            }
            item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                Spacer(modifier = Modifier.height(EmptyHeight))
                if (categories.isEmpty()) {
                    EmptyText(text = pageResources.getString(R.string.i18n_pages_no_categories))
                }
            }
        }
    }

    if (vm.showAddCategoryFlow.collectAsState().value) {
        UpsertCategoryDialog(
            subs = subs,
            category = null,
        ) {
            vm.showAddCategoryFlow.value = false
        }
    }
}

@Composable
private fun CategoryItemCard(
    subs: RawSubscription,
    category: RawSubscription.RawCategory,
    categoryConfig: CategoryConfig?,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    Card(
        onClick = {
            mainVm.navigatePage(
                SubsCategoryGroupRoute(
                    subsId = subs.id,
                    categoryKey = category.key
                )
            )
        },
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.padding(
            horizontal = 8.dp,
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .padding(8.dp)
                    .weight(1f)
            ) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyLarge,
                )
                val desc = subs.getCategoryCompatDesc(category.key)
                if (desc != null) {
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_rules),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }
            val checked = getCategoryEnable(category, categoryConfig)
            val followSubscription = stringResource(R.string.rule_category_follow_subscription)
            PerfTriStateSwitch(
                modifier = Modifier
                    // Consume taps on the gutter without exposing an extra no-op click to TalkBack.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(8.dp)
                    .semantics {
                        contentDescription = category.name
                        if (checked == null) stateDescription = followSubscription
                    },
                checked = checked,
                onCheckedChange = throttle(appScope.launchAsFn<Boolean?> {
                    val option = EnableGroupOption.objects.findOption(it)
                    DbSet.categoryConfigDao.insert(
                        (categoryConfig ?: CategoryConfig(
                            enable = option.value,
                            subsId = subs.id,
                            categoryKey = category.key
                        )).copy(enable = option.value)
                    )
                    toast(option.label)
                })
            )
        }
    }
}

@Composable
fun UpsertCategoryDialog(
    subs: RawSubscription,
    category: RawSubscription.RawCategory?,
    onDismissRequest: () -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var nameValue by remember { mutableStateOf(category?.name ?: "") }
    var descValue by remember { mutableStateOf(category?.desc ?: "") }
    val onClick = appScope.launchAsFn {
        if (category != null) {
            if (subs.categories.any { c -> c.key != category.key && c.name == nameValue }) {
                error(pageResources.getString(R.string.i18n_pages_a_category_with_this_name_already))
            }
            onDismissRequest()
            val changed = category.name != nameValue || (category.desc ?: "") != descValue
            if (changed) {
                updateSubscription(
                    subs.copy(categories = subs.categories.toMutableList().apply {
                        set(
                            indexOfFirst { c -> c.key == category.key },
                            category.copy(name = nameValue, desc = descValue)
                        )
                    })
                )
                toast(pageResources.getString(R.string.i18n_pages_updated))
            } else {
                toast(pageResources.getString(R.string.i18n_pages_no_changes))
            }
        } else {
            if (subs.categories.any { c -> c.name == nameValue }) {
                error(pageResources.getString(R.string.i18n_pages_a_category_with_this_name_already))
            }
            onDismissRequest()
            updateSubscription(
                subs.copy(categories = subs.categories.toMutableList().apply {
                    val c = RawSubscription.RawCategory(
                        key = (subs.categories.maxOfOrNull { c -> c.key } ?: -1) + 1,
                        enable = null,
                        name = nameValue,
                        desc = descValue,
                    )
                    add(c)
                })
            )
            toast(pageResources.getString(R.string.i18n_pages_added_6950d0))
        }
    }
    FullscreenDialog(onDismissRequest = onDismissRequest) {
        LiquidGlassScaffold(
            topBar = {
                PerfTopAppBar(
                    navigationIcon = {
                        PerfIconButton(
                            imageVector = PerfIcon.Close,
                            onClick = throttle(onDismissRequest),
                        )
                    },
                    title = { Text(text = if (category == null) pageResources.getString(R.string.i18n_pages_add_category) else pageResources.getString(R.string.i18n_pages_edit_category)) },
                    actions = {
                        PerfIconButton(
                            imageVector = PerfIcon.Save,
                            enabled = nameValue.isNotEmpty(),
                            onClick = throttle(onClick),
                        )
                    }
                )
            },
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
            ) {
                LiquidGlassTextField(
                    label = { Text(pageResources.getString(R.string.i18n_pages_category_name)) },
                    value = nameValue,
                    onValueChange = { nameValue = it.trim() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .autoFocus(),
                    placeholder = { Text(text = pageResources.getString(R.string.i18n_pages_enter_a_category_name)) },
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassTextField(
                    label = { Text(pageResources.getString(R.string.i18n_pages_category_description)) },
                    value = descValue,
                    onValueChange = { descValue = it.trim() },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(text = pageResources.getString(R.string.i18n_pages_enter_a_category_description)) },
                    singleLine = true,
                )
            }
        }
    }
}
