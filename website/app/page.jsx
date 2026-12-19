import Hourglass from "./hourglass";
import Features from "./features";
import s from "./page.module.css";

const repo = "https://github.com/wskeei/SwipeGap";
const download = repo + "/releases/latest";
const privacy = repo + "/blob/main/PRIVACY.md";

function Brand() {
  return (
    <a className={s.brand} href="#top">
      <svg width="32" height="32" viewBox="0 0 32 32" aria-hidden="true">
        <rect width="32" height="32" rx="9" fill="#ff6935" />
        <path d="M12 9 8 23M23 9l-4 14" stroke="#131110" strokeWidth="5" />
      </svg>
      SwipeGap
    </a>
  );
}

export default function Home() {
  return (
    <main id="top" className={s.site}>
      <header>
        <Brand />
        <nav>
          <a href="#features">功能体验</a>
          <a href="#faq">常见问题</a>
          <a href={privacy}>隐私说明 ↗</a>
        </nav>
        <a className={s.github} href={repo}>
          GitHub ↗
        </a>
      </header>
      <section className={s.hero}>
        <div className={s.copy}>
          <small>
            <i /> 开源 Android 专注工具
          </small>
          <h1>
            继续刷之前，
            <br />
            停一下<span>。</span>
          </h1>
          <p>
            保留你需要的应用。打开它时，先想好要做什么、用多久。时间到了，SwipeGap
            会提醒你。
          </p>
          <div className={s.actions}>
            <a href={download}>
              <svg
                width="19"
                height="19"
                viewBox="0 0 20 20"
                fill="none"
                stroke="currentColor"
                strokeWidth="1.7"
                aria-hidden="true"
              >
                <path d="M10 1v12m-5-5 5 5 5-5M2 13v5h16v-5" />
              </svg>
              下载 APK
            </a>
            <a href="#features">探索功能 ↓</a>
          </div>
        </div>
        <Hourglass />
      </section>
      <Features />
      <section id="faq" className={s.faq}>
        <h2>常见问题</h2>
        <div>
          <details open>
            <summary>从哪里下载安装？</summary>
            <p>
              在 <a href={download}>GitHub 正式发布页</a> 展开 Assets，下载 APK
              并按系统提示安装。需要 Android 8.0
              或更高版本。升级前请确认包名和签名与已安装版本一致。
            </p>
          </details>
          <details>
            <summary>需要开启哪些权限？</summary>
            <p>
              识别前台应用和匹配规则通常需要无障碍服务。部分功能也支持 Shizuku
              自动化模式。请按应用内引导了解权限用途，再决定是否开启。
            </p>
          </details>
          <details>
            <summary>使用记录会上传吗？</summary>
            <p>
              使用申请和拦截记录在本机处理。系统备份或主动导出可能让数据离开设备。详情见{" "}
              <a href={privacy}>隐私说明</a>。
            </p>
          </details>
          <details>
            <summary>SwipeGap 和 GKD 有什么关系？</summary>
            <p>
              SwipeGap 是 GKD 的非官方 Android
              分支，保留选择器和订阅规则，增加了使用申请、专注模式和复盘等功能。
            </p>
          </details>
        </div>
      </section>
      <footer>
        <Brand />
        <a href={repo + "/issues"}>反馈问题 ↗</a>
        <a href={repo + "/blob/main/LICENSE"}>GPL-3.0 ↗</a>
      </footer>
    </main>
  );
}
