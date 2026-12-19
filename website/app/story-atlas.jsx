import x from "./story-atlas.module.css";

export function RequestDemo({ copy: d }) {
  return (
    <article className={x.sheet}>
      <p className={x.figureLabel}><i aria-hidden="true" />{d.label}</p>
      <h3>{d.reason}</h3><p>{d.intro}</p>
      <fieldset className={x.selector} data-request-demo="">
        <legend>{d.choose}</legend>
        {[5, 10, 15].map(m => (
          <label key={m} className={x.option}>
            <input type="radio" name="example-duration" value={m} defaultChecked={m === 10}
              aria-label={m + " " + d.unit + ", " + d.until + " 09:" + String(m).padStart(2, "0")} />
            <span>{m} {d.unit}</span>
          </label>
        ))}
        <div className={x.receipt}>
          <b>{d.until}</b>
          {[5, 10, 15].map(m => <strong key={m} data-demo-result={m}>09:{String(m).padStart(2, "0")}</strong>)}
        </div>
      </fieldset>
      <p className={x.footnote}>{d.note}</p>
    </article>
  );
}

export function Schedule({ copy: f }) {
  return <figure className={x.schedule}>
    <figcaption className={x.figureLabel}>{f.sample}</figcaption>
    <h3>{f.title}</h3>
    <div className={x.timebar}><time>09:00</time><i aria-hidden="true" /><time>10:00</time></div>
    <dl className={x.rows}><div><dt>{f.label}</dt><dd>{f.allowed}</dd></div></dl>
    <p>{f.other}</p>
  </figure>;
}

export function Barrier({ copy: b }) {
  return <figure className={x.barrier}>
    <figcaption className={x.figureLabel}>{b.sample}</figcaption>
    <h3>{b.title}</h3>
    <dl className={x.rows}>
      <div><dt>{b.target}</dt><dd>{b.who}</dd></div>
      <div><dt>{b.when}</dt><dd>22:00 → 07:00 <small>{b.after}</small></dd></div>
    </dl>
  </figure>;
}

export function Review({ copy: r }) {
  return <figure className={x.review}>
    <figcaption className={x.figureLabel}>{r.sample}</figcaption><h3>{r.title}</h3>
    <ol className={x.slips}>{r.starts.map((time, i) =>
      <li key={time}><time>{time}</time><strong>{r.lengths[i]}</strong></li>
    )}</ol>
    <div className={x.reviewTotal}>{r.total} <b>{r.amount}</b></div>
  </figure>;
}

export function FieldGuide({ copy: r }) {
  return <section id="guide" className={x.resources} aria-labelledby="guide-heading">
    <div className={x.resourceHead}><div><p className={x.figureLabel}>{r.kicker}</p><h2 id="guide-heading">{r.heading}</h2></div><p>{r.intro}</p></div>
    <div className={x.resourceGrid}>
      {r.links.map(([n,title,body,href]) => <a key={n} href={href}>
        <small>{n} <b aria-hidden="true">↗</b></small><h3>{title}</h3><p>{body}</p>
      </a>)}
    </div>
  </section>;
}
