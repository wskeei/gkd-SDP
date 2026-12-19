# SwipeGap

[English](README.en.md) · 中文

[![CI](https://github.com/wskeei/SwipeGap/actions/workflows/ci.yml/badge.svg)](https://github.com/wskeei/SwipeGap/actions/workflows/ci.yml)
[![Nightly](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml/badge.svg)](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml)
[![Latest release](https://img.shields.io/github/v/release/wskeei/SwipeGap?display_name=tag)](https://github.com/wskeei/SwipeGap/releases)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)

**SwipeGap** 是一个开源 Android 专注工具：保留你需要的应用，在下意识点开、继续刷之前，给自己留一点停顿。

> Keep the apps. Break the scroll.

底栏从左到右依次为「首页」「知止」「分析」「设置」。

首页优先显示当前运行条件和需要处理的问题。可从「运行详情」检查服务、切换工作模式或排查触发记录。常驻通知在「设置」中管理，规则、订阅和安装监测在「知止」中管理。点「今日简报」打开今天的分析，直接点底栏「分析」则保留上次范围。

[下载正式版 APK](https://github.com/wskeei/SwipeGap/releases/latest) · [反馈问题](https://github.com/wskeei/SwipeGap/issues)

[官方网站](https://wskeei.github.io/SwipeGap/) · [网站源码与预览说明](website/README.md)

## 设计理念

- **限制分心入口，不替你决定删掉哪个应用。** 用应用、应用组或网页规则，按需要管理访问范围。
- **让需要的使用有明确的开始和结束。** 可以设置专注时段，也可以为受控应用选一个使用时长，把“顺手点开”变成一次有意识的选择。
- **复盘不是打分。** 在设备上查看使用申请与拦截的节律，了解哪些时间和场景最容易打断专注，再调整规则。

## 主要功能

### 使用申请

对受控应用启用“申请后使用”的流程：

- 支持仅选中应用或全局生效。
- 支持严格模式和普通模式。
- 申请时需要选择标签、填写理由、选择时长。
- 普通模式下，提前离开后在有效期内可继续使用。离开期间到期，再次打开直接申请。持续使用至到期才显示超时提示。
- 标签按预设和创建时间稳定排序，“其他”始终固定在列表末尾；距离上次结束使用的秒级信息和历史节律图表位于申请表单顶部，间用比反馈紧邻申请时长。
- 记录每次申请的应用、标签、理由、时长、结束状态。
- 桌面小组件显示今日申请摘要，分析页可切换今日、近 7 天和近 30 天。
- 申请页显示“未使用间隔”：从上次实际结束使用到当前申请的本地统计；拦截页显示对应规则/目标的触发间隔。
- 申请页提供“间用比”反馈：`未使用间隔 ÷ 本次申请时长`，并同时显示近 24 小时、近 7 天、近 30 天平均值。
- 间隔图默认显示近 24 小时，可切换近 7 天或近 30 天；旧记录缺少可信结束时间时保持未知，不回填为 0。
- 公式会把间隔和申请时长自动换成同一秒、分钟或小时单位；有效样本不超过窗口上限时逐条显示，超过上限才聚合，并同时说明总记录、有效样本和图形点数量。

### 专注模式

通过专注会话和白名单限制临时访问：

- 支持手动或规则化的专注时段。
- 非白名单应用会被拦截覆盖层阻断。
- 支持锁定窗口，避免中途轻易关闭。

### 应用拦截

对指定应用或应用组建立时间规则：

- 按时间段拦截应用。命中时先请求回到桌面，再显示拦截提示。系统拒绝时可在提示页重试。
- 运行服务连接时，即使一直停留在同一个应用，允许时段结束或拦截时段开始也会重新判定。结束时间设为 23:59 时包含最后一分钟，例如每天允许 22:00–23:59，次日 00:00 起拦截。
- 申请和拦截窗口使用不透明背景覆盖系统允许的区域，输入框和按钮避开系统栏。Android 仍可在上层显示状态栏、导航栏或键盘。
- 支持应用组管理。
- 支持锁定与自动恢复相关策略。

### 软件安装监测

安装记录热力图按设备本地日期显示最近 90 天。每个应用在同一天内只计一次，卸载当天也计入。点选日期可查看安装和卸载时间，同一天重新安装会在明细中分开显示。

点击导出可通过系统分享面板发送 CSV。文件包含应用名称、包名和安装记录，请先确认接收方。

### URL 拦截

针对浏览器地址栏进行 URL 检测和阻断：

- 通过无障碍树读取支持浏览器的地址栏。
- 匹配 URL 规则后进行拦截或跳转。
- 到达拦截时段时会重新检查当前浏览器可见的地址栏。地址栏隐藏或无法读取时，需等浏览器再次提供可读内容。
- 支持浏览器配置和 URL 规则组。

### 拦截来源与触发记录

- 选择器拦截覆盖层会显示订阅、规则组和命中的 exact rule 名称/编号；应用和 URL 拦截显示对应的安全规则来源。
- 首页「运行详情」中的触发记录区分“动作已执行”和“命中后已拦截”。只有覆盖层真正挂载成功，选择器拦截才会写入后一种记录。
- 来源和统计只保存在本机，不新增保存 selector 文本、节点文本、实际 URL、URL pattern 或重复的申请理由。

### 数字自律复盘

- 复盘按“使用申请/拦截”主类型、今日/近 7 天/近 30 天范围组织。
- 使用申请默认查看间用比趋势，也可切换未使用间隔；拦截只查看拦截间隔。
- 分析只覆盖本机已记录的受管行为。成功申请、取消申请、实际展示的拦截分开计数。取消占比为取消数除以取消与成功申请之和。加载失败可原地重试。
- 累计授权时长按申请日归属，包含中途离开，多次授权重叠时分别累计。这个值不能推断前台停留时长。
- 选中柱图时段、申请应用或拦截目标可查看对应记录。先筛选再取最近 10 条。应用榜按应用 ID 区分，拦截榜按类型和目标区分。标签分母为标签出现总次数，结束原因分母为已结束申请数。
- 复盘趋势一次只聚焦一个指标：申请默认为间用比，可切换未使用间隔；每个范围显示本期平均、上一周期、差值、总记录、有效样本和图形点。
- 无效间隔、旧版未知结束时间和无效间用比保持为未知，不显示成 0；复盘文案不包含申请理由、URL、pattern、selector 或节点文本。

### 睡眠估计

在「分析 → 睡眠估计」查看近 7 天趋势，或修正入睡与醒来时间。自动估计默认关闭，开启后才开始记录，需要设备设有安全锁屏。它结合夜间息屏和清晨解锁后的持续或多次短时使用，不把只亮屏的闹钟或短暂夜醒当作起床。数据只保存在本机。没有足够信号的记录会留空，可手动补记。

### 自动重开

用于恢复被临时关闭的自律保护：

- 可恢复使用申请总开关。
- 可恢复规则或拦截相关状态。
- 可选择每 15 秒巡检或设置 1 至 240 分钟的间隔。更改间隔会重新计时，下一次修改需等待 72 小时。后台调度可能延迟。

### 无障碍权限守护

首页服务开关只支持开启和修复，关闭提示不提供设置快捷入口。仍可手动从 Android 系统设置管理权限。

在 gkd 版无障碍模式开启守护后，服务关闭时会显示倒计时，计划在第 15、25、30、33、35、36 分钟提醒。系统休眠或厂商冻结后台进程可能导致延迟，恢复运行时只补发最近一个已到期的提醒。第 36 分钟后，在亮屏解锁时每分钟复查常驻提醒和全屏提示，恢复授权后结束。守护依赖状态服务、通知和悬浮窗权限，无法在系统强行停止应用后自行运行。

### 选择器和订阅

用选择器描述页面和控件，用订阅组织规则。快照和触发记录可帮助排查规则是否匹配；进阶用法参见[SwipeGap 选择器指南](docs/guide.md#selectors)和[SwipeGap 订阅指南](docs/guide.md#subscriptions)。

在「设置 → 应用列表」打开 X，开启「X 视频-打开即退出」即可加入本地订阅。需要启用本地订阅和规则匹配。进入可上下滑动的沉浸式视频页时会自动返回，时间线内嵌视频仍可播放。

在「设置 → 应用列表 → 支付宝」可分别开启指数+、黄金、股票、基金的「打开即退出」规则。启用本地订阅和规则匹配后，进入对应频道首页会自动返回上一页。理财首页仍可使用。另可独立开启「股票与指数详情-打开即退出」，从搜索等入口进入股票或指数行情详情时自动返回上一页，搜索框和结果列表仍可使用。

在「设置 → 应用列表 → 拼多多」开启「多多视频-打开即退出」。启用本地订阅和规则匹配后，从底部进入多多视频会自动点击视频页的返回按钮。

在「设置 → 应用列表 → 淘宝」开启「淘宝视频-打开即退出」，并启用本地订阅和规则匹配。从底栏进入「视频」后会自动切回淘宝首页。底栏隐藏时会先执行返回以恢复底栏。

在「设置 → 应用列表 → 京东」开启「京东逛-打开即退出」。启用本地订阅和规则匹配后，从底栏进入「逛」会自动返回。

## 技术栈

- Kotlin
- Android / Jetpack Compose
- Compose Destinations
- Room
- Kotlinx Serialization
- Ktor
- Shizuku / hidden API stubs
- Kotlin Multiplatform `selector` 模块

主要模块：

- `app`：Android 主应用。
- `selector`：选择器解析与匹配逻辑。
- `hidden_api`：隐藏 API 编译桩。

## 构建

Windows PowerShell：

```powershell
.\gradlew.bat :app:assembleGkdDebug
.\gradlew.bat :app:testGkdDebugUnitTest
.\gradlew.bat :selector:jvmTest
```

Unix-like shell：

```bash
./gradlew :app:assembleGkdDebug
./gradlew :app:testGkdDebugUnitTest
./gradlew :selector:jvmTest
```

常用信息：

- `applicationId`: `io.github.wskeei.swipegap`
- `minSdk`: 26
- `compileSdk` / `targetSdk`: 37
- Debug 应用名：`SwipeGap`

Android 编译和 PR 质量检查以 [GitHub Actions](https://github.com/wskeei/SwipeGap/actions) 为准。正式版本和历史更新说明请查看 [Releases](https://github.com/wskeei/SwipeGap/releases)；`main` 上的 [Nightly 构建](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml)仅保留 7 天，是短期测试构建，不等同于稳定版。

版本号、更新说明和可验证安装包遵循 [`docs/releasing.md`](docs/releasing.md)。

## 开发说明

更详细的工程结构、运行时架构、Room/Store 数据模型和开发注意事项见：

[README_DEV.md](README_DEV.md)

如果你要改动无障碍运行时、自动重开、应用/URL 拦截或使用申请，请优先阅读 `README_DEV.md`，这些功能之间存在较多状态联动。

## 参与和反馈

- 使用问答、设备兼容性和想法： [Discussions](https://github.com/wskeei/SwipeGap/discussions)
- 可复现问题： [Issues](https://github.com/wskeei/SwipeGap/issues)
- 贡献代码： [CONTRIBUTING.md](CONTRIBUTING.md)
- 安全问题： [SECURITY.md](SECURITY.md)
- 隐私说明： [PRIVACY.md](PRIVACY.md)
- 上游同步边界： [UPSTREAM.md](UPSTREAM.md)
- 发布与恢复： [docs/releasing.md](docs/releasing.md) · [recovery runbook](docs/maintenance/recovery-runbook.md)

## 免责声明

本项目遵循 [GPL-3.0](LICENSE) 开源。

GPL-3.0 的使用、修改和再分发权利与义务以许可证正文为准。本项目不鼓励也不保证任何违反法律、绕过应用/系统安全策略或违反目标应用服务条款的用途。使用无障碍、悬浮窗、Shizuku 等能力时，请自行理解相关权限风险并遵守所在地区法律法规。

## 致谢

SwipeGap 使用源自 [GKD](https://github.com/gkd-kit/gkd) 的选择器、订阅和无障碍自动化组件。感谢上游维护者与贡献者。项目保留相应的版权声明与 GPL-3.0 许可。
