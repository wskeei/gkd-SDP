"use client";

import { useEffect, useRef, useState } from "react";
import s from "./page.module.css";
import { createRenderer } from "./particles";

export default function Hourglass() {
  const canvas = useRef(null);
  const [playing, setPlaying] = useState(null);
  const elapsed = useRef(0);

  useEffect(() => {
    const element = canvas.current;
    const renderer = createRenderer(element);
    const reduced = matchMedia("(prefers-reduced-motion: reduce)");
    function preference() {
      setPlaying(!reduced.matches);
    }
    if (playing === null) preference();
    reduced.addEventListener("change", preference);
    let visible = false,
      frame,
      last = 0,
      tilt = 0;
    function paint(now) {
      if (last) elapsed.current += Math.min(now - last, 60);
      last = now;
      renderer.draw(elapsed.current / 1000, tilt);
      if (visible && playing) frame = requestAnimationFrame(paint);
    }
    function update() {
      cancelAnimationFrame(frame);
      last = 0;
      if (visible) frame = requestAnimationFrame(paint);
    }
    const observer = new IntersectionObserver(([entry]) => {
      visible = entry.isIntersecting;
      update();
    });
    observer.observe(element);
    const resize = new ResizeObserver(update);
    resize.observe(element);
    function move(event) {
      tilt = (event.offsetX / element.clientWidth - 0.5) * 0.18;
    }
    function leave() {
      tilt = 0;
    }
    element.addEventListener("pointermove", move);
    element.addEventListener("pointerleave", leave);
    return () => {
      cancelAnimationFrame(frame);
      observer.disconnect();
      resize.disconnect();
      reduced.removeEventListener("change", preference);
      element.removeEventListener("pointermove", move);
      element.removeEventListener("pointerleave", leave);
      renderer.dispose();
    };
  }, [playing]);

  return (
    <div className={s.art}>
      <canvas ref={canvas} aria-hidden="true" />
      <button
        onClick={() => setPlaying(!playing)}
        aria-label={playing ? "暂停沙漏动画" : "播放沙漏动画"}
      >
        {playing ? "Ⅱ" : "▶"}
      </button>
    </div>
  );
}
