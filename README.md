# SwipeGap

[![CI](https://github.com/wskeei/SwipeGap/actions/workflows/ci.yml/badge.svg)](https://github.com/wskeei/SwipeGap/actions/workflows/ci.yml)
[![Nightly](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml/badge.svg)](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml)
[![Latest release](https://img.shields.io/github/v/release/wskeei/SwipeGap?display_name=tag)](https://github.com/wskeei/SwipeGap/releases)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)

**SwipeGap** 是一个开源 Android 专注工具：保留你需要的应用，在下意识点开、继续刷之前，给自己留一点停顿。

> Keep the apps. Break the scroll.

[下载正式版 APK](https://github.com/wskeei/SwipeGap/releases/latest) · [反馈问题](https://github.com/wskeei/SwipeGap/issues)

## 设计理念

- **限制分心入口，不替你决定删掉哪个应用。** 用应用、应用组、网页规则或可选的微信视频号预设，按需要管理访问范围。
- **让需要的使用有明确的开始和结束。** 可以设置专注时段，也可以为受控应用选一个使用时长，把“顺手点开”变成一次有意识的选择。
- **复盘不是打分。** 在设备上查看使用申请与拦截的节律，了解哪些时间和场景最容易打断专注，再调整规则。

## 主要功能

### 使用申请

对受控应用启用“申请后使用”的流程：

- 支持仅选中应用或全局生效。
- 支持严格模式和普通模式。
- 申请时需要选择标签、填写理由、选择时长。
- 标签按预设和创建时间稳定排序，“其他”始终固定在列表末尾；距离上次结束使用的秒级信息和历史节律图表位于申请表单顶部，间用比反馈紧邻申请时长。
- 记录每次申请的应用、标签、理由、时长、结束状态。
- 提供申请复盘页和桌面小组件，查看今日/近 7 天申请模式。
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

- 按时间段拦截应用。
- 支持应用组管理。
- 支持锁定与自动恢复相关策略。

### 软件安装监测

安装记录热力图按设备本地日期显示最近 90 天。每个应用在同一天内只计一次，卸载当天也计入。点选日期可查看安装和卸载时间，同一天重新安装会在明细中分开显示。

点击导出可通过系统分享面板发送 CSV。文件包含应用名称、包名和安装记录，请先确认接收方。

### 微信视频号自动屏蔽

在「应用 → 微信」开启「视频号-打开即退出」。首次开启会将预设加入本地订阅，之后可在同一处关闭或重新开启。已有同名同编号的规则会保留原配置。需要启用本地订阅、微信规则和自动化服务。

预设按微信视频号页面和控件匹配，自动返回首页的上一页、退出单条视频和作者主页，直播则点击关闭按钮。普通搜索结果中的“视频号”文字不会触发。微信 8.0.80 上验证过的入口包括发现页和搜索结果，微信更新后可能需要调整控件匹配。

### 微信知乎小程序自动退出

在「应用 → 微信」开启「知乎小程序-打开即退出」。此预设和视频号可分别开关，需要启用本地订阅、微信规则和自动化服务。

在微信 8.0.80 上，预设识别微信全局搜索中使用过的知乎小程序、首页下拉的「最近使用」及其「更多」列表。点击时核对入口布局、名称控件和完整名称，再确认两秒内紧接着打开的小程序窗口，点击该窗口的关闭按钮。入口仍可见，单独出现“知乎”文字不会触发。

**小程序专用搜索和漏拦复查**：如果仍停留在微信小程序，约 3 秒后检查首页结构，约 30 秒时再检查，之后约每 30 秒复查。仅在底栏、顶部导航及微信胶囊按钮符合特征时短暂打开微信菜单，同时核对小程序名称和运营主体，再收起菜单。仅当两项完全匹配且回到原窗口时才执行关闭。切换应用、停用预设或暂停匹配会停止复查。

菜单可能短暂可见。直接进入内容详情、微信控件变化、无法读取运营主体或未识别到前台窗口时仍可能放行。

### URL 拦截

针对浏览器地址栏进行 URL 检测和阻断：

- 通过无障碍树读取支持浏览器的地址栏。
- 匹配 URL 规则后进行拦截或跳转。
- 支持浏览器配置和 URL 规则组。

### 拦截来源与触发记录

- 选择器拦截覆盖层会显示订阅、规则组和命中的 exact rule 名称/编号；应用和 URL 拦截显示对应的安全规则来源。
- 首页“触发记录”区分“动作已执行”和“命中后已拦截”。只有覆盖层真正挂载成功，选择器拦截才会写入后一种记录。
- 来源和统计只保存在本机，不新增保存 selector 文本、节点文本、实际 URL、URL pattern 或重复的申请理由。

### 数字自律复盘

- 底部“分析”首先展示申请前平均未使用间隔及与上一周期的实际差值，没有有效样本时改看拦截间隔或事件记录。点按首屏卡片可在有样本的指标间切换，并同步下方趋势。立体环的角度不代表分数或达成率。
- 柱状图默认选中拦截次数最高的区间；没有拦截时看使用申请。点击或横向拖动查看具体次数。今日分时段、近 7 天逐日、近 30 天每 5 天一组。可从右上角进入“完整复盘”。
- 调试版（debug）在当前范围无记录时提供“查看示例”，可用虚构数据体验分析页。示例只在内存中生成，点“返回我的记录”退出；正式版不包含示例。

- 复盘按“使用申请/拦截”主类型、今日/近 7 天/近 30 天范围组织。
- 使用申请默认查看间用比趋势，也可切换未使用间隔；拦截只查看拦截间隔。
- 页面依次展示数据概览、单指标趋势、应用/标签/结束状态或拦截目标分布、最近 10 条明细，并在每个图表中提供文字明细和覆盖率。
- 复盘趋势一次只聚焦一个指标：申请默认为间用比，可切换未使用间隔；每个范围显示本期平均、上一周期、差值、总记录、有效样本和图形点。
- 无效间隔、旧版未知结束时间和无效间用比保持为未知，不显示成 0；复盘文案不包含申请理由、URL、pattern、selector 或节点文本。

### 自动重开

用于恢复被临时关闭的自律保护：

- 可恢复使用申请总开关。
- 可恢复规则或拦截相关状态。
- 适合避免“只关一下”变成长期失效。

### 选择器和订阅

用选择器描述页面和控件，用订阅组织规则。快照和触发记录可帮助排查规则是否匹配；进阶用法参见[SwipeGap 选择器指南](docs/guide.md#selectors)和[SwipeGap 订阅指南](docs/guide.md#subscriptions)。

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
