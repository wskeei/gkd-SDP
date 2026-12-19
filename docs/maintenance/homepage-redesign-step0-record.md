# SwipeGap 首页重构 · 步骤 0 交付与评审记录

2026-12-20 · 对应 [首页重构开发手册](homepage-redesign-guide.md) 第 4.1 节、第 6 节步骤 0 与「给前端的首个任务」。

## 1. 执行与交接信息

| 项目 | 记录 |
| --- | --- |
| 执行工具 | Antigravity (`agy`) |
| 实际模型与强度 | Gemini Neon · High（手册原写“Gemini Neno / high”，已由负责人确认使用 Gemini Neon High） |
| 工作树与范围 | 独立工作树 `home-redesign`，仅完成步骤 0：新增可复用组件、双语资源、6 种 Compose 预览及交互路径与读屏记录；真实 `ControlPage`、引擎与 `HomeVm` 暂未接入 |
| 工作区约束 | 保留已有未提交分析修复改动；未切换分支、未提交；未读取私有配置或真实用户数据；未使用外部服务 |
| 本次新增文件 | [HomeOverviewComponents.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewComponents.kt)、[HomeOverviewPreview.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewPreview.kt)、[strings_home_overview.xml](../../app/src/main/res/values/strings_home_overview.xml)、[strings_home_overview.xml (zh)](../../app/src/main/res/values-zh/strings_home_overview.xml)、本记录文件 |
| 验证状态 | 按负责人要求**未运行构建、单元测试、Lint 与真机验证**，交由负责人本地编译并在 Android Studio Compose Preview 中核验 |

## 2. 当前工作树基线与分析分支接口核对

以下仅通过只读源码核对，未改动现有业务代码或未提交的分析修复改动。

### 2.1 分析分支已存在的数据契约（保留对接边界）

| 模块 | 当前接口与状态 | 后续接入首页（步骤 3–5）注意点 |
| --- | --- | --- |
| [HomeVm.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeVm.kt) | `DashboardState`（`Loading` / `Ready(snapshot)` / `Error(range)` 及 `forRange(range)`）、`todayDashboardSnapshotFlow`、`dashboardSnapshotFlow`、`dashboardRangeFlow`、`updateDashboardRange(range)`、`retryDashboard(range)` | 首页简报可直接消费 `todayDashboardSnapshotFlow` 区分 `Loading`/`Ready`/`Error`，重试复用 `retryDashboard(Range.Today)`；统计失败不得影响运行状态区 |
| [HomeDashboardPolicy.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeDashboardPolicy.kt) | `HeroMetrics` 含 `requestCount`（成功申请）、`resistedCount`（取消申请）、`interceptCount`（展示拦截）、`autoActionCount`（自动执行，可空）、`installEventCount`（安装/卸载，可空） | 首页简报仅投影 `requestCount`、`resistedCount`、`interceptCount` 三项计数；自动执行不混入展示拦截，不读取申请理由或规则原文 |
| [HomePhrase.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomePhrase.kt) | 统一口径：`成功申请`、`取消申请`、`拦截展示`、`自动执行`、`仅统计本机记录的使用申请和拦截` | 首页简报已对齐口径：`今日申请 X 次 · 取消 Y 次 · 展示拦截 Z 次`，空集时附带本机统计范围说明 |
| [SelfControlRuntimeReadiness.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/util/SelfControlRuntimeReadiness.kt) | `evaluate(mode, connected, switching, overlayPermission)` 输出 `Issue`：`Switching` → `RuntimeUnavailable` → `OverlayPermissionMissing` → `None` | 步骤 1 的 `HomeOverviewPolicy` 沿用此判定顺序，不重写权限或引擎判断 |
| [MainViewModel.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/MainViewModel.kt) | `handleClickTab(BottomNavItem)` 仅切标签/双击滚顶，**不重置 `dashboardRangeFlow`**；`openPauseTab()` 切至知止并清空二级栈；`handleGkdUri` 保留公开键 `0/1/4/3` 及旧键 `2`（设置 → 应用列表） | 步骤 4 从首页「今日简报」进入分析时，须先调用 `updateDashboardRange(Range.Today)` 再切到 `BottomNavItem.Analytics`；直接点底栏「分析」仍保留上次范围 |

### 2.2 当前旧版首页入口清单（[ControlPage.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/ui/home/ControlPage.kt)）

当前 `ControlPage` 顶部到底部包含：

1. 顶栏左侧应用名 + 右侧「工作模式」图标按钮（`AuthA11yRoute`）。
2. 条件告警卡：`appOpsRestricted`（`AppOpsAllowRoute`）、`OverlayPermissionMissing`（系统悬浮窗设置）。
3. 「服务状态」开关卡（无障碍单向保护走 `HomeA11yServiceTogglePolicy`，自动化走 `guardShizukuContext` + `switchAutomatorService`）。
4. 「常驻通知」开关卡（`StatusService.requestStart` / 守护开启时禁止关闭）。
5. 「今日数据」2×2 指标大卡（点击进 `BottomNavItem.Analytics`，当前未强制切至今日）。
6. 「核心功能」2×2 格：使用申请（`UsageGuardRoute`）、专注模式（`FocusModeRoute`）、应用拦截（`AppBlockerRoute`）、网址拦截（`UrlBlockRoute`）。
7. 管理与日志分组列表：锁定与守护（`openPauseTab()`）、触发记录（`ActionLogRoute()`）、软件安装监测（`AppInstallMonitorRoute`）、条件性界面日志（`ActivityLogRoute`，仅 `ActivityService.isRunning`）。
8. 「规则与订阅」状态卡及「最近触发」快捷行（`AppConfigRoute(appId, focusLog)`）。

## 3. 新旧交互路径对照表

| 旧版首页入口 | 旧点击路径 | 新位置（重构后） | 新点击路径 | 删除旧入口前的前置条件与保留不变量 |
| --- | --- | --- | --- | --- |
| 顶栏工作模式图标 | 首页顶栏图标（1 步） | 首页顶栏「运行详情」胶囊按钮 | 首页顶栏「运行详情」（1 步） | 保留无障碍/Automation 模式切换、Shizuku 校验、受限设置与服务修复入口 |
| AppOps 受限告警、缺悬浮窗告警、服务状态开关卡 | 首页告警卡或服务开关（1 步） | 首页主状态卡唯一强调按钮 + 顶栏「运行详情」 | 主故障 1 步直达对应授权/修复；其余问题经「运行详情」查看（1–2 步） | 无障碍关闭仍只弹原有单按钮说明，禁止调用 `disableSelf()`；切换中按钮禁用防重复启动；主状态同时覆写 A11y 与 Automation 两种 owner |
| 常驻通知开关卡 | 首页大卡开关（1 步） | 设置页新增明确「常驻通知」开关 + 运行详情保留链接 | 设置 → 常驻通知（2 步） | 必须先在步骤 2 补齐设置页开关；复用 `StatusService.requestStart`；无障碍守护开启时禁止关闭 |
| 今日数据 4 张大卡 | 首页「详细分析」（1 步，但可能落到近 30 天） | 首页底部「今日简报」单行卡（含 3 项计数） | 首页「今日简报」→ 今日分析（1 步） | 点击先置 `Range.Today` 再切分析；普通底栏切分析保持原范围；失败不显示 0，提供原地「重试」 |
| 核心功能：专注模式 | 首页四格（1 步） | 首页就绪态唯一主按钮「打开专注模式」；异常/切换但专注进行中时保留次级入口「查看当前专注」；知止亦有入口 | 首页直接点击（1 步） | 首版仅进入 `FocusModeRoute`，不直接启动或绕过锁定；无可靠结束时间不显示倒计时 |
| 核心功能：使用申请、应用拦截、网址拦截 | 首页四格（1 步） | 知止页主区（`pauseControls.primary` / `other`）；首页日常态提供次级入口「管理规则 → 知止」 | 首页「管理规则 → 知止」或底栏「知止」→ 对应功能（2 步） | 四个路由均可达；测试验证使用申请增加 1 步是否造成明显查找困难 |
| 锁定与守护 | 首页列表行（切去知止，未定位锁定项） | 知止页「锁定与守护」分组与订阅行保护控件 | 底栏「知止」→ 对应锁定/守护/自动重开（2 步） | 不再把切去知止描述为直达锁定设置；规则锁定、每日关闭额度与自动重开保护不变；`play` 不暴露 `gkd` 专属守护 |
| 触发记录与最近触发 | 首页列表行（1 步） / 订阅卡底部最近触发（1 步） | 「运行详情」内保留「排查最近触发」（`ActionLogRoute()`）及有记录时的 `AppConfigRoute(appId, focusLog)` | 首页「运行详情」→ 排查最近触发（2 步） | 必须先在步骤 2 落地运行详情入口；空记录时仍可查全局触发历史；首页不暴露应用名、节点文本或规则内容 |
| 软件安装监测 | 首页列表行（1 步） | 复用知止页已有 `AppInstallMonitorCard` | 知止 → 软件安装监测（2 步） | 确认知止页入口可见且功能一致 |
| 界面日志（条件显示） | 首页列表行（1 步，仅服务运行中显示） | 保留设置 → 高级设置既有入口 | 设置 → 高级设置 → 界面日志（3 步） | 沿用既有权限、开关与可见条件，不主动开启采集 |
| 规则与订阅状态卡 | 首页底部卡片 | 归知止页订阅列表；异常提示可在「运行详情」引用 | 底栏「知止」（1 步） | 订阅更新、拖动排序、多选、受保护订阅及本地订阅去重逻辑不受影响 |

## 4. 六种步骤 0 Compose 预览说明

预览定义位于 [HomeOverviewPreview.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewPreview.kt)（全部使用 `widthDp = 360, heightDp = 800, locale = "zh"`、现有 `AppTheme` + `LiquidGlassScaffold` + 四标签底栏、纯合成数据与空回调），复用组件位于 [HomeOverviewComponents.kt](../../app/src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewComponents.kt)。

| 序号与预览名 | 状态色调 (`HomeOverviewStatusTone`) | 状态徽标与标题 | 唯一强调主按钮 | 次级信息 / 次级动作 | 今日简报 (`HomeTodayBriefingUiState`) |
| --- | --- | --- | --- | --- | --- |
| `1. 需要授权` (`HomeOverviewNeedsAuthorizationPreview`) | `ActionRequired`（`errorContainer`） | `需要授权` · `无障碍服务未连接` | `查看授权步骤`（启用） | 状态卡内条件提示条：`已有规则保留，服务恢复连接后继续生效` | `Hidden`（无可读结果时不显示，避免抢占授权焦点） |
| `2. 日常使用` (`HomeOverviewDailyUsePreview`) | `Ready`（克制主色 `primaryContainer`，**非绿灯**） | `条件就绪` · `运行条件已就绪` | `打开专注模式`（启用） | 次级卡：`管理规则 → 知止` | `Ready(2, 1, 3)`：`今日申请 2 次 · 取消 1 次 · 展示拦截 3 次 ›` |
| `3. 专注期间缺少悬浮窗` (`HomeOverviewFocusMissingOverlayPreview`) | `Attention`（高对比琥珀色） | `权限缺失` · `悬浮窗权限缺失` | `恢复悬浮窗权限`（启用） | 次级卡 2 项：`查看当前专注`、`查看其他问题` | `Ready(2, 1, 3)`（统计位于主按钮下方，不影响修复按钮位置） |
| `4. 运行模式切换中` (`HomeOverviewModeSwitchingPreview`) | `Switching`（中性灰 `surfaceContainerHighest`） | `切换中` · `正在切换运行模式` | `正在切换运行模式…`（**禁用**，防重复启动） | 次级卡 2 项：`查看当前专注`、`查看运行详情` | `Ready(1, 0, 2)`（可读数据保留在下方，不移动上方控件） |
| `5. 今日空数据` (`HomeOverviewEmptyDataPreview`) | `Ready`（克制主色） | `条件就绪` · `运行条件已就绪` | `打开专注模式`（启用） | 次级卡：`管理规则 → 知止` | `Ready(0, 0, 0, showEmptyHint = true)`：显示 `0 次` 并附本机无记录说明 |
| `6. 统计查询失败` (`HomeOverviewQueryFailedPreview`) | `Ready`（克制主色） | `条件就绪` · `运行条件已就绪` | `打开专注模式`（启用，完全不受统计失败阻塞） | 次级卡：`管理规则 → 知止` | `Error`：**不显示 0**，提示不可用并提供「重试」按钮 |

### 防布局跳动与视觉克制约束

- **固定阅读顺序**：从上到下恒定为「折叠大标题 → 主状态视觉单元（徽标 + 标题 + 说明 + 唯一主按钮 + 条件提示）→ 次级入口卡 → 今日简报卡」。无论今日简报处于 `Hidden`、`Loading`、`Ready` 还是 `Error`，主状态按钮与次级入口的纵向坐标均不发生位移，避免异步数据到达时按钮突然移到手指下方。
- **避免“绿灯承诺”**：`Ready` 态使用克制的 `primaryContainer` / `onPrimaryContainer` + `VerifiedUser` 图标，不使用亮绿色圆点或绿灯，防止用户误以为“已连接 = 所有规则一定生效”。
- **不单靠颜色传义**：全部 5 种状态色调均同时配文字徽标与语义图标。

## 5. 长文案、大字体与外观适配说明

- **360 × 800 dp 首屏目标**：1.0× 默认字体下，6 种预览均可在首屏完整显示状态徽标、状态标题、说明、唯一主按钮、次级入口与今日简报，且不被底栏遮挡。
- **200% 字体与英文长文案**：
  - 主状态卡内的徽标、标题、说明、主按钮文本、条件提示条均不设 `maxLines = 1`，允许自然换行；外层容器为可滚动 `verticalScroll`，200% 字体下允许滚动且不裁切关键信息。
  - 次级入口行（`HomeSecondaryActionRow`）的标题与副标题均不设单行截断，使用 `heightIn(min = 52.dp)` 随文本行数自然增高。
  - 今日简报（`HomeTodayBriefingCard`）计数字段采用等宽数字（`fontFeatureSettings = "tnum"`）且自然换行，英文长文案（`%1$d requests · %2$d cancelled · %3$d blocks shown`）与 200% 中文字体均可完整折行显示。
  - 顶栏胶囊按钮 `HomeRuntimeDetailsActionPill` 视觉上保持单行紧凑（`maxLines = 1, overflow = Ellipsis`），触控热区外包 `defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)`；后续步骤 6 需在真机 200% 英文环境下复核 `Runtime details` 在窄屏顶栏中的完整可读性。
- **触控目标与无障碍偏好**：
  - 所有可交互控件均保证至少 `48 dp` 高度（顶栏胶囊 `48 dp`、主按钮 `minHeight = 48.dp`、次级行 `minHeight = 52.dp`、今日简报卡 `minHeight = 56.dp`、错误态「重试」按钮 `minHeight = 48.dp`）。
  - 深色模式与降低透明度沿用 `AppTheme` 与 `LiquidGlassPalette`；`Attention` 琥珀色在浅色（`#7A4100` / `#FFF4E0`）和深色（`#FFD08A` / `#3A280A`）下均高于 WCAG AA 对比度标准。
  - 开启「减少动态效果」（`LocalLiquidGlassAccessibility.current.reduceMotion`）时，`Loading` 态自动以静态时钟图标替代旋转进度条。

## 6. TalkBack 阅读顺序与语义设计

按屏幕由上至下的焦点遍历顺序，不设置会打断用户的 `LiveRegion`：

1. **顶栏操作**：`运行详情` 按钮（`Role.Button`，`onClickLabel = "打开运行详情"`）。
   - *注*：预览顶栏仅在滚动折叠（`titleAlpha > 0.01f`）时挂载行内小标题，避免静止状态下与下方大标题产生两个重复的「首页」读屏节点；步骤 3 接入真实 `PerfTopAppBar` 时需同步复核这一行为。
2. **页面大标题**：`首页`（`LiquidGlassLargeTitle`）。
3. **主状态视觉单元（`HomeStatusHeroCard`）**：
   - `3a.` 状态徽标（合并节点，装饰图标 `contentDescription = null`，仅播报文字，如「需要授权」「条件就绪」「权限缺失」「切换中」）。
   - `3b.` 状态标题（带 `semantics { heading() }`，支持 TalkBack 按标题快速跳转，如「无障碍服务未连接」「运行条件已就绪」「悬浮窗权限缺失」「正在切换运行模式」）。
   - `3c.` 状态说明（完整自然句，不省略关键影响说明）。
   - `3d.` 唯一主按钮（`Role.Button`，启用态带精确 `onClickLabel`，如「打开授权步骤页面」「前往系统悬浮窗权限设置」；切换中禁用态附带 `stateDescription = "切换中暂不可操作"`，明确告知为何不可点）。
   - `3e.` 条件提示条（仅场景 1 出现，合并为单条只读说明，装饰图标无冗余朗读）。
4. **次级入口卡（`HomeSecondaryActionsCard`，有项时出现）**：
   - 每一行为独立合并按钮（`Role.Button`），依次播报标题 + 副标题 + 明确操作标签（如「管理规则 → 知止，在『知止』管理申请、拦截、锁定与订阅，点按两次以切换到知止管理规则」；场景 3 依次为「查看当前专注」「查看其他问题」；场景 4 依次为「查看当前专注」「查看运行详情」）。
5. **今日简报卡（`HomeTodayBriefingCard`，非 `Hidden` 时出现）**：
   - `Ready` 态：内层文本容器通过 `clearAndSetSemantics` 替换为无中点噪声的完整自然句（如「今日简报：今日申请 2 次，取消 1 次，展示拦截 3 次。」；空集时衔接本机无记录说明），外层可点击 `Card` 合并后以单个按钮呈现（`onClickLabel = "进入今日分析"`），避免重复朗读两遍。
   - `Loading` 态：合并为单条非交互提示「正在读取今日简报…」。
   - `Error` 态：先播报合并的不可用说明（「今日简报暂不可用，无法读取今日统计，不影响保护运行与上方操作。」），下一焦点为独立「重试」按钮（`Role.Button`，`onClickLabel = "重试加载今日简报"`）。
6. **底栏导航**：按「首页（已选中）→ 知止 → 分析 → 设置」顺序播报（`Role.Tab` + `selected` 状态，图标 `contentDescription = null`）。

## 7. 步骤 0 评审要点（供可用性测试使用）

按手册第 6、7 节，评审预览时请按以下顺序询问，先验证任务理解再讨论视觉细节：

1. **状态判断是否准确**：分别展示 6 张预览，请评审者先回答「现在能用吗？下一步应该点哪里？」，确认没有人把「运行条件已就绪」误解为「所有规则一定生效」，也没有人把「统计查询失败」误认为「今日 0 次」。
2. **核心任务一步/两步验证**：
   - 修复悬浮窗权限 → 是否第一眼点击「恢复悬浮窗权限」（1 步）且清楚「查看当前专注」与「查看其他问题」的去向。
   - 查找专注入口 → 日常态是否直接点击「打开专注模式」（1 步）；切换中能否看出主按钮不可重复启动且仍可查看当前专注。
   - 查看今日数据 → 是否能发现底部「今日简报」可点击进入今日分析（1 步）。
   - 定位最近误触规则 / 管理使用申请 → 核对「运行详情」（排查最近触发）与「管理规则 → 知止」（进入使用申请多 1 步）的命名是否直观、是否需要微调文案。
3. **下一步衔接**：步骤 0 评审通过后，再依次进入步骤 1（`HomeOverviewPolicy` 纯 Kotlin 契约与表驱动测试）和步骤 2（先补齐设置页常驻通知与运行详情入口），暂不在前置步骤完成前删除旧版 `ControlPage` 入口。
