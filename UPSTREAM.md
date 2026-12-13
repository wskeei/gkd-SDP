# Upstream relationship

SwipeGap 是基于 [gkd-kit/gkd](https://github.com/gkd-kit/gkd) 的非官方 fork。上游代码、选择器运行时和文档是重要基础，但 SwipeGap 的数字自律功能、版本、Issue、Release 和支持入口由本仓库独立维护。

## Current base

- Upstream repository: `https://github.com/gkd-kit/gkd`
- Current recorded base: `v1.12.1`
- Last base audit: `2026-08-02`
- SwipeGap repository: `https://github.com/wskeei/SwipeGap`
- SwipeGap 使用独立的稳定版本和 [版本元数据](gradle/version.properties)，不复用上游标签。发布流程见 [发布指南](docs/releasing.md)。

## Selective backports

2026-12-13：核对 [v1.12.1 至 v1.13.2](https://github.com/gkd-kit/gkd/compare/v1.12.1...v1.13.2)。共同祖先是 `5a00f844989471458e4cf4601acb3f4710438f9a`，本次审阅截至 `301e7e0a2aeb6ede954dcb93dbf53e56ae45a57d`。上游独有的 250 个提交中有 1 个合并提交。以下只回移局部修复，没有把上游分支合入历史，完整基线仍为 v1.12.1。

| 范围 | 上游提交及原作者 | SwipeGap 的取舍 |
| --- | --- | --- |
| 订阅编辑 | [cbbf97ac](https://github.com/gkd-kit/gkd/commit/cbbf97acf33b5c63c79ec3c4495b35fe47223a5b) 二刺螈、[a0fa2fef](https://github.com/gkd-kit/gkd/commit/a0fa2fef1cda8ee2ee225a12204a63ce196735dc) jjjj31 | 只回移补号、同名校验和关联重排。保留外部引用；在本项目中自引用不参与匹配，重排后仍指向自身，避免误连目标中同号的组。 |
| 跨订阅复制 | [8fb7ed01](https://github.com/gkd-kit/gkd/commit/8fb7ed010843de7622a6ac72c224a7efc4f984d6) InkCrow、[8c2b3856](https://github.com/gkd-kit/gkd/commit/8c2b3856d4a7029a4fd1e79382292d9923dfbd20) 二刺螈 | 按来源订阅和组编号区分，合并复制只保留同源已选组间的关联；复制与追加共用防溢出编号分配。 |
| 类别开关 | [809586ee](https://github.com/gkd-kit/gkd/commit/809586ee8682f184743da5d7ad02372eb0006aa2) 二刺螈 | 修复三态无障碍语义，保留点击顺序和边缘防误触。 |
| Shizuku 兼容 | [0b75375c](https://github.com/gkd-kit/gkd/commit/0b75375c0f40df62e93866e0e157d4e1ebc45c67)、[d3ad0521](https://github.com/gkd-kit/gkd/commit/d3ad0521bff8fb27f90415392cd7ee0870cbac2c) 二刺螈 | 用户名缺失时改显用户编号；仅在注销任务栈监听器时容忍远端退出，不改授权与连接策略。 |
| 诊断打包 | [a0976f3b](https://github.com/gkd-kit/gkd/commit/a0976f3b8f63b8f80bc281246ee0e4138b907e1d) 二刺螈 | 只跳过已确认的空目录；不改备份、诊断内容或上传逻辑。 |
| 手势执行结果 | [6f88ff32](https://github.com/gkd-kit/gkd/commit/6f88ff32a19b1e117356e664dc5e589be7f19326) 二刺螈、[53ecefb9](https://github.com/gkd-kit/gkd/commit/53ecefb9228f38b04e49c56e7a9b0a54a75ab6be) 二刺螈 | 两条审阅线索对应同一处修复：平台拒绝手势不记为成功；不改服务和权限。 |
| 本地应用名单 | [0b7e3a08](https://github.com/gkd-kit/gkd/commit/0b7e3a0887d5331f0e45ba105572c5c1f56f3c01) 二刺螈 | 保留系统包 android 与兼容 CRLF，只用于本地名单，不改订阅格式。 |
| 自动化旋转 | [42c6b4ba](https://github.com/gkd-kit/gkd/commit/42c6b4ba79c93efac36e53ead4946d30f005c83c) 二刺螈 | 连接和断开不读取或恢复过时的旋转锁定状态；不改截图。 |
| 最近任务切换 | [8bb6dc4d](https://github.com/gkd-kit/gkd/commit/8bb6dc4d23f9e4d9ded599a9192009ce658679cb) 二刺螈 | 只修复已切出最近任务仍额外等待，不引入规则引擎重构。 |
| 快照归属 | [e83a6683](https://github.com/gkd-kit/gkd/commit/e83a66830b29e38b5112d0b966e00b78eb12da51) 二刺螈 | 仅接收同包的任务 Activity；异包仍走原有回退。 |
| 全局规则页面范围 | [a1603664](https://github.com/gkd-kit/gkd/commit/a16036644cd761dd8306ef93f9abb0783a4dc9d8)、[0571a916](https://github.com/gkd-kit/gkd/commit/0571a916726f040f17a1c5999be47a8635cb5bed) 二刺螈 | 修正活动页前缀匹配方向，并在手动启用和普通范围下保留订阅排除；不改个人精确排除或协议。 |

不引入桌面端、模块与包名重构、Room 3、存储迁移、上游发布链或新权限。R8 所需的 hidden API 编译依赖在本项目中已有。涉及前台识别、系统窗口读取、截图与特权服务重构的改动，需要先在两种运行模式下验证拦截、隐私和恢复行为，不能单独套用上游补丁。

## Sync procedure

```bash
git remote add upstream https://github.com/gkd-kit/gkd.git  # only once
git fetch upstream --tags
git switch main
git pull --ff-only origin main
git switch -c codex/upstream-vX.Y.Z
```

在合并前先阅读上游 changelog 和 breaking changes，确认与无障碍、数字自律、数据库、签名和应用 ID 的影响。使用普通 merge/可审计的冲突解决，不要用 `git reset --hard upstream/main` 覆盖 SwipeGap 历史。

同步分支必须：

1. 运行 selector JVM、app unit test、Android Lint 和构建；
2. 检查 Room schemas/migrations；
3. 手工回归 Accessibility 和 Automation/Shizuku 两种模式；
4. 手工回归应用拦截、使用申请、Self Control、URL 拦截、自动重开和无障碍守护；
5. 通过 PR 合并到 `main`；
6. 完整同步才更新 base tag 和日期；选择性回移记录审阅范围、原提交和适配差异，并在 CHANGELOG 的 `[Unreleased]` 记录来源。

上游同步不是自动发布；只有明确准备好的 SwipeGap 版本才创建自己的 tag。
