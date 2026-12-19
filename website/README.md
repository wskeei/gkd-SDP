# SwipeGap 宣传站

网站独立于 Android 工程，使用 Next.js App Router、React 和 CSS Modules。首页沙漏通过原生 WebGL 顶点着色器投影，无法创建 WebGL 上下文时回退到 Canvas 2D。网站不加载外部字体或分析脚本。功能区为合成示意。

在 website 目录使用 Node.js 24 和 npm 运行以下命令。

```sh
npm ci
npm run dev
```

生产构建和浏览器验证使用以下命令。

```sh
npm run build
python3 -m http.server 4173 --bind 127.0.0.1 --directory out
```

保持服务器运行，在另一个终端进入 website 后执行 `npm test`。测试用 Playwright Core（Apache-2.0，仅开发依赖）启动本机 Chrome，检查桌面 WebGL、窄屏 Canvas 2D、减少动画、暂停与播放、功能切换和 FAQ。浏览器模拟不能替代 Android 真机验证。

## GitHub Pages

分支合并后，在仓库 Settings → Pages 中将 Source 设为 GitHub Actions。在 Actions 中选择 Deploy SwipeGap website，从 main 手动运行。工作流仅上传 website/out，默认项目地址为 `https://wskeei.github.io/SwipeGap/`。后续更新也需手动运行。

本地模拟项目路径时，先在 website 目录执行以下命令。

```sh
NEXT_PUBLIC_BASE_PATH=/SwipeGap npm run build
preview=$(mktemp -d)
ln -s "$PWD/out" "$preview/SwipeGap"
python3 -m http.server 4174 --bind 127.0.0.1 --directory "$preview"
```

另开终端，在 website 目录运行 `SITE_URL=http://127.0.0.1:4174/SwipeGap/ npm test`。
