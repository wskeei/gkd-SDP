import Hourglass from "./hourglass";
import { scenes, sweep } from "./mark";
import s from "./page.module.css";
import { download, license, repo, softwareApplication } from "./site-metadata";
import { RequestDemo, Schedule, Barrier, Review, FieldGuide } from "./story-atlas";
import { edition } from "./story-edition";

function Brand() {
  return (
    <a className={s.brand} href="#top">
      <svg width="32" height="32" viewBox="0 0 64 64" aria-hidden="true">
        <rect width="64" height="64" rx="15" fill="#262728" />
        <path d={sweep} fill="#50e4bc" />
        <path d={sweep} fill="#f7fffc" transform="rotate(180 32 32)" />
      </svg>
      SwipeGap
    </a>
  );
}
function Download({ children }) {
  return (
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
      {children}
    </a>
  );
}
export default function StoryHome({ copy: c }) {
  const e = edition[c.lang];
  const specimens = [<RequestDemo key="request" copy={e.demo} />, <Schedule key="focus" copy={e.focus} />, <Barrier key="block" copy={e.block} />, <Review key="review" copy={e.review} />];
  const privacy = `${repo}/blob/main/${c.privacyFile}`;
  const guide = `${repo}/blob/main/${c.guideFile}`;
  return (
    <main id="top" className={s.site}>
      <script
        type="application/ld+json"
        dangerouslySetInnerHTML={{
          __html: JSON.stringify(softwareApplication(c)).replace(/</g, "\\u003c"),
        }}
      />
      <a className={s.skip} href="#introduction">{e.skip}</a>
      <header>
        <Brand />
        <nav aria-label={c.lang === "en" ? "Main navigation" : "主导航"}>
          <a href="#features">{c.nav[0]}</a>
          <a href="#faq">{c.nav[1]}</a>
          <a href="./start/">{e.guide}</a>
        </nav>
        <div className={s.headerLinks}>
          <a href={c.switchHref} hrefLang={c.switchLang} lang={c.switchLang}>
            {c.switchLabel}
          </a>
          <a className={s.github} href={repo}>
            GitHub ↗
          </a>
        </div>
      </header>
      <div className={s.story} data-story-root="">
        <div className={s.stageRail}>
          <Hourglass
            labels={c.sceneLabels}
            pause={c.pause}
            play={c.play}
            chapter={c.chapterLabel}
          />
        </div>
        <div className={s.chapters}>
          <section id="introduction" data-story-step="hourglass" className={s.hero}>
            <div className={s.copy}>
              <small>
                <i />
                {c.eyebrow}
              </small>
              <h1>
                {c.headline[0]}
                <br />
                {c.headline[1]}
                <span>{c.punctuation}</span>
              </h1>
              <p className={s.promise}>{e.subline}</p>
              <p className={s.intro}>{c.intro}</p>
              <div className={s.actions}>
                <Download>{c.download}</Download>
                <a href="#features">{e.tryDemo} ↓</a>
              </div>
              <div className={s.trust}><span>Android 8.0+</span><a href={license}>GPL-3.0</a><a href={privacy}>{e.signal} ↗</a></div>
            </div>
          </section>
          {c.examples.map(
            ([name, description], i) => (
              <section
                id={i === 0 ? "features" : scenes[i + 1]}
                data-story-step={scenes[i + 1]}
                key={scenes[i + 1]}
                className={s.chapter}
              >
                <div className={s.chapterBody}>
                  <small>
                    <i />
                    {e.chapters[i]}
                    <b>0{i + 1} / 04</b>
                  </small>
                  <h2>{name}</h2>
                  <p>{description}</p>
                  {specimens[i]}
                </div>
              </section>
            ),
          )}
          <section id="download" data-story-step="logo" className={s.chapter}>
            <div className={s.chapterBody}>
              <small>
                <i />
                {c.downloadEyebrow}
              </small>
              <h2>{c.downloadTitle}</h2>
              <p>{c.downloadText}</p>
              <div className={s.actions}>
                <Download>{c.download}</Download>
                <a href="./start/">{e.guide} →</a>
              </div>
            </div>
          </section>
        </div>
      </div>
      <FieldGuide copy={e.resources} />
      <section id="faq" className={s.faq}>
        <h2>{c.faqHeading}</h2>
        <div>
          {c.faq.map(([q, body], i) => (
            <details key={q} open={i === 0}>
              <summary>{q}</summary>
              <p>
                {body}
                {i === 0 && (
                  <>
                    {" "}
                    <a href={download}>GitHub Releases ↗</a>
                  </>
                )}
                {i === 1 && (
                  <>
                    {" "}
                    <a href={guide}>{c.guideLabel} ↗</a>
                  </>
                )}
                {i === 2 && (
                  <>
                    {" "}
                    <a href={privacy}>{c.privacyLabel} ↗</a>
                  </>
                )}
              </p>
            </details>
          ))}
        </div>
      </section>
      <footer>
        <Brand />
        <a href={repo}>{e.source} ↗</a>
        <a href={repo + "/releases"}>{e.releases} ↗</a>
        <a href={repo + "/issues"}>{e.report} ↗</a>
        <a href={privacy}>{c.privacyLabel} ↗</a>
        <a href={license}>GPL-3.0 ↗</a>
      </footer>
    </main>
  );
}
