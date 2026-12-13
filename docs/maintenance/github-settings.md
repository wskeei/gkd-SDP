# GitHub 仓库设置基线

本文件记录 SwipeGap 依赖的 GitHub 原生设置。它不包含 token、secret 值或账户隐私信息；修改设置后应更新审计日期和相关命令输出摘要。

## 协作与安全

- 仓库公开，Issues、Discussions 已启用；`main` 合并后自动删除 head branch。
- Secret scanning、push protection、Dependabot security updates、automated security fixes 和 private vulnerability reporting 保持启用。
- CodeQL 使用仓库内固定 SHA 的 `codeql-java-kotlin.yml` Advanced workflow，同时扫描 Actions 与 Kotlin/Java；Kotlin/Java 以 JDK 21 手动编译后扫描。项目 Gradle 插件要求 JDK 21，不能依赖 default setup 的 JDK 17 autobuild，因此 default setup 保持关闭，避免两种配置重复上传 SARIF。
- Actions 默认 `GITHUB_TOKEN` 权限为 `read`，禁止 workflow 批准 pull request review。
- Actions SHA pinning required；所有工作流中的 `uses:` 使用完整 commit SHA。当前允许 action 来源已收紧为 GitHub-owned actions、Marketplace verified creators，以及显式的 `gradle/actions/*`；新增 Action 必须先核对来源、完整 SHA 和权限需求，再更新 allowlist。
- Actions spending/budget 保持在 GitHub Free 的标准 hosted runner 范围，不使用 larger runner。
- GitHub Immutable Releases 已启用（当前 API `enabled: true`）；发布流程只创建稳定版本 Release，并用 GitHub 的“Latest”属性标记最新稳定版。禁止创建字面量为 `latest` 的 tag 或 Release。

## Main Ruleset

规则集 `main-quality-gate`（当前 ID `20211725`）作用于 `refs/heads/main`，状态为 active：

- 禁止删除和 non-fast-forward 更新；
- 只能通过 Pull Request 合并，允许 merge/squash/rebase；
- 必须解决 review conversations；审批数为 0，当前单维护者不要求 code owner approval；
- required checks 为 `quality`、`build`、`dependency-review`，并要求 branch 为最新状态；
- 仓库管理员只可通过 pull-request bypass，不允许直接绕过为 main 推送或强推。

当前规则使用 Rulesets API，因此旧的 branch-protection API 可能返回 404，不代表规则未启用。

## 审计命令

```bash
gh api repos/wskeei/SwipeGap \
  --jq '{has_issues,has_discussions,delete_branch_on_merge,security_and_analysis}'
gh api repos/wskeei/SwipeGap/actions/permissions/workflow
gh api repos/wskeei/SwipeGap/actions/permissions
gh api repos/wskeei/SwipeGap/rulesets/20211725
gh api repos/wskeei/SwipeGap/immutable-releases
gh run list --repo wskeei/SwipeGap --limit 20
gh release list --repo wskeei/SwipeGap --limit 20
```

修改 required check 名称、workflow 权限或 release Environment 后，先在 PR 上验证，再更新 Ruleset；不要先写入一个尚不存在的 check，避免锁住 `main`。

## Release Environment

`release` Environment 只供 `.github/workflows/release.yml` 使用。正式发布所需 secret 和变量见 [`docs/releasing.md`](../releasing.md)；Environment 不应配置不必要的 reviewer，避免单维护者自锁。不要把 Environment secret 复制进 PR、Dependabot 或 Nightly workflow。
