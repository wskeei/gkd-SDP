#!/usr/bin/env python3
"""Opt-in same-device benchmark. Uses only Python stdlib and Android platform-tools."""
import argparse
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "io.github.wskeei.swipegap"
ANDROID_BOTTOM_TABS = ("首页", "分析")


def frame_stats(dump):
    def value(pattern):
        match = re.search(pattern, dump, re.M)
        if not match:
            raise ValueError("missing HWUI metric: " + pattern)
        return int(match[1])

    frames = value(r"^\s*Total frames rendered:\s*(\d+)\s*$")
    missed = value(r"^\s*Janky frames:\s*(\d+)\s*\(")
    if frames < 60 or missed > frames:
        raise ValueError(f"unusable sample: {missed} janky / {frames} frames")
    return dict(frames=frames, janky=missed, jank_pct=round(100 * missed / frames, 2),
                p95_ms=value(r"^\s*95th percentile:\s*(\d+)ms\s*$"),
                p99_ms=value(r"^\s*99th percentile:\s*(\d+)ms\s*$"))


def bounds(node):
    match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    return tuple(map(int, match.groups())) if match else (0, 0, 0, 0)


def hierarchy(adb):
    # exec-out has no controlling TTY on some adb versions. Keep the UI tree
    # ephemeral on the test device; never write its text to reports or stdout.
    return adb("shell", """umask 077; f=$(mktemp /data/local/tmp/swipegap-ui.XXXXXX) || exit 1
trap 'rm -f "$f"' EXIT
uiautomator dump "$f" >/dev/null && cat "$f" """)


def inspect_nav(xml, package):
    root = ET.fromstring(xml[xml.index("<hierarchy"):xml.rindex("</hierarchy>") + 12])
    parents = {child: parent for parent in root.iter() for child in parent}
    nodes = [n for n in root.iter("node") if n.get("package") == package]
    targets = {}
    for label in ANDROID_BOTTOM_TABS:
        for n in nodes:
            if label not in (n.get("text"), n.get("content-desc")):
                continue
            while n is not None and n.get("clickable") != "true":
                n = parents.get(n)
            if n is not None:
                l, t, r, b = bounds(n)
                if r > l and b > t:
                    # Titles and content links may have the same text as the bottom tab.
                    if label not in targets or (t + b) // 2 > targets[label][1]:
                        targets[label] = ((l + r) // 2, (t + b) // 2, n.get("selected") == "true")
    if set(targets) != set(ANDROID_BOTTOM_TABS):
        raise ValueError("bottom tabs not visible: open the main screen on a test device")
    return targets, [bounds(n) for n in nodes if n.get("scrollable") == "true"]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--out", required=True, type=Path, help="new local results directory")
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--package", choices=(PACKAGE, PACKAGE + ".debug"), default=PACKAGE)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=False)

    def adb(*cmd):
        result = subprocess.run([args.adb, "-s", args.serial, *cmd], check=True,
                                timeout=45, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
        return result.stdout.decode(errors="replace").replace("\r", "")

    def nav():
        return inspect_nav(hierarchy(adb), args.package)

    def tap(pt):
        adb("shell", "input", "tap", str(pt[0]), str(pt[1]))
        time.sleep(.5)

    def check(label):
        tabs, scrollables = nav()
        if not tabs[label][2]:
            raise ValueError(f"expected selected bottom tab {label}, aborting run")
        return tabs, scrollables

    tabs, _ = nav()
    home, analysis = (tabs[k] for k in ANDROID_BOTTOM_TABS)
    tap(home)
    check("首页")
    tap(analysis)
    _, rects = check("分析")
    usable = [(l, t, r, b) for l, t, r, b in rects if b - t > 180 and r - l > 80]
    if not usable:
        raise ValueError("analytics has no scrollable content: use the same populated test fixture")
    l, t, r, b = max(usable, key=lambda a: (a[3]-a[1]) * (a[2]-a[0]))
    x, hi, lo = str((l + r) // 2), str((3*t + b) // 4), str((t + 3*b) // 4)

    def switch():
        tap(analysis)
        tap(home)

    def scroll():
        for start, end in ((lo, hi), (hi, lo)):
            adb("shell", "input", "swipe", x, start, x, end, "350")
            time.sleep(.6)

    package_info = adb("shell", "dumpsys", "package", args.package)
    metadata = {
        "package": args.package,
        "version": re.findall(r"\bversion(?:Code|Name)=[^\s]+", package_info)[:2],
        "device": adb("shell", "getprop", "ro.product.model").strip(),
        "sdk": adb("shell", "getprop", "ro.build.version.sdk").strip(),
        "display_size": adb("shell", "wm", "size").strip(),
        "display_density": adb("shell", "wm", "density").strip(),
        "animation_scale": adb("shell", "settings", "get", "global", "animator_duration_scale").strip(),
    }
    (args.out / "device.json").write_text(json.dumps(metadata, indent=2) + "\n")
    rows = []
    for name, start, action in (("tabs", "首页", switch), ("scroll", "分析", scroll)):
        tap(home if name == "tabs" else analysis)
        check(start)
        for _ in range(2):
            action()  # warm caches/layout; exclude from measurements
        for run in range(1, 6):
            adb("shell", "dumpsys", "gfxinfo", args.package, "reset")
            for _ in range(6):
                action()
            dump = adb("shell", "dumpsys", "gfxinfo", args.package)
            (args.out / f"{name}-{run}.txt").write_text(dump)
            row = {"scenario": name, "run": run, **frame_stats(dump)}
            rows.append(row)
            print(json.dumps(row), flush=True)
            check(start)  # UI automation itself is outside measured windows
    (args.out / "samples.json").write_text(json.dumps(rows, indent=2) + "\n")


if __name__ == "__main__":
    main()
