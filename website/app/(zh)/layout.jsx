import { siteMetadata } from "../site-metadata";

export const metadata = siteMetadata(
  "zh-CN",
  "SwipeGap · 开源 Android 专注工具",
  "继续刷之前，停一下。用使用申请、专注时段和本机复盘，管理应用和网页里的分心入口。",
);

export default function Layout({ children }) {
  return <html lang="zh-CN"><body>{children}</body></html>;
}
