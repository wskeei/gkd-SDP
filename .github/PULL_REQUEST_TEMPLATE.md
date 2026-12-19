## 变更说明 / Changes

<!-- 为什么改、改了什么、不改什么？ Why this change, what changed and what is out of scope? -->

## 关联问题 / Related issues

<!-- Closes #123；没有 Issue 请说明原因。 If none, explain briefly. -->

## 验证记录 / Verification

- [ ] `git diff --check`
- [ ] Selector JVM tests
- [ ] App unit tests
- [ ] Android Lint / GitHub Actions
- [ ] 涉及权限、无障碍、悬浮窗、通知、后台或 Shizuku 时说明真机验证情况。 / Report device checks for permissions, accessibility, overlays, notifications, background services or Shizuku.
- [ ] 已标明尚未验证的项目。 / List anything not verified.

## 影响审查 / Impact

- [ ] 数据库 schema 不变，或已提交 migration/schema/测试。 / Include schema migration and regression tests when needed.
- [ ] 已考虑权限、后台、电量、OEM 兼容性和失败路径。 / Consider permissions, background work, battery, OEM behavior and failures.
- [ ] 已检查隐私与日志，不新增非必要采集。 / Review privacy, logging and data minimization.
- [ ] 不含密码、token、keystore、申请理由、URL 凭据/私密参数、未脱敏屏幕内容。 / No secrets, signing material or unredacted personal data.
- [ ] 中英文文案、辅助标签、通知、相关对外文档及更新说明均已同步；或未改变用户可见内容。 / Product text and related documentation are paired in Chinese and English, or no user-facing content changed. See the [localization policy](../docs/localization.md).
- [ ] 已更新必要的 README、开发文档、CHANGELOG 和发布说明。 / Update affected README, development docs, changelog and release notes.

## 维护者检查 / Maintainer review

勾选不代表自动通过；仍需评估风险、测试和维护成本。 / These checks inform review; they do not replace assessment of risk, tests and maintenance cost.
