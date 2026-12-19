"use client";
import { useEffect, useRef, useState } from "react";
import { createRenderer } from "./particles";
import { scenes, sweep } from "./mark";
import s from "./page.module.css";

// SSR and machines without a graphics context still get a composed illustration.
function Poster({ index }) {
  const shapes = [
    <g key="glass">
      <path d="M67 36H189M67 220H189M75 41C76 90 117 110 124 127C117 146 76 169 75 215M181 41C180 90 139 110 132 127C139 146 180 169 181 215" />
      <path
        d="M92 77H164L128 122ZM89 208L128 186L167 208Z"
        fill="#ff703d"
        stroke="none"
      />
      <path d="M128 130V182" stroke="#ff703d" strokeDasharray="2 5" />
    </g>,
    <g key="phone">
      <rect x="76" y="34" width="104" height="188" rx="17" />
      <path d="M115 49h26M113 205h30" />
      <circle cx="128" cy="125" r="17" stroke="#ff703d" />
    </g>,
    <g key="ring">
      <circle cx="128" cy="128" r="79" />
      <circle
        cx="128"
        cy="128"
        r="68"
        stroke="#ff703d"
        strokeWidth="6"
        strokeDasharray="300 128"
        transform="rotate(-90 128 128)"
      />
    </g>,
    <g key="shield">
      <path d="M128 35Q165 59 203 61V122Q202 177 128 219Q54 177 53 122V61Q91 59 128 35Z" />
      <circle cx="128" cy="124" r="27" stroke="#ff703d" />
      <path d="M112 124H144" stroke="#ff703d" />
    </g>,
    <g key="chart">
      <path d="M38 187H218M52 180V155M75 180V137M98 180V148M121 180V102M144 180V87M167 180V111M190 180V129M211 180V116" />
      <path
        d="M38 151L67 127L91 139L115 110L133 113L149 66L168 94L182 87L203 121L217 99"
        stroke="#ff703d"
      />
    </g>,
    <g key="mark" transform="translate(22 22) scale(3.3)" stroke="none">
      <path d={sweep} fill="#50e4bc" />
      <path d={sweep} fill="#f7fffc" transform="rotate(180 32 32)" />
    </g>,
  ];
  return (
    <svg
      className={s.poster}
      aria-hidden="true"
      viewBox="0 0 256 256"
      fill="none"
      stroke="#eae6de"
      strokeWidth="2.5"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      {shapes[index]}
    </svg>
  );
}
export default function Hourglass({ labels, pause, play, chapter }) {
  const canvas = useRef(null),
    control = useRef(null);
  const [index, setIndex] = useState(0),
    [ready, setReady] = useState(false),
    [playing, setPlaying] = useState(false);
  useEffect(() => {
    const element = canvas.current,
      root = element.closest("[data-story-root]"),
      rail = element.closest(`.${s.stageRail}`);
    const steps = Array.from(root.querySelectorAll("[data-story-step]"));
    const reduce = matchMedia("(prefers-reduced-motion: reduce)"),
      mobile = matchMedia("(max-width: 850px)");
    let engine = null,
      centers = [],
      focus = 0,
      frame = 0,
      geometryDirty = true,
      scrollDirty = true,
      visible = true,
      playing = !reduce.matches,
      position = 0,
      index = 0,
      last = 0,
      time = 0;
    function init() {
      try {
        engine = createRenderer(element, mobile.matches);
      } catch {
        engine = null;
      }
      geometryDirty = true;
      setReady(!!engine);
    }
    function schedule() {
      if (!frame && visible && !document.hidden)
        frame = requestAnimationFrame(draw);
    }
    function measure() {
      const y = window.scrollY,
        windowH = window.innerHeight;
      centers = steps.map((step) => {
        const r = step.getBoundingClientRect();
        return y + r.top + r.height / 2;
      });
      const railH = rail.getBoundingClientRect().height;
      focus =
        mobile.matches && window.innerHeight > 480
          ? railH + (windowH - railH) / 2
          : windowH / 2;
      engine?.resize(element.getBoundingClientRect().width);
      geometryDirty = false;
      scrollDirty = true;
    }
    function readPosition() {
      const y = window.scrollY + focus;
      let a = 0;
      while (a + 1 < centers.length && centers[a + 1] <= y) a++;
      const b = Math.min(centers.length - 1, a + 1);
      const t =
        b === a
          ? 0
          : Math.max(
              0,
              Math.min(1, (y - centers[a]) / (centers[b] - centers[a])),
            );
      // Hold the final silhouette between transitions so each scene reads clearly.
      position = a + Math.max(0, Math.min(1, (t - 0.21) / 0.58));
      const nearest = Math.round(position);
      if (nearest !== index) {
        index = nearest;
        setIndex(nearest);
      }
      element.dataset.scene = scenes[index];
      scrollDirty = false;
    }
    function draw(now) {
      frame = 0;
      if (!visible || document.hidden) return;
      if (geometryDirty) measure();
      if (scrollDirty) readPosition();
      const continuous = playing && position < 1 && !!engine;
      if (continuous && last) time += Math.min(now - last, 100) / 1000;
      last = continuous ? now : 0;
      if (engine) engine.draw(playing ? position : index, time);
      if (continuous) schedule();
    }
    function change(value) {
      playing = value;
      last = 0;
      setPlaying(value);
      schedule();
    }
    function pref() {
      change(!reduce.matches);
    }
    function scroll() {
      scrollDirty = true;
      schedule();
    }
    function resize() {
      geometryDirty = true;
      schedule();
    }
    function visibility() {
      last = 0;
      if (document.hidden) {
        cancelAnimationFrame(frame);
        frame = 0;
      } else {
        resize();
      }
    }
    function lost(e) {
      e.preventDefault();
      engine?.dispose();
      engine = null;
      setReady(false);
      last = 0;
      schedule();
    }
    function restore() {
      init();
      schedule();
    }
    init();
    setPlaying(playing);
    control.current = () => change(!playing);
    const io = new IntersectionObserver(([entry]) => {
      visible = entry.isIntersecting;
      last = 0;
      if (!visible) {
        cancelAnimationFrame(frame);
        frame = 0;
      } else {
        resize();
      }
    });
    io.observe(rail);
    const ro = new ResizeObserver(resize);
    ro.observe(root);
    ro.observe(rail);
    steps.forEach((step) => ro.observe(step));
    window.addEventListener("scroll", scroll, { passive: true });
    window.addEventListener("resize", resize);
    reduce.addEventListener("change", pref);
    document.addEventListener("visibilitychange", visibility);
    element.addEventListener("webglcontextlost", lost);
    element.addEventListener("webglcontextrestored", restore);
    schedule();
    return () => {
      control.current = null;
      cancelAnimationFrame(frame);
      io.disconnect();
      ro.disconnect();
      window.removeEventListener("scroll", scroll);
      window.removeEventListener("resize", resize);
      reduce.removeEventListener("change", pref);
      document.removeEventListener("visibilitychange", visibility);
      element.removeEventListener("webglcontextlost", lost);
      element.removeEventListener("webglcontextrestored", restore);
      engine?.dispose();
    };
  }, []);
  return (
    <figure className={s.art}>
      <div className={s.sceneFrame}>
        <div className={s.artMeta} aria-hidden="true">
          <span>SG / FIG. 0{index + 1}</span>
          <span>01—06</span>
        </div>
        {!ready && <Poster index={index} />}
        <canvas
          ref={canvas}
          aria-hidden="true"
          data-scene="hourglass"
          style={{ opacity: ready ? 1 : 0 }}
        />
        <figcaption className={s.caption}>
          <span aria-hidden="true">0{index + 1} / 06</span>
          <b>{labels[index]}</b>
          {ready && (
            <button
              type="button"
              data-story-motion=""
              aria-pressed={playing}
              aria-label={playing ? pause : play}
              onClick={() => control.current?.()}
            >
              {playing ? "Ⅱ" : "▶"}
            </button>
          )}
        </figcaption>
      </div>
      <div className={s.track} role="navigation" aria-label={chapter}>
        {scenes.map((id, i) => (
          <a
            key={id}
            href={
              "#" +
              (i === 0
                ? "top"
                : i === 1
                  ? "features"
                  : i === 5
                    ? "download"
                    : id)
            }
            aria-label={labels[i]}
            aria-current={i === index ? "step" : undefined}
          >
            <span />
          </a>
        ))}
      </div>
    </figure>
  );
}
