# SwipeGap Liquid Glass 后续演进与补全路线图

- **分支**：`codex/liquid-glass`
- **基线提交**：`39801a06`（`feat(ui): adopt Apple Liquid Glass design language`）
- **对标规范**：Apple Human Interface Guidelines — Liquid Glass（iOS 26 / macOS Tahoe）
- **目的**：梳理 Phase 1 落地后距离完整、细腻、贴近官方质感的 Liquid Glass 设计语言之间仍然缺失的光学能力、动效物理、控件补全、二级页面适配、系统覆层改造与细节微调清单，作为后续分阶段迭代的验收基线。

---

## 1. 当前基线（Phase 1 已完成）

当前分支已搭建起 Liquid Glass 的第一版骨架，且已通过单元测试、`gkd`/`play` 双渠道编译、Android Lint 与真机安装：

- **设计系统核心**（`app/src/main/kotlin/io/github/wskeei/swipegap/ui/style/`）
  - `LiquidGlassGeometry.kt`：胶囊、同心圆角（`innerRadius = max(outerRadius - inset, minRadius)`）与固定圆角体系。
  - `LiquidGlassPolicy.kt`：无“玻璃叠玻璃”约束、降低透明度（Reduce Transparency）、减弱动态效果（Reduce Motion）、WCAG $\ge 4.5:1$ 对比度校验。
  - `LiquidGlassTokens.kt` / `Theme.kt`：Apple 系统浅/深色分组画布与语义色、排版层级、动态配色融合策略。
  - `LiquidGlassMaterial.kt`：Android 13+（API 33+）AGSL 表面半月面/边缘高光着色器 + API 26–32 多层渐变高光降级、顶部/底部 `Scroll-Edge` 羽化遮罩、`LiquidGlassContainer` 与圆形玻璃按钮。
- **核心导航与共享控件**
  - `HomePage` 底部悬浮胶囊 Tab Bar 与滑移选中透镜。
  - `PerfTopAppBar` 透明顶栏 + 圆形悬浮玻璃图标按钮 + 顶部羽化层。
  - `PerfSwitch` 胶囊开关、`LiquidGlassSegmentedControl` 滑移分段控件、`AnimationFloatingActionButton` 玻璃悬浮球。
  - `BuildDialog`、`SubsSheet`、`TextMenu` 基础圆角与玻璃底色，`SubsItemCard`、`RuleGroupCard`、`LiquidGlassGroupedSection` 内容层卡片规范。
- **主页面初版重构**
  - 5 个一级 Tab 页（`ControlPage`、`AnalyticsPage`、`SettingsPage`、`SubsManagePage`、`AppListPage`），并在「设置 -> 外观」新增「降低透明度」开关。

---

## 2. 核心差距总览

真机体验中，当前版本“方向成立、层次清晰”，但距离 Apple 官方 Liquid Glass 仍有 5 类明显差距：

1. **光学真实感不足**：目前玻璃仅在自身表面绘制半透明渐变 + 解析高光，**尚未实时采样并模糊/折射背后的真实滚动内容**，因此透视感偏“亚克力卡片”，还不够像“流动透镜”。
2. **物理动效尚未成体系**：缺少 iOS 26 标志性的**拖动跟手形变（Stretch/Squish）、滚动自动收缩 Tab Bar、开关拖拽滑动、菜单源点形变展开、视差弹簧页面转场**以及细腻的触觉反馈（Haptics）。
3. **组件覆盖不全**：全应用仍有大量散落的原生 Material 3 `AlertDialog`、`ModalBottomSheet`、`DropdownMenu`、`FilterChip`、`Button`、`OutlinedTextField`、`Checkbox`、`PullToRefresh` 等未统一到 Liquid Glass。
4. **二级页面与系统覆层未覆盖**：30+ 个二级页面和 8 个系统级 `ComposeView` 悬浮覆层（使用申请、倒计时条、拦截屏等）尚未系统性改造。
5. **细节打磨（Craft）待补齐**：如选中/未选中图标实心切换、横屏/大屏 Tab Bar 宽度上限、大标题折叠、顶栏多按钮胶囊编组、120Hz 滚动性能预算控制等。

---

## 3. 未完成项与详细改造清单

### 模块 A：真正的光学与模糊渲染标准（P0 · 决定“像不像真液态玻璃”）

Apple 官方 Liquid Glass 的核心光学配方**不是单纯的高斯模糊**（纯模糊会让背景发灰发闷），而是四层联动：**实时背景模糊（Backdrop Blur）+ 色彩饱和度增益（Vibrancy / Saturation Boost）+ 凸透镜边缘折射与微色散（Lensing & Dispersion）+ 动态亮度自适应与镜面高光（Adaptive Luminosity & Specular Rim）**。

#### A.1 待补全的核心光学与模糊任务

| 编号 | 改造项 | 当前状态 | 目标效果与技术方案 | 涉及文件 |
| --- | --- | --- | --- | --- |
| A1 | **实时背景高斯模糊采样（Real Backdrop Blur）** | 仅绘制半透明渐变色，未模糊后方真实像素 | 在 `HomePage`、二级页及需要浮层的根容器建立离屏 `GraphicsLayer` 背景捕获层（仅捕获底层内容层，避免自递归），按浮层区域裁剪并降采样（0.35x–0.5x）后施加 Android 12+ `RenderEffect.createBlurEffect`（`TileMode.CLAMP` / `MIRROR` 防边缘黑边），使底层列表、图标与图表色彩在玻璃后真实柔化弥散 | `LiquidGlassMaterial.kt`, `HomePage.kt`, `PerfTopAppBar.kt` |
| A2 | **色彩饱和度增益（Vibrancy / Saturation Boost）** | 无饱和度提升，背景穿透偏灰 | 对模糊后的背景像素串联 `ColorMatrixColorFilter` 或在 AGSL 中做饱和度提升（浅色模式 `1.45x–1.75x`，深色模式 `1.35x–1.60x`），还原 Apple 玻璃通透鲜活、不发灰发脏的光学观感 | `LiquidGlassMaterial.kt` |
| A3 | **AGSL 真实透镜折射与微色散（Refraction & Chromatic Dispersion）** | AGSL 仅做无背景输入的解析高光 | 在 API 33+ 将模糊并提饱和后的背景纹理作为 `uniform shader uBackdrop` 传入 `RuntimeShader`：沿胶囊/圆角 SDF 法线方向对边缘 `8dp–14dp` 半月区做凸透镜 UV 折射弯曲，并在外缘高光带施加极克制的 RGB 通道微色散（$\le 1.5\text{px}$，避免廉价彩虹边） | `LiquidGlassMaterial.kt` |
| A4 | **真正的渐进式滚动边缘模糊（Progressive Blur Scroll-Edge）** | `LiquidGlassScrollEdge` 当前为纯色线性渐变遮罩 | 顶部状态栏/顶栏与底部悬浮 Tab Bar 后方升级为真正的**渐进式模糊（Progressive Blur）**：模糊半径沿垂直方向从内容侧 `0dp` 连续递增至边缘侧 `16dp–20dp`（API 33+ 可用 AGSL 多级 mip/双层模糊权重插值实现，API 31–32 可用带垂直 Alpha 蒙版的模糊层近似），彻底消除生硬的渐变色带感 | `LiquidGlassMaterial.kt`, `PerfTopAppBar.kt`, `HomePage.kt` |
| A5 | **动态背景亮度自适应（Adaptive Luminosity）** | 玻璃透明度与高光强度仅按浅/深色主题静态固定 | 根据玻璃后方局部亮度均值微调底膜不透明度与前景色阶，确保鲜艳图表或图片滑过玻璃下方时，文字与图标始终满足 WCAG $\ge 4.5:1$ 对比度 | `LiquidGlassMaterial.kt`, `LiquidGlassPolicy.kt` |
| A6 | **弹窗 / 抽屉 / 跨窗口系统级模糊（Modal & Cross-Window Blur）** | 仅使用半透明暗幕 + 实体色底 | 应用内 Dialog/Sheet 背景采用轻微背景失焦（`8dp–12dp`）+ 柔和暗幕；系统级悬浮覆层（OverlayService）在 Android 12+ 探测 `windowManager.isCrossWindowBlurEnabled` 并按标准启用 `FLAG_BLUR_BEHIND` + `blurBehindRadius` | `LiquidGlassOverlays.kt`, `service/*OverlayService.kt` |
| A7 | **低功耗姿态微光（可选 Specular Tilt）** | 无 | 可选接入低频节电的加速度/陀螺仪倾角（$\le 30\text{Hz}$，仅前台活跃且非 `Reduce Motion` / 非省电模式时启用），让顶栏与底栏的高光入射角随手机轻微晃动产生细腻流光，同时提供开关或自动降级 | `LiquidGlassMaterial.kt`, `Theme.kt` |

#### A.2 分层模糊与光学参数标准（对齐 Apple HIG）

| 界面层级 | 玻璃变体 | 建议模糊半径（Blur Radius） | 饱和度增益（Saturation） | 边缘折射区 | 降级策略（API < 31 / 降低透明度 / 省电） |
| --- | --- | --- | --- | --- | --- |
| **底部悬浮 Tab Bar** | `Regular` | `20dp–24dp` | 浅 `1.65x` / 深 `1.50x` | 胶囊边缘 `10dp` 轻折射 | 降级为高对比度不透明胶囊 + 细描边 |
| **顶栏圆形/胶囊按钮组** | `Regular` / `Clear` | `16dp–20dp` | 浅 `1.55x` / 深 `1.45x` | 边缘 `8dp` 轻折射 | 降级为不透明胶囊 + 细描边 |
| **顶部/底部 Scroll-Edge** | `Progressive` | `0dp → 18dp` 渐进 | `1.15x–1.25x` | 无折射，仅柔和过渡 | 回退为纯背景色三段羽化渐变 |
| **弹窗 / 菜单 / BottomSheet** | `Regular`（厚膜） | `24dp–30dp`（背后轻模糊 `8dp–12dp`） | 浅 `1.45x` / 深 `1.35x` | 顶部/四角极轻折射 | 降级为高对比度不透明弹窗 + 标准暗幕 |
| **系统覆层（OverlayService）** | 系统 `blurBehind` + `Regular` | `blurBehindRadius = 24px–48px`（按密度换算） | 由系统窗口合成控制 | 卡片表面解析高光 | 监听 `CrossWindowBlurEnabledListener`，关闭时回退安全不透明底色；`FLAG_SECURE` 永不移除 |
| **内容层卡片 / 列表 / 图表** | **禁止使用模糊** | `0dp`（严格不模糊） | `1.0x` | 无 | 保持纯净不透明分组卡片，遵守“内容优先、不叠玻璃” |

#### A.3 Android 分级兼容与性能红线

- **API 33+（Android 13+）**：`GraphicsLayer` 离屏捕获（降采样 `0.5x`）+ `RenderEffect.createBlurEffect` + AGSL `RuntimeShader`（饱和度增益 + 凸透镜边缘折射 + Fresnel 高光）。
- **API 31–32（Android 12/12L）**：`GraphicsLayer` 离屏捕获 + `RenderEffect.createChainEffect(blurEffect, saturationColorFilterEffect)` + Compose 多层高光描边。
- **API 26–30（Android 8–11）**：不强行做高开销 CPU 模糊，保持当前的高质感多层半透明玻璃材质 + 顶部高光渐变 + 细描边，确保零崩溃与流畅帧率。
- **性能与无障碍硬约束**：
  - 仅模糊浮层自身边界（Bounding Box + 外扩 `blurRadius` 防黑边），**禁止对全屏未裁剪视图重复施加多次重模糊**。
  - 当 `SettingsStore.reduceTransparency == true` 或系统进入省电模式 / `CrossWindowBlur` 被 OEM 关闭时，直接跳过离屏模糊与 AGSL 背景采样，零多余 GPU 开销。

---

### 模块 B：动效与物理交互体系（P0 · 决定“手感和灵动度”）

| 编号 | 动效/交互项 | 当前状态 | Apple Liquid Glass 目标表现 | 涉及文件 |
| --- | --- | --- | --- | --- |
| B1 | **统一弹簧物理参数表（`LiquidGlassMotion`）** | 各组件硬编码 `spring` / `tween` 参数 | 抽离统一的 `LiquidGlassMotion`：区分 Snappy（开关/点击）、Fluid（透镜滑移/形变）、Gentle（弹窗/卡片展开）、Page（路由切换），并全部统一接入 `LocalLiquidGlassAccessibility.current.reduceMotion` 降级 | 新增 `ui/style/LiquidGlassMotion.kt` |
| B2 | **底部 Tab Bar 滚动自动收缩/展开（Scroll-Aware Minimization）** | 固定高度常驻 | 监听当前页面滚动方向与位移：用户向下浏览长列表时，底部玻璃胶囊平滑弹性缩小/略微下沉释放视野；向上回滚或到达顶部/底部时弹性复原（可结合当前 Tab 独立滚动状态） | `HomePage.kt`, `ScaffoldExt.kt`, 5 个主 Tab 页 |
| B3 | **Tab Bar 横向手势拖拽滑镜（Drag-to-Scrub + Gel Stretch）** | 仅支持点击切换 | 支持手指按住底部胶囊左右滑动：玻璃透镜实时跟手移动、在速度较快时产生横向果冻拉伸与轻微放大（约 `1.06x`），经过每个 Tab 中心点触发轻触觉反馈（`HapticFeedbackType.TextHandleMove` / `SegmentTick`），松手后弹性吸附 | `HomePage.kt` |
| B4 | **页面路由转场重构（iOS Parallax Spring + 预测性返回）** | `MainActivity.kt` 为生硬匀速 `slideInHorizontally` / `slideOutHorizontally` | 改为 Apple 临界阻尼弹簧转场：新页面 100% 弹性推入，旧页面仅做 25%–30% 视差左移 + 轻度半透明压暗（`scrim`）；完善 `predictivePopTransitionSpec` 使 Android 侧滑返回跟手、丝滑、带边缘柔和阴影 | `MainActivity.kt` |
| B5 | **`PerfSwitch` 支持拖拽跟手与触觉反馈** | 仅支持 `toggleable` 点击，不支持手指左右滑动 | 增加水平拖动手势（`detectHorizontalDragGestures`），拖拽过程中滑块实时拉长、按进度渐变轨道色、过半阈值触发轻震动反馈、松手弹性回弹，且不破坏父级 `Card` 点击与 `onCheckedChange == null` 透传 | `PerfSwitch.kt` |
| B6 | **分段控件手势拖拽与透镜放大** | `LiquidGlassSegmentedControl` 仅支持点击 | 支持按住选中胶囊左右拖拽切换，拖拽中透镜轻微上浮并增亮高光边缘，经过分界线触发触觉反馈 | `LiquidGlassSegmentedControl.kt` |
| B7 | **菜单 / 弹窗 / 底部抽屉的形变与源点展开（Morphing）** | 原生 Material 3 弹出，略显生硬 | 统一弹出动效：`DropdownMenu` 靠近触发按钮做 `TransformOrigin` 弹性缩放展开；`AlertDialog` 使用果冻弹簧入场 + 背景轻模糊暗幕；`ModalBottomSheet` 拖拽跟手回弹 + 顶部极简胶囊拉手随拖拽拉长 | `LiquidGlassOverlays.kt`（新建）, `DialogOptions.kt`, `SubsSheet.kt`, `TextMenu.kt` |
| B8 | **顶栏上下文切换形变（如多选模式 / 搜索栏展开）** | `SubsManagePage` 多选、`AppListPage` 搜索栏为简单切换 | 搜索图标点击后平滑拉伸展开为胶囊玻璃搜索框；多选模式工具栏以玻璃胶囊整体滑入/融合，避免突兀闪切 | `AppListPage.kt`, `SubsManagePage.kt`, `AppBarTextField.kt` |
| B9 | **触觉反馈分级体系（Haptics）** | 基本缺失 | 在 Tab 切换、开关翻折、分段选择、长按进多选、危险确认、锁定时拒绝操作等节点增加克制的系统触觉反馈，并遵循系统震动偏好 | `LiquidGlassMotion.kt` 及各交互控件 |

---

### 模块 C：组件库补全（P1 · 消除残留的 Material 3 割裂感）

目前仓库内仍有 30+ 处直接调用原生 Material 3 组件，需封装统一 Liquid Glass 替代组件并逐步替换：

1. **弹窗与抽屉统一封装**
   - `LiquidGlassAlertDialog`：统一圆角（`28.dp`）、液态玻璃底色、高光描边、胶囊主操作按钮与克制次按钮（目前 `AppBlockerPage`、`FocusModePage`、`UrlBlockerComponents`、`BlockerDialogs`、`AppInstallMonitorPage`、`A11yEventLogPage`、`MainActivity` 等处仍有 20+ 个原生 `AlertDialog`）。
   - `LiquidGlassModalBottomSheet`：统一顶部圆角（`32.dp`）、顶部极简胶囊拖拽条（`36.dp × 5.dp`）、玻璃底色与顶部细高光边（目前 `AppBlockerPage`、`FocusModePage`、`UrlBlockerComponents`、`BlockerDialogs`、`SubsSheet` 等处有 10+ 个 `ModalBottomSheet`）。
   - `LiquidGlassDropdownMenu`：统一胶囊菜单项高亮、选中勾号、圆角（`20.dp`）与玻璃容器（覆盖 `MenuExt.kt` 及所有列表页排序/筛选菜单）。
2. **基础输入与选择控件**
   - `LiquidGlassButton` / `LiquidGlassTonalButton` / `LiquidGlassDestructiveButton`：胶囊形状 + 按压果冻缩放 + 语义色克制着色（蓝/红/中性灰）。
   - `LiquidGlassChip`：替换时间模板、筛选标签等处的原生 `FilterChip` / `AssistChip`。
   - `LiquidGlassTextField` & 胶囊 `AppBarTextField`：柔和填充底色、聚焦态细腻主色边框、清除按钮胶囊化（替换 `CustomOutlinedTextField` 的硬朗 Material 外框）。
   - `PerfCheckbox`、`TriStateSwitch`、`InnerDisableSwitch`：圆角与填充色对齐 Apple 圆形复选框 / 胶囊三态开关风格。
   - `LiquidGlassBottomAppBar`：替代 `SettingsPage` 中 `BlockA11yDialog` 等处使用的原生 `BottomAppBar`，改为底部悬浮玻璃动作栏。
   - `PullToRefreshBox` 刷新指示器：定制清爽极简的玻璃圆形刷新胶囊，避免 Material 3 默认厚重指示器。
3. **顶栏胶囊编组（Grouped Glass Toolbar Pills）**
   - Apple iOS 26 中，顶栏若有 2–3 个并列操作按钮（如“搜索 + 排序 + 更多”），通常合并在**同一个连续玻璃胶囊**中（内部用轻间距或细分隔区分），而不是多个分离的圆形气泡互相拥挤。可新增 `LiquidGlassActionCluster` 容器统一收口顶栏 `actions`。

---

### 模块 D：二级页面全量适配清单（P1）

Phase 1 仅重构了 5 个一级 Tab，以下二级页面目前只继承了基础主题色与顶栏，页面内部的卡片层级、分段控件、底部留白、弹窗/抽屉与列表分组仍偏 Material 3：

- **数字自律核心页面（高优先级，用户最常访问）**
  - `FocusLockPage.kt`（数字自律总控：分组卡片、锁定状态徽章、倒计时卡片、无障碍守护卡片、自动重开配置抽屉）
  - `UsageGuardPage.kt`（使用申请配置：范围分段控件、时长胶囊芯片、受保护应用分组列表）
  - `UsageGuardReviewPage.kt`（完整复盘页：统一分段控件、图表卡片边框、空态与明细展开）
  - `FocusModePage.kt` / `AppBlockerPage.kt` / `UrlBlockPage.kt` / `UrlBlockerComponents.kt` / `BlockerDialogs.kt`（规则卡片统一为 `LiquidGlassGroupedCard` / `Tile`，所有编辑器 `ModalBottomSheet` 与确认 `AlertDialog` 升级）
  - `AppInstallMonitorPage.kt`（热力图卡片与记录列表分组化）
- **订阅与规则详情页面**
  - `SubsAppListPage.kt`、`SubsAppGroupListPage.kt`、`SubsCategoryPage.kt`、`SubsCategoryGroupPage.kt`、`SubsGlobalGroupListPage.kt`、`SubsGlobalGroupExcludePage.kt`、`AppConfigPage.kt`、`UpsertRuleGroupPage.kt`、`SlowGroupPage.kt`、`RuleGroupDialog.kt`
- **日志、授权与辅助页面**
  - `AuthA11yPage.kt`（工作模式与授权向导：步骤卡片、权限状态胶囊）
  - `ActionLogPage.kt`、`ActivityLogPage.kt`、`A11yEventLogPage.kt`
  - `AdvancedPage.kt`、`AboutPage.kt`、`SnapshotPage.kt`、`CrashReportPage.kt`
  - `BlockA11yAppListPage.kt`、`A11yScopeAppListPage.kt`、`EditBlockAppListPage.kt`、`AppOpsAllowPage.kt`

---

### 模块 E：系统悬浮窗 / 覆层（8 个 OverlayService）改造（P2 · 高风险区）

全项目 8 个系统覆层均基于 `ComposeView`，非常适合进一步统一为 Liquid Glass 风格，但必须严格遵守 `AGENTS.md` 中的高风险运行时不变量：

1. **适合引入系统级真模糊的覆层**
   - `UsageGuardRequestOverlayService`（使用申请浮层）、`AppBlockerOverlayService`、`FocusOverlayService`、`InterceptOverlayService`、`UsageGuardTimeoutOverlayService`、`AccessibilityGuardOverlayService`：
     - 在 Android 12+（`AndroidTarget.S`）支持窗口背后模糊的设备上，可评估启用 `WindowManager.LayoutParams.FLAG_BLUR_BEHIND` + `blurBehindRadius`（配合 `windowManager.isCrossWindowBlurEnabled` 运行时能力探测与回调，不支持或「降低透明度」开启时自动回退高对比度半透明/不透明遮罩）。
     - 覆层主卡片使用 `LiquidGlassShapes.Dialog` / `Card`、胶囊按钮、柔和留白与清晰层次。
2. **使用中悬浮倒计时条（`UsageGuardCountdownOverlayService`）**
   - 极简紧凑胶囊玻璃条（贴合 iOS Dynamic Island / Liquid Glass 悬浮胶囊语言），清晰呈现剩余时长与活动理由。
3. **不可突破的红线与约束**
   - 含倒计时与申请理由的悬浮窗**必须继续保留 `FLAG_SECURE`**。
   - **禁止**改动 `SelfControlOverlayLauncher` 启停边界、`WindowManager.addView` 成功后再写入展示历史与冷却的规则、以及 HOME/BACK 系统导航桥接逻辑。
   - 秒级倒计时不得设置持续打断 TalkBack 的 live region。
   - 窗口模糊在部分国产 OEM（如小米/OPPO/vivo 省电或游戏模式）可能被系统动态关闭，必须监听 `CrossWindowBlurEnabledListener` 并保证降级态依然清晰可读。

---

### 模块 F：细节微调与体验打磨清单（P2 · Craft & Polish）

1. **图标体系精细化**
   - **选中态实心切换**：目前底部 Tab（首页/分析/订阅/应用/设置）选中与未选中是同一个 Outlined 图标；按 Apple HIG 应为选中态提供 Filled 实心图标，未选中态使用轻量线框图标，提升一眼可辨度。
   - 统一图标视觉字重与尺寸（顶栏 `22.dp`、Tab `22.dp`、卡片内徽标 `18.dp–20.dp`）。
2. **大标题折叠（Large Navigation Title）**
   - 一级页面（首页、分析、订阅、应用、设置）顶部在静止态可采用 Apple 标志性的左对齐大标题（`displaySmall` / `headlineLarge` Bold），向上滚动后平滑收缩过渡为顶栏内联小标题（`titleMedium` SemiBold），层次感会显著跃升。
3. **横屏 / 平板 / 折叠屏适配**
   - 底部悬浮 `LiquidGlassFloatingTabBar` 应增加 `widthIn(max = 420.dp)` 并水平居中，避免横屏或平板上被拉成极长的胶囊条。
   - 主页面内容容器在大屏增加最大阅读宽度约束（如 `widthIn(max = 680.dp)` 居中），防止卡片在平板上过度拉伸。
4. **卡片与排版微调**
   - 统一所有卡片的微阴影/边框对比度（浅色模式下 `#FFFFFF` 卡片在 `#F2F2F7` 画布上本身已有清晰对比，描边控制在极细的 `0.5.dp` `alpha 0.06–0.08` 即可，避免显脏）。
   - `HomeSwitchCard` 开启态的 `primaryContainer` 叠加建议更克制（或改用左侧主色图标徽章 + 右侧 Apple 绿开关体现状态），避免大面积蓝色块破坏 Liquid Glass 整体的通透素净感。
   - 卡片内数字统一 `fontFeatureSettings = "tnum"`，中文与数字/单位之间保留一致的微间距。
   - 底部 `Scroll-Edge` 高度与手势导航条（全面屏小白条）叠加区域精确对齐 `WindowInsets.navigationBars`，防止在三键导航与手势导航机型上出现多余留白或贴底太紧。
5. **图表细节（`AnalyticsCharts.kt`）**
   - 折线图/柱状图交互选中时的提示条改为浮动玻璃小气泡（`LiquidGlassContainer` 小胶囊），并配合触觉反馈滑动查看节点。
6. **性能与功耗预算**
   - 引入真实背景模糊后，务必限制离屏模糊采样分辨率（最大 0.5x），且在低端机 / 省电模式 / `Reduce Transparency` 下自动关闭实时模糊与 AGSL 重采样，保证 60/120Hz 列表滑动不掉帧。
   - 为 `LiquidGlassMaterial`、`LiquidGlassMotion` 的关键纯 Kotlin 决策逻辑（模糊降级、滚动收缩阈值、大屏宽度计算、触觉/动效开关）持续补充 JVM 单元测试。

---

## 4. 建议的分阶段执行顺序

| 阶段 | 聚焦目标 | 产出与可感知变化 |
| --- | --- | --- |
| **Phase 2（光学模糊 + 核心动效）** | A1/A2/A3/A4（真实背景高斯模糊 + 饱和度增益 + AGSL 边缘折射 + 渐进式滚动边缘模糊）+ B1/B2/B3/B4/B5（统一弹簧、Tab 滚动收缩与拖拽滑镜、页面视差弹簧转场、开关拖拽与触觉） | **质感跃迁最大的一步**：真正拥有“像 iOS 26 一样通透、不发灰、流动跟手”的液态玻璃与模糊手感 |
| **Phase 3（细节打磨 + 组件统一）** | F1–F4（选中实心图标、大标题折叠、横屏最大宽度、卡片配色微调）+ C1–C3（统一弹窗/抽屉/菜单/按钮/输入框/顶栏胶囊编组） | 消除全 App 内新旧 Material 3 混搭的割裂感，界面高度一致 |
| **Phase 4（全量二级页面适配）** | 模块 D 所有自律核心页、订阅规则页、日志与设置子页 | 从首页点进任意子页面都保持同一套 Liquid Glass 分组语言 |
| **Phase 5（系统覆层 + 真机性能回归）** | 模块 E（8 个 OverlayService 改造 + Android 12+ 窗口模糊与 `FLAG_SECURE` 回归）+ 120Hz 帧率/功耗实测 | 应用内外全链路统一，形成可发布质量 |

---

## 5. 真机验收检查项（每阶段迭代后复核）

- [ ] **浅色 / 深色 / 动态配色开关**：三套组合下文字对比度清晰、无偏黄/偏灰脏底色。
- [ ] **无障碍开关**：开启「设置 -> 外观 -> 降低透明度」后浮层立即变为高对比度不透明材质；开启系统「移除动画」后所有弹性拉伸与缩放立即关闭；TalkBack 朗读所有 Tab、开关、分段控件与图表文字替代正常。
- [ ] **滚动穿透与手势**：5 个主 Tab 滑到底部时最后一项不被悬浮胶囊遮挡；三键导航与手势导航小白条间距正常；侧滑返回手势跟手无闪烁。
- [ ] **多系统版本降级**：Android 13+（AGSL 折射）、Android 12（RenderEffect 模糊）、Android 8–11（静态多层高光）均无崩溃或黑块。
- [ ] **性能与功耗**：长列表（应用列表/规则列表/分析页）快速滑动流畅无明显掉帧，开启 GPU 过度绘制检查无大面积深红。
- [ ] **运行时不变量回归**：首页无障碍单向开关保护、规则锁定、自动重开、悬浮窗 `FLAG_SECURE` 及 `gkd`/`play` 双渠道构建全部不受影响。
