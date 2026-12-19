# 首页重构验收记录

开发基线为 `5856b4ce` 加工作区的分析修复。手册指定的 Gemini Neno 在本机列表中不存在，负责人确认采用 agy 的 Gemini Neon (High)，模型 ID 为 `gemini-4-neon-high`，思考强度为 `high`。前端由该模型执行，纯策略、数据流、DAO、对应 JVM 测试和验证由 Codex 负责。仅使用合成记录。

## 路径与回归矩阵

| 原入口 | 当前位置 | 设备验收 |
| --- | --- | --- |
| 服务开关、模式、权限 | 首页主操作及运行详情 | 检查无障碍开启、故障修复、按应用暂停和单按钮关闭说明。覆盖 Automation 有无授权、按作用范围切换和切换期间重复点击 |
| 常驻通知 | 设置 | 拒绝权限、服务启动失败、守护开启时尝试关闭。核对锁定和自动重开不变 |
| 四个功能格、锁定 | 知止 | 申请、专注、应用和网址规则均可编辑。核对关闭额度、锁定、手动和定时专注 |
| 订阅与安装历史 | 知止的订阅区与安装监测 | 更新、排序、多选、受保护订阅和安装历史可见性 |
| 界面记录 | 设置的高级页面 | 沿用原显示条件，不自动启用采集 |
| 触发记录、最近触发 | 运行详情 | 空记录时仍可进全局历史。有记录时可定位规则，首页不显示目标信息 |
| 四张统计卡 | 今日简报与分析 | 先选近 30 天，普通切换保留范围，点简报回到今日顶部。取消单列，挂载失败或重复启动不增加展示数 |
| 底栏与外部入口 | 首页、知止、分析、设置 | 点击、滑动、双击回顶、返回栈和旧键 2 到设置的应用列表 |

在 360 × 800 dp、横屏、深色、英文、200% 字体、减少动态效果与 TalkBack 下检查标题、主操作、次级信息、简报的顺序和触控范围。针对无障碍已连但悬浮窗缺权，分别拒绝和同意授权后返回。记录首击、完成与否、点击和返回次数，另测从首页进入使用申请的路径。不记录真实设备标识、屏幕内容或申请理由。

## 本地计数实验

同一 JVM 合成日历从 UTC 1970-01-01 开始。基线临时探针复用当时 HomeVm 两条流的构造代码，使用 Eagerly 和合成空快照源。改后见 HomeDataFlowsTest，按页面订阅和取消。表中为每一步新增次数，进入分析后选择近 30 天作为一次订阅。每次完整源发出一次数据，调用一次真实 summarize。简报每次订阅启动两条独立查询流。

| 路径 | 改前完整源启动 / 完整聚合 | 改后完整源启动 / 完整聚合 | 改后简报查询源启动 / 简报聚合 |
| --- | --- | --- | --- |
| 冷启动首页 | 1 / 1 | 0 / 0 | 2 / 1 |
| 打开近 30 天分析 | 1 / 1 | 1 / 1 | 0 / 0 |
| 返回首页 | 0 / 0 | 0 / 0 | 2 / 1 |
| 留在首页跨日 | 2 / 2 | 0 / 0 | 2 / 1 |

这些数字度量合成数据源订阅和聚合，未测设备 Room SQL 实际执行次数、启动耗时、帧率或功耗。返回首页会重订阅简报以刷新数据。数据库变动、应用信息和语言变化可能增加发射次数。另用内存 SQLite 执行 DAO 的两条 SQL，在起点前、起点、终点前及终点插入数据，验证自然日左闭右开。未变更表结构。

## 交接与复核

- 预览与读屏设计见 [步骤 0 记录](../maintenance/homepage-redesign-step0-record.md)。该记录描述接入前的原型。最终入口为 ControlPage、RuntimeDetailsDialog 和 SettingsPage，展示组件与文案映射在 HomeOverviewComponents、HomeOverviewUiMapper 和两套语言目录中的 strings_home_overview、strings_home_actions、strings_home_details。HomeOverviewContractTest 校验资源与预览契约。
- HomeOverviewPolicy 与 HomeOverviewPolicyTest 定义优先级。缺少统一的配置加载完成信号时保持 Unknown，不因应用列表为空显示首次配置提示。当前会话以 FocusModeEngine.isActiveFlow 为准。
- HomeVm、HomeBrief、HomeDataFlows 及 UsageGuardRecord 和 SelfControlAttempt 的 DAO 提供按需数据。HomeBriefTest 与 HomeDataFlowsTest 检查统计一致性、错误恢复、订阅生命周期和时区变化。
- 本地命令为 `python3 -m unittest scripts.tests.test_swipegap_public_routes`、`bash scripts/verify-local.sh --fast` 和 `git diff --check`。路由 4 项、应用 JVM 506 项、选择器 JVM 21 项通过，gkd 和 play 的 Debug APK 构建成功。
- 未执行真机验证。未做 Android Studio 预览渲染、辅助功能实测或用户可用性访谈。上表中的设备场景均待核验。未发起 PR 或发布。

## 与分析和复盘修复的合并结果

以 [分析修复指南](../maintenance/analytics-repair-guide.md) 和 [复盘测试矩阵](self-control-interval-insights-test-matrix.md) 核对。原分析分支也修改了首页四张卡，合并时保留新首页三项简报和错误重试。分析页继续提供完整指标，按原范围打开复盘。普通底栏切换保留上次范围，简报点击显式选择 Today 并重置分析滚动位置。

| 验收项 | 合并后检查 |
| --- | --- |
| 加载、错误、重试与跨日 | TodayDashboardSnapshotsTest、HomeDataFlowsTest 检查失败恢复、范围隔离、午夜及更换时区 |
| 授权跨度和排名 | UsageGuardReviewPolicyTest、HomeDashboardPolicyTest 核对重叠授权、跨日、名称冲突和稳定目标 |
| 高峰、缺样本、比值与覆盖率 | DigitalSelfDisciplineReviewPolicyTest、DigitalSelfDisciplineReviewPresentationTest 和图表无障碍契约检查分桶、趋势槽位、分母和文字替代 |
| 查看明细 | UsageGuardReviewStateContractTest 检查范围和指标序列化、筛选后截取最近十条以及敏感键处理 |

原工作区另跑两份手册的合并定向测试，共 20 类 100 项通过。这些测试与上述应用 JVM 测试有重叠。

合并版通过 `bash scripts/verify-local.sh --full`，覆盖 69 项 Python 测试、发布元数据和更新清单脚本、依赖安全检查、JVM 测试、两种 Debug Lint，以及 gkd 和 play 各自的 Debug 与 Release 构建。
