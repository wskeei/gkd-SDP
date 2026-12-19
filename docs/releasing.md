# SwipeGap Release Guide

发布 PR 前运行 `bash scripts/verify-local.sh --full`。仅在缺少 JDK 21、Android SDK 或网络阻断必要依赖下载时，
按 [开发指南](../README_DEV.md#build-and-test) 执行离线检查，并在 PR 中说明未执行项和原因。
无论本地环境如何，合并前的 GitHub Actions 检查和打标签前的 main CI 都必须通过。

## Version policy

SwipeGap 使用 Semantic Versioning 2.0：

- `MAJOR`：不兼容的产品、数据、权限、更新或运行时契约变化；
- `MINOR`：向后兼容的用户可见功能或较大兼容性重构；
- `PATCH`：向后兼容的 bug 修复、UI 修正、性能、安全、文档或发布工具维护。

一个版本包含多类变更时，使用影响最高的一类。公开版本只使用稳定的 `X.Y.Z`，不再创建新的 `alpha`、`beta` 或 `rc` tag/Release；日常测试统一使用 Nightly Artifact。历史 `v2.0.0-beta.1` 至 `v2.0.0-beta.6` 保持原样，用于升级兼容与版本递增校验。稳定版本线从 `v2.1.0`、Android `versionCode=99` 开始。

每一个出现在 Releases 页面并供用户安装的版本都必须拥有：

- 唯一的稳定 `vX.Y.Z` annotated tag；
- 大于所有历史 SwipeGap 版本且不可复用的 Android `versionCode`；
- `gradle/version.properties` 中的 `versionName`；
- `CHANGELOG.md` 对应版本段和日期；
- 独立的 GitHub Release、APK、`swipegap-update.json` 和 `SHA256SUMS.txt`。

禁止创建字面量为 `latest` 的滚动 tag 或 Release。GitHub Release 的“Latest”标记只指向最新稳定版，不是一个名为 `latest` 的版本。Nightly 是 Actions Artifact，不是正式版本，也不能替代版本号或 Release 历史。

Nightly 通过 [`nightly.yml`](../.github/workflows/nightly.yml) 在 `main` 成功提交后构建 debug keystore 签名的非发布 APK。它不读取 release Environment，不创建 tag/Release，不覆盖任何历史资产，Artifact 保留 7 天。

The first SwipeGap release uses a new Android application ID and a distinct
`swipegap-update.json` asset. Do not rename historical assets or publish the new
APK under the old `update.json` channel. Before the first public SwipeGap
release, use a new MAJOR tag and a strictly higher Android version code.

## 每次发版怎么定版本

1. **从上一个正式版算起。** 从 GitHub Releases 找最新的公开稳定版，比较该 tag 与候选提交的全部变更，不只看最后一个 PR。只实现一个修复或合并一个 PR，不代表必须发版。
2. **按影响最大的一项进位。** 不能覆盖安装、旧配置或更新渠道不再兼容：升主版本，后两位归零。兼容地增加用户可见能力：升次版本，补丁位归零。只有兼容修复、性能、安全或工程维护：升补丁版本。不因改动行数多、依赖升级或改名本身而升主版本，先判断兼容性。有疑问时先验证旧版安装和数据迁移。
3. **Android 安装序号独立递增。** `gradle/version.properties` 是唯一版本来源。每个新正式版的 `versionCode` 默认取所有历史发布标签（含历史预发布、已打标签但构建失败的版本）中最大值 + 1，且必须大于 `upstreamVersionCode`；若上游值更高，取两者最大值 + 1。不把 `3.1.0` 编码成 `310`，不复用或回退序号。未同步上游时，不改两项上游元数据。
4. **在发布 PR 中落地，不在打 tag 时临时改。** 一次改 `versionName`、`versionCode`、`CHANGELOG.md` 的版本和日期，将本次发布的条目从 `[Unreleased]` 移入正式版，并保留空的 `[Unreleased]`。合并前验证元数据、PR CI，合并后保持 main 不变，直到自动发布流程建立与 `versionName` 一致的 annotated tag。标签已推送就不移动；只遇到临时构建故障时原样重跑，需要改代码时用新的补丁版本及更大的序号。

以当前版本线为例：

| 待发变更 | 版本迭代示例 |
| --- | --- |
| 更换 Android application ID，不能覆盖安装 | `2.3.0 → 3.0.0`（`versionCode: 105 → 106`） |
| 只修复快速重进时漏拦，保持兼容 | `3.0.0 → 3.0.1` |
| 兼容地增加可选拦截规则 | `3.0.0 → 3.1.0` |
| 再次引入无法兼容的安装、数据或更新变化 | `3.0.0 → 4.0.0` |

## Release flow

```text
发布 PR：版本号 / CHANGELOG
        ↓
PR CI + dependency review + CodeQL
        ↓
合并 main，等待同一提交的 main CI + CodeQL
        ↓
Actions 在已验证的 main 提交创建 annotated `vX.Y.Z` tag
        ↓
Release workflow：测试、Lint、签名、验签、checksum、attestation
        ↓
Draft Release：上传 APK/swipegap-update.json/SHA256SUMS
        ↓
回下载核对资产、SHA-256 和构建证明后自动发布
```

正式发布不强推 tag、不覆盖已发布资产、不把 main 的每次提交写成 Release。Tag 必须与 `versionName` 完全匹配，稳定 SemVer 和 `versionCode` 都必须相对历史版本单调递增；若已发布版本有问题，创建下一个稳定 PATCH 版本，并在旧版本说明中标注已知问题。发布工作流发现同名 Release 已存在时会停止，不覆盖历史资产。

## Signing safety

Release signing secrets 只放在 GitHub `release` Environment：`GKD_STORE_FILE_BASE64`、`GKD_STORE_PASSWORD`、`GKD_KEY_ALIAS`、`GKD_KEY_PASSWORD`。不要把 keystore、密码、base64 或临时 `gradle.properties` 提交到 Git、Issue、日志或 Artifact。

维护者还要在 `release` Environment/repository variable 中设置 `RELEASE_CERT_SHA256`，并从可信本机记录证书指纹。工作流把 keystore 解码到 `$RUNNER_TEMP`，通过 `ORG_GRADLE_PROJECT_*` 仅向当前 Gradle 进程提供配置，完成后无论成功失败都会清理临时文件。证书指纹必须与 `RELEASE_CERT_SHA256` 对照；指纹变化必须停止发布并调查。维护者应在本地加密保存至少两份离线 keystore 副本，记录 alias、创建日期和指纹，不记录密码到仓库。

手动触发 `Release` workflow 时必须选择受保护的 `main` ref，默认 `publish=false`：它仍会签名、验签并上传 7 天 Artifact，但不会创建 Release。真实 tag 或明确 `publish=true` 的手动运行只会创建并上传稳定 Draft Release；维护者检查三项资产、notes、checksum 和 attestation 后，再在 GitHub UI 或 `gh release edit <tag> --draft=false --prerelease=false --latest` 手动发布。只有已有的、与 `versionName` 匹配的稳定 tag 才允许手动发布；常规发布见下方自动流程；来自 feature branch 的运行不会接触签名 Environment。手动发布用于明确的应急/恢复场景。

## 自动发布规则

借鉴 [Release Please 的发布 PR 模式](https://github.com/googleapis/release-please/blob/main/docs/design.md)和 [Homebrew 的发布前门槛](https://github.com/Homebrew/brew/blob/main/docs/Releases.md)：发布意图由版本变更明确表达，CI 负责执行，不因每次合并或提交标题自动发布。普通 PR 只进 main；需要正式发版时，按上文填写版本号、递增 Android 安装序号、整理本次更新日志，单独提交发布 PR。Nightly 和普通测试构建不是正式版。

自动流程只监听本仓库 main 的 CI 和 CodeQL 成功事件，且两套检查必须对同一提交全绿。只有这个提交相对第一父提交变更了稳定的 `versionName`，或使用下述显式重切流程，且仍为 main 顶端，才创建首次出现的 annotated tag。不要在发版 PR 合并以后、自动标签产生以前合并下一批 PR。GitHub Actions 用 `GITHUB_TOKEN` 建标签，因此显式触发签名工作流，不依赖 tag push 触发。签名、证书指纹和包信息校验不变；上传草稿后回下载、比对三项资产、验证校验和及 APK 证明，才发布并标记为 Latest。签名期间可以合并普通变更，但新版本切版会阻止旧候选自动公开。

已有 tag 不重打、不移动；如果打 tag 后派发失败，可从对应 tag 手动派发 `Release`，填写 `tag=vX.Y.Z`、`publish=true`、`automatic=true`，仅可针对已通过 main CI 的同一提交。如果签名构建留下草稿，先排查失败，核对它确实未公开，再按下文处理，不能盲目覆盖。若尚未打 tag 就有更新提交抢先进入 main，可以通过发版 PR 重新切版：把本次更新移入正式双语说明，确认目标 tag 不存在，保留 `versionName`，提高 `versionCode` 并新增 `releaseRetry=<versionName>`。只有新增该标记的提交能恢复自动发版，且仍须现任 main 的 CI 与 CodeQL 全绿；下次正常升版时移除标记。不允许自动给已非 main 顶端的提交补标签。

## Release notes

`CHANGELOG.md` 使用 Keep a Changelog，保持 `[Unreleased]` 和每个版本段。每个 Release body 只提取对应版本段；GitHub generated notes 仅作为 PR 分类补充，不把整份历史 changelog 重复粘贴到每个版本。

从 3.3.0 之后的首次发版开始，每个新版本段必须包含 `### 中文`、`### English`，两段分别填写相同变更的实际说明。格式参见 CHANGELOG 的 Unreleased 示例；发布 CI 会拒绝遗漏、重复或空的语言段。已发布历史不回填。

GitHub Release 是静态正文，同时展示两段。更新清单保留双语 `changelog` 供旧版使用，并提供 `localizedChangelog`；支持此功能的客户端按当前应用有效语言选择，所有中文地区使用中文，其他语言回退英文。没有新字段的旧清单仍按原样展示。

更新说明应告诉用户新增、改变、修复、安全影响、权限影响和已知限制，不要写未经验证的承诺。

## Failure and recovery

- tag workflow 因临时平台故障失败且代码、提交和 tag 均不变：从同一 tag 重新运行；需要修改代码时使用下一个稳定 PATCH 和更大的 `versionCode`，不移动已推送 tag。
- Draft Release 失败：确认没有公开资产后只清理对应 draft；不得删除或替换已发布 Release。
- 已发布 Release 出现问题：不覆盖 tag/资产，发布下一个稳定 PATCH。
- 签名失败或证书指纹不一致：停止发布，检查 Environment 和离线 keystore，不得绕过验签。
- GitHub API/Actions 暂时故障：保留待发布状态，恢复后从同一个已确认 commit 重新运行；不要移动已经公开的 tag。

发布完成后独立运行 `sha256sum --check SHA256SUMS.txt`、`gh attestation verify <apk> --repo wskeei/SwipeGap`，并按 [`docs/testing/release-smoke-checklist.md`](testing/release-smoke-checklist.md) 做真机升级与应用内更新检查。
