#!/usr/bin/env python3
"""Check the first-run consent & navigation UI in both languages on a disposable CI AVD."""
import argparse
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "io.github.wskeei.swipegap"
TITLE = "使用声明"
ACCEPT = "同意"
A11Y = "关于无障碍"
PAUSE = "知止"
HUB = "管理应用拦截、使用申请和规则订阅。"
APP_LIST = "应用列表"
TABS = ["首页", "分析", PAUSE, "设置"]
RES = Path(__file__).resolve().parents[1] / "app/src/main/res"


def strings(folder):
    out = {}
    for file in sorted(folder.glob("*.xml")):
        for node in ET.parse(file).getroot().findall("string"):
            value = "".join(node.itertext()).strip()
            if len(value) >= 2 and value.startswith('"') and value.endswith('"'):
                value = value[1:-1]
            out[node.get("name")] = value
    return out


def terms(labels):
    zh_dir = RES / "values-zh"
    zh = strings(zh_dir if zh_dir.is_dir() else RES / "values")
    en = strings(RES / ("values" if zh_dir.is_dir() else "values-en"))
    expected = {}
    for label in labels:
        english = {en[key] for key, value in zh.items() if value == label and key in en}
        english = {v for v in english if v.strip() and not re.search(r"[\u3400-\u9fff]", v)}
        if not english:
            raise ValueError(f"Missing English resource for checked UI label {label!r}")
        expected[label] = english
    return expected


def selected_control(node, parents):
    """Android exposes Compose selection as selected (tab) or checked (radio)."""
    while node is not None:
        if node.get("checked") == "true" or node.get("selected") == "true":
            return True
        if node.get("clickable") == "true":
            return False
        node = parents.get(node)
    return False


def device(args):
    def adb(*parts, timeout=25):
        return subprocess.check_output(
            [args.adb, "-s", args.serial, *parts], text=True, timeout=timeout
        ).strip()

    if not re.fullmatch(r"emulator-\d+", args.serial) or not any(
        adb("shell", "getprop", key) == "1" for key in ("ro.boot.qemu", "ro.kernel.qemu")
    ):
        raise RuntimeError("Refusing to modify locales or accept terms on anything except the disposable smoke AVD")
    if int(adb("shell", "getprop", "ro.build.version.sdk")) < 33:
        raise RuntimeError("API 33+ required")

    def switch(tag):
        adb("shell", "cmd", "locale", "set-app-locales", PKG, "--user", "0", "--locales", tag)
        adb("shell", "am", "force-stop", PKG)
        if tag not in adb("shell", "cmd", "locale", "get-app-locales", PKG, "--user", "0"):
            raise RuntimeError(f"OS did not persist {tag}")
        output = adb("shell", "am", "start", "-W", "-n", PKG + "/.MainActivity")
        if "Status: ok" not in output:
            raise RuntimeError(f"Locale cold launch failed: {output}")

    dump = "/data/local/tmp/swipegap-bilingual-smoke.xml"

    def locate(expected, *, english=False, selected=None, scroll_to_brief=False):
        swipes = 0
        limit = time.monotonic() + 35
        observed = []
        while time.monotonic() < limit:
            adb("shell", "rm", "-f", dump)
            try:
                adb("shell", "uiautomator", "dump", dump, timeout=12)
                root = ET.fromstring(adb("exec-out", "cat", dump))
                parents = {child: parent for parent in root.iter() for child in parent}
                hits = {}
                observed = []
                for node in root.iter("node"):
                    if node.get("package") != PKG:
                        continue
                    for attr in ("text", "content-desc"):
                        value = node.get(attr, "").strip()
                        if value:
                            observed.append(value)
                        for key, options in expected.items():
                            if key not in hits and value in options:
                                if key == selected and not selected_control(node, parents):
                                    continue
                                bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
                                if bounds:
                                    l, t, r, b = map(int, bounds.groups())
                                    if r > l and b > t:
                                        hits[key] = (str((l + r) // 2), str((t + b) // 2))
                if hits.keys() == expected.keys():
                    if english and any(re.search(r"[\u3400-\u9fff]", s) for s in observed):
                        raise RuntimeError("Chinese text leaked into English first-run consent UI")
                    return hits
                # Only the Home overview scrolls here; restrict gestures to its viewport.
                if scroll_to_brief and swipes < 3:
                    for viewport in root.iter("node"):
                        if viewport.get("package") != PKG or viewport.get("scrollable") != "true":
                            continue
                        bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", viewport.get("bounds", ""))
                        if bounds:
                            l, t, r, b = map(int, bounds.groups())
                            x, h = (l + r) // 2, b - t
                            if h > 0:
                                adb("shell", "input", "swipe", str(x), str(t + h * 3 // 4),
                                    str(x), str(t + h // 4), "350")
                                swipes += 1
                                break
            except (ET.ParseError, subprocess.CalledProcessError, subprocess.TimeoutExpired):
                pass
            time.sleep(.35)
        raise RuntimeError(f"Missing expected app UI {list(expected)}. Visible app labels: {observed[:20]}")

    def zh(*labels):
        return {label: {label} for label in labels}

    def verify_hub(labels, legacy_uri):
        nav = locate(labels(*TABS))
        adb("shell", "input", "tap", *nav[PAUSE])
        # A bottom-tab label alone doesn't prove that the displayed page changed.
        hub = locate(labels(HUB, "设置"))
        adb("shell", "input", "tap", *hub["设置"])
        locate(labels(APP_LIST))
        # Start away from the new hub: a link that silently does nothing must fail.
        result = adb("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW",
                     "-d", legacy_uri, "-p", PKG)
        if "Status: ok" not in result:
            raise RuntimeError(f"Shortcut failed: {result}")
        locate(labels(HUB, *TABS))

    def verify_brief(folder):
        tr = strings(RES / folder)

        def tap(hits, key):
            adb("shell", "input", "tap", *hits[key])

        analytics, home, today, month, review = (
            tr[key] for key in ("i18n_home_analytics", "i18n_home_home", "i18n_core_today",
                                "i18n_core_last_30_days", "i18n_home_full_review")
        )
        # Start with a different, verified choice. A broken link which merely switches
        # tabs while retaining the previous period must not pass this check.
        tap(locate(zh(analytics)), analytics)
        tap(locate(zh(review, month)), month)
        tap(locate(zh(month, home), selected=month), home)

        # Both test APKs are clean installations. The card deliberately replaces
        # the visible texts with a localized TalkBack summary in its semantics.
        summary = re.sub(r"%[123]\$d", "0", tr["home_overview_briefing_a11y_summary"])
        summary += " " + tr["home_overview_briefing_empty_hint"]
        tap(locate(zh(summary), scroll_to_brief=True), summary)
        locate(zh(review, today), selected=today)

    # Navigation only on the disposable AVD; never grant permissions, enable
    # accessibility, add subscriptions, or modify enforcement settings.
    try:
        switch("zh-CN")
        locate(zh(TITLE, ACCEPT))
        switch("en-US")
        for title in (TITLE, A11Y):
            hit = locate(terms((title, ACCEPT)), english=True)
            adb("shell", "input", "tap", *hit[ACCEPT])
        verify_brief("values")
        verify_hub(lambda *labels: terms(labels), "swipegap://page?tab=1")
        switch("zh-CN")
        verify_brief("values-zh")
        verify_hub(zh, "gkd://page/4")
        print("Verified zh/en consent, Home summary to Today, Pause hub, Settings app list and legacy links on " + args.serial)
    finally:
        # No locales argument = empty, returning to the system language.
        adb("shell", "cmd", "locale", "set-app-locales", PKG, "--user", "0")
        adb("shell", "rm", "-f", dump)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", required=True)
    parser.add_argument("--serial", required=True)
    device(parser.parse_args())
