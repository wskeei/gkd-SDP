"use client";

import { useState } from "react";
import s from "./page.module.css";

const examples = [
  [
    "使用申请",
    "为常点开的应用设置使用申请。选个标签，写下理由，再决定这次用多久。",
    "这次打开是为了什么？",
    "查资料",
    "找一份面包配方",
    "申请时长",
    "10 分钟",
  ],
  [
    "专注模式",
    "选好专注时段，把工作时要用的应用加入白名单，其他应用暂时拦截。",
    "专注进行中",
    "09:00 – 10:00",
    "只允许白名单应用",
    "允许使用",
    "日历、笔记",
  ],
  [
    "应用与网页拦截",
    "按时段限制应用或应用组，也可以在支持的浏览器中单独拦截指定网址。",
    "当前应用已拦截",
    "夜间规则",
    "短视频应用组",
    "拦截时段",
    "22:00 – 07:00",
  ],
  [
    "本机复盘",
    "回顾申请次数和时长，看看两次使用之间隔了多久，再调整自己的规则。",
    "今日使用申请",
    "共 3 次",
    "累计申请 25 分钟",
    "上次使用结束至今",
    "1 小时 20 分",
  ],
];

export default function Features() {
  const [index, select] = useState(0);
  const [, , title, tag, reason, label, value] = examples[index];
  return (
    <section id="features" className={s.features}>
      <div>
        <h2>功能体验</h2>
        {examples.map(([name, description], i) => (
          <button
            key={name}
            aria-pressed={index === i}
            onClick={() => select(i)}
          >
            <span>0{i + 1}</span>
            {name}
            {index === i && <p>{description}</p>}
          </button>
        ))}
      </div>
      <aside aria-live="polite">
        <article key={index}>
          <small>
            <i /> SwipeGap · 功能示意
          </small>
          <h3>{title}</h3>
          <strong>{tag}</strong>
          <p>{reason}</p>
          <div>
            {label}
            <b>{value}</b>
          </div>
        </article>
      </aside>
    </section>
  );
}
