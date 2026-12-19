package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.util.ProjectLinks

/** A passive connection check. Never execute downloaded code in the local service's origin. */
internal val LOCAL_SERVICE_PAGE: String get() = """<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="referrer" content="no-referrer">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'">
<title>SwipeGap · 本地 HTTP 服务</title>
<style>
:root { color-scheme: light dark; font: 17px/1.7 system-ui, sans-serif; }
main { max-width: 34rem; margin: 12vh auto; padding: 0 1.2rem; }
h1 { font-size: 1.6rem; }
a { color: inherit; text-underline-offset: .24em; }
</style>
</head>
<body>
<main>
<strong>SwipeGap</strong>
<h1>本地 HTTP 服务已连接</h1>
<p>此页面仅用于检查连接，不再加载原来的网页图形调试器。</p>
<p>原有调试 API 仍可用。请在可信的独立客户端中填写「设置 → 高级设置 → HTTP服务」里显示的地址和端口。</p>
<p>能访问此端口的设备可能读取快照或执行调试操作。只在可信网络中临时开启，用完请关闭服务。</p>
<a href="${ProjectLinks.LOCAL_SERVICE}" rel="noreferrer noopener">查看连接说明 / Connection guide</a>
<section lang="en">
<h2>Local HTTP service connected</h2>
<p>This page checks the connection only. It does not load a remote debugger.</p>
<p>The debug API is still available. In a trusted client, enter the address and port shown in Settings → Advanced → HTTP service.</p>
<p>Devices with access to this port may be able to read snapshots or run debug actions. Use only on trusted networks and turn the service off when finished.</p>
</section>
</main>
</body>
</html>"""
