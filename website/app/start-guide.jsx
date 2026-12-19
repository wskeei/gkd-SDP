import styles from "./start.module.css";
import { repo, download } from "./site-metadata";
import { sweep } from "./mark";

const sections = ["install", "first-rule", "permissions", "troubleshooting", "project"];
const src = (file) => repo + "/blob/main/" + file;
function Mark() {
  return <svg width="27" height="27" viewBox="0 0 64 64" fill="currentColor" aria-hidden="true">
    <path d={sweep}/><path d={sweep} transform="rotate(180 32 32)"/>
  </svg>;
}
function Steps({ items }) {
  return <ol className={styles.steps}>{items.map(([name, text], i) => <li key={name}>
    <div className={styles.number} aria-hidden="true">{String(i+1).padStart(2,"0")}</div>
    <div><h3>{name}</h3><p>{text}</p></div>
  </li>)}</ol>;
}
function Section({ index, copy, title, children }) {
  const id = sections[index];
  return <section id={id} aria-labelledby={id + "-title"} className={styles.section}>
    <span className={styles.kicker}><span aria-hidden="true">{String(index+1).padStart(2,"0")} / </span>{copy.toc[index]}</span>
    <h2 id={id + "-title"}>{title}</h2>{children}
  </section>;
}
export default function FieldGuide({ copy: c }) {
  const en = c.lang === "en";
  const guide = src(c.guideFile);
  return <div className={styles.page}>
    <a className={styles.skip} href="#install">{c.skip}</a>
    <header className={styles.header}>
      <a href="../" className={styles.brand} aria-label={"SwipeGap · " + c.home}><Mark/>SwipeGap</a>
      <div className={styles.headerLinks}><a href="../">{c.home}</a>
        <a className={styles.switch} href={en ? "../../start/" : "../en/start/"} lang={en ? "zh-CN" : "en"} hrefLang={en ? "zh-CN" : "en"}>{c.switchLabel}</a>
      </div>
    </header>
    <main>
      <div className={styles.hero}>
        <div><span className={styles.kicker}>{c.eyebrow}</span>
          <h1>{c.title}</h1><p>{c.intro}</p>
          <div className={styles.actions}><a className={styles.cta} href={download}>{c.release} <span aria-hidden="true">↗</span></a><a href="#first-rule">{c.firstLink} <span aria-hidden="true">↓</span></a></div>
        </div>
        <div className={styles.plate} aria-hidden="true">
          <span>SWIPEGAP / FIELD NOTES</span>
          <svg viewBox="0 0 310 128" width="310" height="128" fill="none">
            <path d="M0 64 H306 M153 0 V128" stroke="currentColor" opacity=".14" strokeDasharray="2 5"/>
            {[30,48,66,84].map((r) => <circle key={r} cx="153" cy="64" r={r} stroke="currentColor" opacity=".18"/>)}
            <g transform="translate(110 21) scale(1.35)" fill="currentColor"><path d={sweep}/><path d={sweep} transform="rotate(180 32 32)"/></g>
          </svg><span>SG—01 <i/> ANDROID</span>
        </div>
      </div>
      <div className={styles.layout}>
        <nav className={styles.contents} aria-label={c.map}><strong>{c.map}</strong>
          {sections.map((id,i)=><a key={id} href={"#"+id}><span aria-hidden="true">0{i+1}</span>{c.toc[i]}</a>)}
        </nav>
        <div className={styles.article}>
          <Section index={0} copy={c} title={c.install}>
            <small className={styles.badge}>{c.badge}</small><p>{c.installBody}</p><Steps items={c.steps}/>
            <details className={styles.detail}><summary>{c.verify}</summary><p>{c.verifyBody}</p><a href={download}>{c.openRelease} ↗</a></details>
          </Section>
          <Section index={1} copy={c} title={c.rule}><p>{c.ruleBody}</p><Steps items={c.ruleSteps}/><a className={styles.inline} href={guide}>{c.guideLink} ↗</a></Section>
          <Section index={2} copy={c} title={c.permissions}><dl className={styles.list}>{c.perms.map(([name,text])=><div key={name}><dt>{name}</dt><dd>{text}</dd></div>)}</dl><a className={styles.inline} href={src(c.privacyFile)}>{c.privacy} ↗</a></Section>
          <Section index={3} copy={c} title={c.trouble}>{c.problems.map(([name,text,label,hash])=><details className={styles.detail} key={name}><summary>{name}</summary><p>{text}</p><a href={guide+hash}>{label} ↗</a></details>)}</Section>
          <Section index={4} copy={c} title={c.project}><p>{c.projectBody}</p><div className={styles.resources}>{c.links.map(([name,text,file])=><a href={src(file)} key={file}><strong>{name} <span aria-hidden="true">↗</span></strong><span>{text}</span></a>)}</div><a className={styles.inline} href={repo}>{c.projectLink} ↗</a></Section>
        </div>
      </div>
    </main>
    <footer className={styles.footer}><a href="../">← {c.back}</a><span>SwipeGap</span></footer>
  </div>;
}
