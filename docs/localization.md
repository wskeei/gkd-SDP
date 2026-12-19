# 中英文发布约定 / Chinese and English policy

每个用户可见改动必须同一 PR 提供中英文，包括首次授权、通知、无障碍朗读、悬浮窗、弹窗、错误、图表、桌面小组件、帮助链接和更新说明。按当前应用语言渲染。英文是非中文环境的回退语言。不要翻译匹配第三方界面的文本、包名、订阅 ID、协议字段、用户填写的理由或自定义标签。时间、数量、日期用当前语言格式，业务匹配仍使用稳定键。维护对外文档时同步更新两种语言和链接。

Ship both languages in the same change, including onboarding and permissions, notifications, spoken labels, overlays, dialogs, errors, charts, widgets, help links and release notes. Resolve resources against the active app locale. Use positional placeholders when word order can differ; use Android plurals where counts affect grammar. Do not format durations by concatenating English words. Never translate user-entered content, package names, identifiers, selector expressions or text matched against **another** app's UI. Keep persisted keys stable and localize their display labels separately. When a public guide, privacy rule or support route changes, update both editions.

## 检查 / Verification

Run `python3 scripts/check_i18n.py` for file/line findings, then `python3 -m unittest discover -s scripts/tests -p 'test_*.py' -v`. The same tests run in local quality/full verification and the mandatory CI quality job. The check compares resource keys, plural/array shapes and format arguments, and rejects direct literals at common Compose and notification sinks and in Android XML attributes. It does not establish linguistic quality, follow all indirect strings, or test screen layout.

新增或修改文案不能直接写在界面调用中；校验失败时修复源头，不要把旧问题加入整页或整目录白名单。两个语言都用设备或模拟器走查，特别检查长英文的换行、按钮、百分比、单位、TalkBack 标签和运行时切换。特殊名称或示例不是翻译豁免：需要显示原文的技术标识也可以放在不可翻译资源或数据模型中。

If a static check fails, fix the source rather than excluding a screen or directory. Re-run affected screens in English and Chinese, including dialogs, notifications and overlays; check wrapping, units, plural forms, accessibility and locale changes. Show what was and wasn't exercised in the PR. The release process separately requires both language sections in each new changelog entry. [Release guide](releasing.md).
