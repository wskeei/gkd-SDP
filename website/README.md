# SwipeGap website · SwipeGap 宣传站

[中文网站](https://wskeei.github.io/SwipeGap/) · [English website](https://wskeei.github.io/SwipeGap/en/)

Next.js 静态导出，不需要应用服务器。首页由同一群粒子随原生滚动依次组成沙漏、手机、专注圆环、屏障、节律图和 SwipeGap 标志。支持手动暂停、系统减少动效偏好及 WebGL 不可用时的降级。正文、FAQ 和 APK 下载链接不依赖 JavaScript。

A static Next.js export. One particle field traces six chapters as you scroll. Readers can pause motion or follow their system's reduced-motion setting. The text, FAQ and release links also work without JavaScript.

## 本地预览 / Local preview

在此目录使用 Node.js 24。需要桌面 Chrome（也可以设置 `CHROME_BIN` 指向 Chromium 可执行文件）和 Python 3 来运行生产版浏览器检查。

From this directory, use Node.js 24. For the production browser checks, install Chrome (or set `CHROME_BIN` to a Chromium executable) and Python 3.

```sh
npm ci
npm run dev
# Production export and smoke tests at the real GitHub Pages project path:
export NEXT_PUBLIC_BASE_PATH=/SwipeGap
npm run build
bash preview-test.sh
```

## 提交与发布 / Pull requests and publishing

- 建议将官网改动单独提 PR。网站 PR 只构建静态站，验证中英文、六幕滚动、减少动效和无 JS 浏览；在 Actions 里下载 `website-preview-…` 可得静态预览文件。将解压目录放在静态服务器根的 `SwipeGap/` 下即可预览。单纯网站改动不会编译 APK，也不需要改应用版本号或 Android 更新日志。改到两边则分别验证。
- Keep website changes in a separate PR where practical. Website CI builds and browser-tests the static export. Download its preview artifact and serve the extracted directory at `/SwipeGap/`. No Android version bump, APK build or release is needed for site-only changes. Mixed changes run both suites.
- 仓库 **Settings → Pages → Build and deployment → Source: GitHub Actions**（一次）。网站变更合入 main 后，将在网站测试通过后发布**同一份**静态产物。PR 不发布；只改 Android 不重新部署网站。需要重发时，在 **Actions → SwipeGap website → Run workflow → main** 手动运行，无需参数。
- Choose **GitHub Actions** as the Pages source once. Website changes merged to main publish only their tested export. PRs cannot publish, and Android-only pushes don't redeploy. To republish manually, run **SwipeGap website** on **main** (no inputs).

[GitHub Pages custom workflows](https://docs.github.com/en/pages/getting-started-with-github-pages/using-custom-workflows-with-github-pages) · [Required status checks and skipped workflows](https://docs.github.com/en/pull-requests/how-tos/merge-and-close-pull-requests/troubleshooting-required-status-checks)

## 搜索与分享 / Search and sharing

站点地图：[`/SwipeGap/sitemap.xml`](https://wskeei.github.io/SwipeGap/sitemap.xml)。中英文静态页各有规范地址、互链的语言标注和本地化分享信息。首页正文、使用指南、隐私说明和 GitHub 正式发布页是用户与爬虫共同读取的官方来源。软件结构化数据只陈述公开事实，不标注未提供的评分或评价。

The two static pages expose canonical URLs, reciprocal language links and localized share metadata. The app summary and authoritative links are real HTML, not painted into the particle animation. SoftwareApplication markup describes the app; it does not guarantee rich results, ranking or AI citations.

Regenerate the local 1200×630 share card with Inkscape and Liberation Sans: `inkscape art/share.svg --export-filename=public/share.png`. GitHub project Pages cannot define an origin-level robots.txt at a project subpath. After publication the sitemap can be submitted from a verified Search Console property, if desired.

[Google: localized URLs](https://developers.google.com/search/docs/specialty/international/localized-versions) · [Google: AI search guidance](https://developers.google.com/search/docs/fundamentals/ai-optimization-guide)
